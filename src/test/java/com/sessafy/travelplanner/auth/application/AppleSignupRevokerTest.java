package com.sessafy.travelplanner.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.sessafy.travelplanner.auth.infrastructure.apple.AppleClient;
import com.sessafy.travelplanner.auth.infrastructure.apple.AppleProperties;
import com.sessafy.travelplanner.member.domain.Member;
import com.sessafy.travelplanner.member.domain.MemberRepository;
import com.sessafy.travelplanner.member.domain.SocialAccount;
import com.sessafy.travelplanner.member.domain.SocialAccountRepository;
import com.sessafy.travelplanner.member.domain.SocialProvider;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;

// 테스트용 PostgreSQL 컨테이너에서 돌리고 끝나면 되돌린다. Apple은 가짜로 바꿔 끼워서 "끊기 요청을 보냈는지"만 본다.
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class AppleSignupRevokerTest {

    private static final String APPLE_USER_ID = "001234.0a1b2c3d4e5f60718293a4b5c6d7e8f9.0123";
    private static final SignupCandidate APPLE_USER =
            new SignupCandidate(SocialProvider.APPLE, APPLE_USER_ID, "r-left-without-signup.test-only");

    @Autowired private SocialAccountRepository socialAccountRepository;
    @Autowired private MemberRepository memberRepository;

    private final Clock clock = Clock.fixed(Instant.parse("2026-12-15T01:00:00Z"), ZoneId.of("Asia/Seoul"));

    @Test
    void 가입하지_않은_사람이면_그_열쇠로_Apple_연결을_끊는다() {
        RecordingAppleClient apple = new RecordingAppleClient(clock, false);

        new AppleSignupRevoker(apple, socialAccountRepository).revokeIfAbandoned(APPLE_USER);

        assertThat(apple.revokedTokens).containsExactly("r-left-without-signup.test-only");
    }

    @Test
    void 같은_사람이_다른_임시_표로_이미_가입했으면_끊지_않는다() {
        LocalDateTime now = LocalDateTime.now(clock);
        Member member = memberRepository.save(Member.join("배고픈푸딩123", "color_sky", now));
        socialAccountRepository.save(SocialAccount.connect(member, SocialProvider.APPLE, APPLE_USER_ID, now));
        RecordingAppleClient apple = new RecordingAppleClient(clock, false);

        new AppleSignupRevoker(apple, socialAccountRepository).revokeIfAbandoned(APPLE_USER);

        // 끊으면 허락 전체가 취소되어 DB에 저장한 이 회원의 열쇠도 못 쓰게 된다.
        assertThat(apple.revokedTokens).isEmpty();
    }

    @Test
    void Apple이_실패해도_던지지_않는다() {
        RecordingAppleClient apple = new RecordingAppleClient(clock, true);

        // 던지면 일꾼 스레드에서 오류가 새어 나간다. 로그만 남기고 끝낸다.
        assertThatCode(() -> new AppleSignupRevoker(apple, socialAccountRepository).revokeIfAbandoned(APPLE_USER))
                .doesNotThrowAnyException();
    }

    private static class RecordingAppleClient extends AppleClient {
        private final List<String> revokedTokens = new ArrayList<>();
        private final boolean fail;

        RecordingAppleClient(Clock clock, boolean fail) {
            super(RestClient.create(), null, null,
                    new AppleProperties("com.kyh.travelplanner", "https://appleid.apple.test", null, null, null, null),
                    clock);
            this.fail = fail;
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
