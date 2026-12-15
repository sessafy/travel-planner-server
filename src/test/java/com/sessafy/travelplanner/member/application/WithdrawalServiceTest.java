package com.sessafy.travelplanner.member.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sessafy.travelplanner.auth.domain.RefreshToken;
import com.sessafy.travelplanner.auth.domain.RefreshTokenRepository;
import com.sessafy.travelplanner.auth.infrastructure.apple.AppleClient;
import com.sessafy.travelplanner.auth.infrastructure.apple.AppleProperties;
import com.sessafy.travelplanner.auth.infrastructure.apple.AppleTokenCipher;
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
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;

// 탈퇴 전체 흐름: 우리 DB 정리 → 거래 확정 → 소셜 연결 끊기.
// "확정된 뒤에 끊는다"를 보려면 거래가 진짜로 커밋되어야 해서 되돌리기 테스트가 아니다. 끝나면 직접 지운다.
// 소셜 3곳은 가짜로 바꿔 끼워서 "무엇을 보냈는지"만 기록한다. 진짜 카카오·네이버·Apple에는 아무것도 보내지 않는다.
@SpringBootTest(properties = {"swagger.username=test-user", "swagger.password=test-pass"})
class WithdrawalServiceTest {

    @Autowired private WithdrawalService withdrawalService;
    @Autowired private MemberRepository memberRepository;
    @Autowired private SocialAccountRepository socialAccountRepository;
    @Autowired private RefreshTokenRepository refreshTokenRepository;
    @Autowired private AppleTokenCipher appleTokenCipher;
    @Autowired private Clock clock;
    @Autowired private RecordingKakaoClient kakao;
    @Autowired private RecordingNaverClient naver;
    @Autowired private RecordingAppleClient apple;

    private final List<Long> createdMemberIds = new ArrayList<>();

    @BeforeEach
    void resetFakes() {
        kakao.reset();
        naver.reset();
        apple.reset();
    }

    @AfterEach
    void cleanUp() {
        // 회원을 지우면 소셜 계정 줄과 refresh token 줄도 DB가 같이 지운다(ON DELETE CASCADE).
        createdMemberIds.forEach(memberRepository::deleteById);
    }

    private Member signedUp(String nickname, SocialProvider provider, String providerUserId, String appleToken) {
        LocalDateTime now = LocalDateTime.now(clock);
        Member member = memberRepository.save(Member.join(nickname, "color_sky", now));
        createdMemberIds.add(member.getId());
        SocialAccount account = SocialAccount.connect(member, provider, providerUserId, now);
        if (appleToken != null) {
            account.storeEncryptedAppleRefreshToken(appleTokenCipher.encrypt(appleToken));
        }
        socialAccountRepository.save(account);
        return member;
    }

    private void loggedInOnDevice(Member member) {
        LocalDateTime now = LocalDateTime.now(clock);
        refreshTokenRepository.save(RefreshToken.issue(member.getId(), "wt-" + UUID.randomUUID(), now.plusDays(30), now));
    }

    private Member reloaded(Member member) {
        return memberRepository.findById(member.getId()).orElseThrow();
    }

    private long refreshTokenCount(Member member) {
        return refreshTokenRepository.findAll().stream()
                .filter(token -> token.getMemberId().equals(member.getId()))
                .count();
    }

    @Test
    void 탈퇴하면_탈퇴_상태가_되고_모든_기기의_refresh_token이_지워지고_카카오_연결을_끊는다() {
        Member minsu = signedUp("탈퇴테스트민수", SocialProvider.KAKAO, "withdraw-test-kakao-1", null);
        Member jiyoung = signedUp("탈퇴테스트지영", SocialProvider.KAKAO, "withdraw-test-kakao-2", null);
        loggedInOnDevice(minsu);
        loggedInOnDevice(minsu); // 기기 두 대
        loggedInOnDevice(jiyoung);

        withdrawalService.withdraw(minsu.getId(), null);

        assertThat(reloaded(minsu).isWithdrawn()).isTrue();
        assertThat(reloaded(minsu).getWithdrawnAt()).isNotNull();
        assertThat(refreshTokenCount(minsu)).isZero();
        assertThat(refreshTokenCount(jiyoung)).isEqualTo(1); // 다른 회원 것은 건드리지 않는다
        assertThat(kakao.unlinkedUserIds).containsExactly("withdraw-test-kakao-1");
        // 30일 재가입 제한에 필요해서 소셜 계정 줄은 남긴다
        assertThat(socialAccountRepository.findByMemberId(minsu.getId())).isPresent();
    }

    @Test
    void 카카오_연결_끊기가_실패해도_탈퇴는_된다() {
        Member minsu = signedUp("탈퇴테스트민수", SocialProvider.KAKAO, "withdraw-test-kakao-1", null);
        kakao.fail = true;

        withdrawalService.withdraw(minsu.getId(), null);

        assertThat(reloaded(minsu).isWithdrawn()).isTrue();
    }

    @Test
    void 네이버_회원은_앱이_보낸_네이버_토큰으로_연결을_끊는다() {
        Member minsu = signedUp("탈퇴테스트민수", SocialProvider.NAVER, "withdraw-test-naver-1", null);

        withdrawalService.withdraw(minsu.getId(), "naver-token");

        assertThat(naver.revokedTokens).containsExactly("naver-token");
    }

    @Test
    void 네이버_토큰이_없어도_탈퇴는_되지만_네이버에는_보내지_않는다() {
        Member minsu = signedUp("탈퇴테스트민수", SocialProvider.NAVER, "withdraw-test-naver-1", null);

        withdrawalService.withdraw(minsu.getId(), null);

        assertThat(reloaded(minsu).isWithdrawn()).isTrue();
        assertThat(naver.revokedTokens).isEmpty();
    }

    @Test
    void Apple_회원은_잠가_둔_열쇠를_열어서_끊고_성공하면_열쇠를_지운다() {
        Member minsu = signedUp("탈퇴테스트민수", SocialProvider.APPLE, "withdraw-test-apple-1", "r-apple.test-only");

        withdrawalService.withdraw(minsu.getId(), null);

        assertThat(apple.revokedTokens).containsExactly("r-apple.test-only"); // 잠긴 값이 아니라 연 값
        assertThat(socialAccountRepository.findByMemberId(minsu.getId()).orElseThrow().getAppleRefreshToken())
                .isNull();
    }

    @Test
    void Apple_연결_끊기가_실패하면_다시_끊을_수_있게_열쇠를_남긴다() {
        Member minsu = signedUp("탈퇴테스트민수", SocialProvider.APPLE, "withdraw-test-apple-1", "r-apple.test-only");
        apple.fail = true;

        withdrawalService.withdraw(minsu.getId(), null);

        assertThat(reloaded(minsu).isWithdrawn()).isTrue();
        assertThat(socialAccountRepository.findByMemberId(minsu.getId()).orElseThrow().getAppleRefreshToken())
                .isNotNull();
    }

    @Test
    void 이미_탈퇴한_회원이면_401_INVALID_TOKEN이고_소셜에는_보내지_않는다() {
        Member minsu = signedUp("탈퇴테스트민수", SocialProvider.KAKAO, "withdraw-test-kakao-1", null);
        withdrawalService.withdraw(minsu.getId(), null);
        kakao.reset();

        assertThatThrownBy(() -> withdrawalService.withdraw(minsu.getId(), null))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_TOKEN);
        assertThat(kakao.unlinkedUserIds).isEmpty();
    }

    // ---- 진짜 소셜 클라이언트 대신 끼우는 가짜들 ----

    @TestConfiguration
    static class FakeSocialClients {

        @Bean
        @Primary
        RecordingKakaoClient recordingKakaoClient() {
            return new RecordingKakaoClient();
        }

        @Bean
        @Primary
        RecordingNaverClient recordingNaverClient() {
            return new RecordingNaverClient();
        }

        @Bean
        @Primary
        RecordingAppleClient recordingAppleClient(Clock clock) {
            return new RecordingAppleClient(clock);
        }
    }

    static class RecordingKakaoClient extends KakaoClient {
        final List<String> unlinkedUserIds = new CopyOnWriteArrayList<>();
        volatile boolean fail;

        RecordingKakaoClient() {
            super(RestClient.create(), new KakaoProperties(12345L, "https://kapi.kakao.test", "test-admin-key"));
        }

        void reset() {
            unlinkedUserIds.clear();
            fail = false;
        }

        @Override
        public void unlink(String kakaoUserId) {
            if (fail) {
                throw new HttpServerErrorException(HttpStatus.SERVICE_UNAVAILABLE);
            }
            unlinkedUserIds.add(kakaoUserId);
        }
    }

    static class RecordingNaverClient extends NaverClient {
        final List<String> revokedTokens = new CopyOnWriteArrayList<>();

        RecordingNaverClient() {
            super(RestClient.create(), new NaverProperties("https://openapi.naver.test", "https://nid.naver.test",
                    "test-client-id", "test-client-secret"));
        }

        void reset() {
            revokedTokens.clear();
        }

        @Override
        public void revoke(String naverAccessToken) {
            revokedTokens.add(naverAccessToken);
        }
    }

    static class RecordingAppleClient extends AppleClient {
        final List<String> revokedTokens = new CopyOnWriteArrayList<>();
        volatile boolean fail;

        RecordingAppleClient(Clock clock) {
            super(RestClient.create(), null, null,
                    new AppleProperties("com.kyh.travelplanner", "https://appleid.apple.test", null, null, null, null),
                    clock);
        }

        void reset() {
            revokedTokens.clear();
            fail = false;
        }

        @Override
        public void revoke(String refreshToken) {
            if (fail) {
                throw new HttpServerErrorException(HttpStatus.SERVICE_UNAVAILABLE);
            }
            revokedTokens.add(refreshToken);
        }
    }
}
