package com.sessafy.travelplanner.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.github.benmanes.caffeine.cache.Scheduler;
import com.github.benmanes.caffeine.cache.Ticker;
import com.sessafy.travelplanner.auth.domain.RefreshTokenRepository;
import com.sessafy.travelplanner.auth.infrastructure.apple.AppleClient;
import com.sessafy.travelplanner.auth.infrastructure.apple.AppleProperties;
import com.sessafy.travelplanner.auth.infrastructure.jwt.JwtProperties;
import com.sessafy.travelplanner.auth.infrastructure.jwt.JwtProvider;
import com.sessafy.travelplanner.auth.infrastructure.kakao.KakaoClient;
import com.sessafy.travelplanner.auth.infrastructure.kakao.KakaoProperties;
import com.sessafy.travelplanner.auth.infrastructure.naver.NaverClient;
import com.sessafy.travelplanner.auth.infrastructure.naver.NaverProperties;
import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.common.exception.ErrorCode;
import com.sessafy.travelplanner.member.domain.Member;
import com.sessafy.travelplanner.member.domain.MemberRepository;
import com.sessafy.travelplanner.member.domain.SocialAccount;
import com.sessafy.travelplanner.member.domain.SocialAccountRepository;
import com.sessafy.travelplanner.member.domain.SocialProvider;
import com.sessafy.travelplanner.terms.application.TermsAgreementChecker;
import com.sessafy.travelplanner.terms.domain.Terms;
import com.sessafy.travelplanner.terms.domain.TermsAgreement;
import com.sessafy.travelplanner.terms.domain.TermsAgreementRepository;
import com.sessafy.travelplanner.terms.domain.TermsRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Base64;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.web.client.RestClient;

// 테스트용 PostgreSQL 컨테이너에서 돌리고 끝나면 되돌린다. 카카오는 가짜로 바꿔 끼운다.
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class LoginServiceTest {

    private static final String TEST_SECRET = Base64.getEncoder()
            .encodeToString("test-only-secret-key-32-bytes!!!".getBytes());
    private static final String KAKAO_USER_ID = "4012345678";
    private static final String NAVER_USER_ID = "aB3xQw9kZt7mLp2cR5vN8yT1uE4oI6pA";
    private static final String APPLE_USER_ID = "001234.0a1b2c3d4e5f60718293a4b5c6d7e8f9.0123";
    private static final String APPLE_REFRESH_TOKEN = "r0123456789abcdef0123456789abcdef.0.abcd.test-only";

    @Autowired private SocialAccountRepository socialAccountRepository;
    @Autowired private MemberRepository memberRepository;
    @Autowired private TermsRepository termsRepository;
    @Autowired private TermsAgreementRepository termsAgreementRepository;
    @Autowired private RefreshTokenRepository refreshTokenRepository;
    @Autowired private TestEntityManager em;

    private final Clock clock = Clock.fixed(Instant.parse("2026-12-13T01:00:00Z"), ZoneId.of("Asia/Seoul"));
    private SignupTokenStore signupTokenStore;
    private JwtProvider jwtProvider;
    private LoginService loginService;

    @BeforeEach
    void setUp() {
        JwtProperties jwtProperties = new JwtProperties(TEST_SECRET, Duration.ofMinutes(30), Duration.ofDays(30));
        // 칸이 사라질 때 처리는 SignupTokenStoreTest에서 따로 본다. 여기서는 아무것도 하지 않는다.
        signupTokenStore = new SignupTokenStore(Ticker.systemTicker(), Scheduler.disabledScheduler(), Runnable::run,
                candidate -> { });
        jwtProvider = new JwtProvider(jwtProperties, clock);
        loginService = new LoginService(new FakeKakaoClient(), new FakeNaverClient(), new FakeAppleClient(clock), socialAccountRepository, signupTokenStore,
                new TermsAgreementChecker(termsRepository, termsAgreementRepository), jwtProvider,
                new RefreshTokenService(refreshTokenRepository, jwtProperties, clock));
    }

    // 가입이 끝난 회원 하나를 만든다. 지금 약관 3개에 모두 동의한 상태.
    private Member signedUpMember() {
        LocalDateTime now = LocalDateTime.now(clock);
        Member member = memberRepository.save(Member.join("설레는고양이284", "color_lavender", now));
        socialAccountRepository.save(SocialAccount.connect(member, SocialProvider.KAKAO, KAKAO_USER_ID, now));
        for (Terms terms : termsRepository.findCurrent()) {
            termsAgreementRepository.save(TermsAgreement.record(member.getId(), terms, true, now));
        }
        em.flush();
        em.clear(); // 다음 조회가 메모리가 아니라 DB에서 읽게 한다
        return member;
    }

    @Test
    void 처음_온_사람은_회원을_저장하지_않고_임시_표를_준다() {
        LoginResult result = loginService.login(SocialProvider.KAKAO, "kakao-token", null);

        assertThat(result.signupRequired()).isTrue();
        assertThat(result.accessToken()).isNull();
        assertThat(signupTokenStore.find(result.signupToken()))
                .contains(new SignupCandidate(SocialProvider.KAKAO, KAKAO_USER_ID));
        assertThat(memberRepository.count()).isZero();
    }

    @Test
    void 가입한_회원은_우리_토큰을_받는다() {
        Member member = signedUpMember();

        LoginResult result = loginService.login(SocialProvider.KAKAO, "kakao-token", null);

        assertThat(result.signupRequired()).isFalse();
        assertThat(result.signupToken()).isNull();
        assertThat(jwtProvider.parseMemberId(result.accessToken())).isEqualTo(member.getId());
        assertThat(result.refreshToken()).isNotBlank();
        assertThat(result.termsAgreementRequired()).isFalse();
    }

    @Test
    void 약관이_새_버전으로_바뀌었으면_다시_동의가_필요하다() {
        signedUpMember();
        // 서비스 이용약관 2버전이 새로 생겼다(옛 1버전에만 동의한 상태).
        em.getEntityManager().createNativeQuery("""
                insert into terms (type, version, title, required, content_url, created_at)
                values ('SERVICE', 2, '서비스 이용약관', true, 'https://example.com/v2', now())
                """).executeUpdate();

        LoginResult result = loginService.login(SocialProvider.KAKAO, "kakao-token", null);

        assertThat(result.signupRequired()).isFalse();
        assertThat(result.accessToken()).isNotBlank(); // 토큰은 주되
        assertThat(result.termsAgreementRequired()).isTrue(); // 다시 동의 화면으로
    }

    @Test
    void 탈퇴_처리된_회원은_403() {
        Member member = signedUpMember();
        Member saved = memberRepository.findById(member.getId()).orElseThrow();
        saved.withdraw(LocalDateTime.now(clock));
        em.flush();
        em.clear();

        assertThatThrownBy(() -> loginService.login(SocialProvider.KAKAO, "kakao-token", null))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.WITHDRAWN_MEMBER);
    }

    @Test
    void 카카오가_거절하면_401이_그대로_나간다() {
        assertThatThrownBy(() -> loginService.login(SocialProvider.KAKAO, "fake-token", null))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.SOCIAL_AUTH_FAILED);
    }

    @Test
    void 네이버로_처음_온_사람도_임시_표를_받는다() {
        LoginResult result = loginService.login(SocialProvider.NAVER, "naver-token", null);

        assertThat(result.signupRequired()).isTrue();
        assertThat(signupTokenStore.find(result.signupToken()))
                .contains(new SignupCandidate(SocialProvider.NAVER, NAVER_USER_ID));
    }

    @Test
    void Apple로_처음_온_사람은_교환권을_바로_바꿔서_임시_표와_함께_보관한다() {
        LoginResult result = loginService.login(SocialProvider.APPLE, "apple-identity-token", "apple-code");

        assertThat(result.signupRequired()).isTrue();
        assertThat(signupTokenStore.find(result.signupToken()))
                .contains(new SignupCandidate(SocialProvider.APPLE, APPLE_USER_ID, APPLE_REFRESH_TOKEN));
    }

    @Test
    void Apple로_처음_왔는데_교환권이_없으면_400() {
        assertThatThrownBy(() -> loginService.login(SocialProvider.APPLE, "apple-identity-token", null))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_INPUT);
    }

    @Test
    void Apple로_가입한_회원은_교환권이_없어도_로그인된다() {
        LocalDateTime now = LocalDateTime.now(clock);
        Member member = memberRepository.save(Member.join("배고픈푸딩123", "color_sky", now));
        socialAccountRepository.save(SocialAccount.connect(member, SocialProvider.APPLE, APPLE_USER_ID, now));

        // 이미 열쇠가 DB에 있으니 다시 바꾸지 않는다. FakeAppleClient는 교환을 부르면 실패한다.
        LoginResult result = loginService.login(SocialProvider.APPLE, "apple-identity-token", null);

        assertThat(result.signupRequired()).isFalse();
        assertThat(result.accessToken()).isNotBlank();
    }

    @Test
    void 카카오로_가입한_사람이_네이버로_오면_다른_사람으로_본다() {
        signedUpMember(); // KAKAO + 4012345678

        LoginResult result = loginService.login(SocialProvider.NAVER, "naver-token", null);

        // 같은 사람인지 서버는 알 수 없다(소셜마다 번호가 다르고 이메일도 받지 않는다). 새 가입으로 간다.
        assertThat(result.signupRequired()).isTrue();
    }

    @Test
    void 다른_앱에서_받은_민수의_네이버_토큰으로는_민수_계정에_못_들어간다() {
        // 민수는 우리 앱에 네이버로 가입해 있다.
        LocalDateTime now = LocalDateTime.now(clock);
        Member minsu = memberRepository.save(Member.join("설레는고양이284", "color_lavender", now));
        socialAccountRepository.save(SocialAccount.connect(minsu, SocialProvider.NAVER, NAVER_USER_ID, now));
        em.flush();
        em.clear();

        // 운세 앱 토큰: 네이버는 운세 앱용 번호를 준다(앱마다 번호가 다르다).
        LoginResult result = loginService.login(SocialProvider.NAVER, "fortune-app-token", null);

        assertThat(result.signupRequired()).isTrue(); // 민수의 토큰이 아니라 "처음 온 사람"
        assertThat(result.accessToken()).isNull();
    }

    // 진짜 Apple 쪽지를 확인하지 않는다. "apple-identity-token"이면 APPLE_USER_ID, 나머지는 거절.
    // 쪽지 확인 자체는 AppleClientTest에서 따로 본다.
    private static class FakeAppleClient extends AppleClient {
        FakeAppleClient(Clock clock) {
            super(RestClient.create(), null, null,
                    new AppleProperties("com.kyh.travelplanner", "https://appleid.apple.test", null, null, null, null),
                    clock);
        }

        // "apple-code"만 APPLE_USER_ID의 열쇠로 바꿔 준다. 나머지는 거절.
        @Override
        public String exchangeCode(String authorizationCode, String expectedUserId) {
            if ("apple-code".equals(authorizationCode) && APPLE_USER_ID.equals(expectedUserId)) {
                return APPLE_REFRESH_TOKEN;
            }
            throw new BusinessException(ErrorCode.SOCIAL_AUTH_FAILED);
        }

        @Override
        public String fetchUserId(String identityToken) {
            if (identityToken.equals("apple-identity-token")) {
                return APPLE_USER_ID;
            }
            throw new BusinessException(ErrorCode.SOCIAL_AUTH_FAILED);
        }
    }

    // 진짜 네이버를 부르지 않는다. "naver-token"이면 우리 앱용 번호, "fortune-app-token"이면 운세 앱용 번호.
    private static class FakeNaverClient extends NaverClient {
        FakeNaverClient() {
            super(RestClient.create(), new NaverProperties("https://openapi.naver.test", "https://nid.naver.test",
                    "test-client-id", "test-client-secret"));
        }

        @Override
        public String fetchUserId(String accessToken) {
            return switch (accessToken) {
                case "naver-token" -> NAVER_USER_ID;
                case "fortune-app-token" -> "Zt7mFortuneAppOnlyIdForMinsu0000";
                default -> throw new BusinessException(ErrorCode.SOCIAL_AUTH_FAILED);
            };
        }
    }

    // 진짜 카카오를 부르지 않는다. "kakao-token"이면 4012345678번, 나머지는 거절.
    private static class FakeKakaoClient extends KakaoClient {
        FakeKakaoClient() {
            super(RestClient.create(), new KakaoProperties(12345L, "https://kapi.kakao.test", "test-admin-key"));
        }

        @Override
        public String fetchUserId(String accessToken) {
            if (accessToken.equals("kakao-token")) {
                return KAKAO_USER_ID;
            }
            throw new BusinessException(ErrorCode.SOCIAL_AUTH_FAILED);
        }
    }
}
