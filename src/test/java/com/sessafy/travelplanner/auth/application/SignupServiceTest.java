package com.sessafy.travelplanner.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.github.benmanes.caffeine.cache.Scheduler;
import com.github.benmanes.caffeine.cache.Ticker;
import com.sessafy.travelplanner.auth.domain.RefreshTokenRepository;
import com.sessafy.travelplanner.auth.infrastructure.apple.AppleProperties;
import com.sessafy.travelplanner.auth.infrastructure.apple.AppleTokenCipher;
import com.sessafy.travelplanner.auth.infrastructure.jwt.JwtProperties;
import com.sessafy.travelplanner.auth.infrastructure.jwt.JwtProvider;
import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.common.exception.ErrorCode;
import com.sessafy.travelplanner.member.application.NicknameGenerator;
import com.sessafy.travelplanner.member.application.NicknameWords;
import com.sessafy.travelplanner.member.application.ProfileIconPicker;
import com.sessafy.travelplanner.member.domain.Member;
import com.sessafy.travelplanner.member.domain.MemberRepository;
import com.sessafy.travelplanner.member.domain.SocialAccount;
import com.sessafy.travelplanner.member.domain.SocialAccountRepository;
import com.sessafy.travelplanner.member.domain.SocialProvider;
import com.sessafy.travelplanner.terms.domain.Terms;
import com.sessafy.travelplanner.terms.domain.TermsAgreementRepository;
import com.sessafy.travelplanner.terms.domain.TermsRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.Base64;
import java.util.Deque;
import java.util.List;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

// 테스트용 PostgreSQL 컨테이너에서 돌린다. 약관 3개는 V2 파일이 넣은 진짜 데이터를 쓴다. 테스트가 끝나면 되돌린다.
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class SignupServiceTest {

    private static final String TEST_SECRET = Base64.getEncoder()
            .encodeToString("test-only-secret-key-32-bytes!!!".getBytes());
    private static final SignupCandidate KAKAO_USER = new SignupCandidate(SocialProvider.KAKAO, "4012345678");
    private static final String APPLE_USER_ID = "001234.0a1b2c3d4e5f60718293a4b5c6d7e8f9.0123";
    private static final String APPLE_REFRESH_TOKEN = "r0123456789abcdef0123456789abcdef.0.abcd.test-only";
    private static final String TEST_ENCRYPTION_KEY = Base64.getEncoder()
            .encodeToString("test-only-encryption-key-32byte!".getBytes());

    @Autowired private TermsRepository termsRepository;
    @Autowired private TermsAgreementRepository termsAgreementRepository;
    @Autowired private MemberRepository memberRepository;
    @Autowired private SocialAccountRepository socialAccountRepository;
    @Autowired private RefreshTokenRepository refreshTokenRepository;
    @Autowired private TestEntityManager em;

    private final Clock clock = Clock.fixed(Instant.parse("2026-12-13T01:00:00Z"), ZoneId.of("Asia/Seoul"));
    private final NicknameWords words = new NicknameWords(List.of("설레는", "배고픈"), List.of("고양이", "푸딩"));

    private final AppleTokenCipher appleTokenCipher = new AppleTokenCipher(
            new AppleProperties("com.kyh.travelplanner", null, null, null, null, TEST_ENCRYPTION_KEY));

    private SignupTokenStore signupTokenStore;
    private JwtProvider jwtProvider;
    private List<Terms> currentTerms;

    @BeforeEach
    void setUp() {
        // 칸이 사라질 때 처리는 SignupTokenStoreTest에서 따로 본다. 여기서는 아무것도 하지 않는다.
        signupTokenStore = new SignupTokenStore(Ticker.systemTicker(), Scheduler.disabledScheduler(), Runnable::run,
                candidate -> { });
        jwtProvider = new JwtProvider(
                new JwtProperties(TEST_SECRET, Duration.ofMinutes(30), Duration.ofDays(30)), clock);
        currentTerms = termsRepository.findCurrent();
    }

    // 닉네임 무작위는 nicknameRandom 값을 차례로, 아이콘 무작위는 iconIndex를 쓴다.
    private SignupService service(int iconIndex, Integer... nicknameRandom) {
        RefreshTokenService refreshTokenService = new RefreshTokenService(refreshTokenRepository,
                new JwtProperties(TEST_SECRET, Duration.ofMinutes(30), Duration.ofDays(30)), clock);
        return new SignupService(signupTokenStore, termsRepository, termsAgreementRepository, memberRepository,
                socialAccountRepository, new NicknameGenerator(words, new FixedRandom(nicknameRandom)),
                new ProfileIconPicker(new FixedRandom(iconIndex)), jwtProvider, refreshTokenService,
                appleTokenCipher, clock);
    }

    private List<TermsConsent> agreeAll() {
        return currentTerms.stream().map(terms -> new TermsConsent(terms.getId(), true)).toList();
    }

    @Test
    void V2_파일로_지금_약관_3개가_들어_있다() {
        assertThat(currentTerms).extracting(terms -> terms.getType().name())
                .containsExactlyInAnyOrder("SERVICE", "PRIVACY", "AGE_14");
    }

    @Test
    void 가입하면_회원_소셜계정_동의기록을_저장하고_토큰을_준다() {
        String signupToken = signupTokenStore.issue(KAKAO_USER);

        IssuedTokens tokens = service(0, 0, 0, 284).signup(signupToken, agreeAll());

        Long memberId = jwtProvider.parseMemberId(tokens.accessToken());
        Member member = memberRepository.findById(memberId).orElseThrow();
        assertThat(member.getNickname()).isEqualTo("설레는고양이284");
        assertThat(member.getProfileIcon()).isEqualTo("color_lavender"); // 단색 목록의 0번
        assertThat(socialAccountRepository.existsByProviderAndProviderUserId(SocialProvider.KAKAO, "4012345678"))
                .isTrue();
        assertThat(termsAgreementRepository.findAll())
                .filteredOn(agreement -> agreement.getMemberId().equals(memberId))
                .hasSize(3)
                .allMatch(agreement -> agreement.isAgreed());
        assertThat(tokens.refreshToken()).isNotBlank();
    }

    @Test
    void 임시_표는_DB_확정_전에는_남아_있고_확정된_뒤에_지워진다() {
        String signupToken = signupTokenStore.issue(KAKAO_USER);

        service(0, 0, 0, 284).signup(signupToken, agreeAll());

        // 이 테스트는 끝나면 되돌리는 거래 안에서 돌아서 아직 확정 전이다. 표가 남아 있어야 한다.
        // (확정이 실패하면 afterCommit이 불리지 않으니 표가 남아서 다시 가입할 수 있다.)
        assertThat(signupTokenStore.find(signupToken)).contains(KAKAO_USER);

        // 확정이 성공한 순간을 흉내 낸다: Spring이 하듯 예약된 afterCommit을 부른다.
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);

        assertThat(signupTokenStore.find(signupToken)).isEmpty();
    }

    @Test
    void Apple로_가입하면_Apple_열쇠를_잠가서_저장한다() {
        String signupToken = signupTokenStore.issue(
                new SignupCandidate(SocialProvider.APPLE, APPLE_USER_ID, APPLE_REFRESH_TOKEN));

        service(0, 0, 0, 284).signup(signupToken, agreeAll());
        em.clear();

        SocialAccount saved = socialAccountRepository.findWithMember(SocialProvider.APPLE, APPLE_USER_ID).orElseThrow();
        // DB에는 원래 값이 아니라 잠근 값이 있고, 같은 열쇠로 열면 원래 값이 나온다.
        assertThat(saved.getAppleRefreshToken()).isNotEqualTo(APPLE_REFRESH_TOKEN).doesNotContain("r0123456789");
        assertThat(appleTokenCipher.decrypt(saved.getAppleRefreshToken())).isEqualTo(APPLE_REFRESH_TOKEN);
    }

    @Test
    void 카카오로_가입하면_Apple_열쇠_칸은_비어_있다() {
        String signupToken = signupTokenStore.issue(KAKAO_USER);

        service(0, 0, 0, 284).signup(signupToken, agreeAll());
        em.clear();

        SocialAccount saved = socialAccountRepository.findWithMember(SocialProvider.KAKAO, "4012345678").orElseThrow();
        assertThat(saved.getAppleRefreshToken()).isNull();
    }

    @Test
    void 필수_약관을_빼먹으면_400이고_임시_표는_남아서_다시_보낼_수_있다() {
        String signupToken = signupTokenStore.issue(KAKAO_USER);
        List<TermsConsent> oneMissing = currentTerms.stream()
                .map(terms -> new TermsConsent(terms.getId(), terms.getType().name().equals("SERVICE")))
                .toList();

        assertThatThrownBy(() -> service(0, 0, 0, 284).signup(signupToken, oneMissing))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.REQUIRED_TERMS_NOT_AGREED);
        assertThat(signupTokenStore.find(signupToken)).contains(KAKAO_USER);

        // 체크하고 다시 보내면 성공한다.
        assertThat(service(0, 0, 0, 284).signup(signupToken, agreeAll()).accessToken()).isNotBlank();
    }

    @Test
    void 약관_하나를_아예_안_보내면_400() {
        String signupToken = signupTokenStore.issue(KAKAO_USER);
        List<TermsConsent> twoOnly = agreeAll().subList(0, 2);

        assertThatThrownBy(() -> service(0, 0, 0, 284).signup(signupToken, twoOnly))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_INPUT);
    }

    @Test
    void 임시_표가_없거나_만료됐으면_401() {
        assertThatThrownBy(() -> service(0, 0, 0, 284).signup("made-up-token", agreeAll()))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_SIGNUP_TOKEN);
    }

    @Test
    void 이미_가입한_소셜_계정이면_409() {
        String first = signupTokenStore.issue(KAKAO_USER);
        service(0, 0, 0, 284).signup(first, agreeAll());

        String second = signupTokenStore.issue(KAKAO_USER);
        assertThatThrownBy(() -> service(1, 1, 1, 731).signup(second, agreeAll()))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.ALREADY_SIGNED_UP);
    }

    @Test
    void 닉네임이_이미_있으면_다시_만든다() {
        memberRepository.save(Member.join("설레는고양이284", "color_mint", LocalDateTime.now(clock)));
        String signupToken = signupTokenStore.issue(KAKAO_USER);

        // 첫 번째는 설레는고양이284(이미 있음), 두 번째는 배고픈푸딩731
        IssuedTokens tokens = service(0, 0, 0, 284, 1, 1, 731).signup(signupToken, agreeAll());

        Member member = memberRepository.findById(jwtProvider.parseMemberId(tokens.accessToken())).orElseThrow();
        assertThat(member.getNickname()).isEqualTo("배고픈푸딩731");
    }

    @Test
    void 탈퇴_30일_뒤_회원_줄을_지우면_동의_기록도_함께_지워진다() {
        IssuedTokens tokens = service(0, 0, 0, 284).signup(signupTokenStore.issue(KAKAO_USER), agreeAll());
        Long memberId = jwtProvider.parseMemberId(tokens.accessToken());
        em.flush();

        // 30일 정리 작업이 할 일: 회원 줄 하나만 지운다. 나머지는 DB가 외래 키(CASCADE)로 지운다.
        em.getEntityManager().createNativeQuery("delete from members where id = ?1")
                .setParameter(1, memberId).executeUpdate();
        em.clear();

        assertThat(termsAgreementRepository.findAll())
                .noneMatch(agreement -> agreement.getMemberId().equals(memberId));
        assertThat(socialAccountRepository.existsByProviderAndProviderUserId(SocialProvider.KAKAO, "4012345678"))
                .isFalse();
    }

    private static class FixedRandom implements RandomGenerator {
        private final Deque<Integer> values = new ArrayDeque<>();

        FixedRandom(Integer... values) {
            this.values.addAll(List.of(values));
        }

        @Override
        public int nextInt(int bound) {
            return values.removeFirst();
        }

        @Override
        public long nextLong() {
            throw new UnsupportedOperationException();
        }
    }
}
