package com.sessafy.travelplanner.auth.infrastructure.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.common.exception.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Base64;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class JwtProviderTest {

    // 테스트 전용 키(진짜 서버 키 아님). 32바이트를 Base64로 바꾼 값.
    private static final String TEST_SECRET = Base64.getEncoder()
            .encodeToString("test-only-secret-key-32-bytes!!!".getBytes());
    private static final String OTHER_SECRET = Base64.getEncoder()
            .encodeToString("someone-elses-secret-key-32bytes".getBytes());
    private static final Duration ACCESS_TTL = Duration.ofMinutes(30);

    private MutableClock clock;
    private JwtProvider jwtProvider;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(Instant.parse("2026-12-13T01:00:00Z"));
        jwtProvider = new JwtProvider(new JwtProperties(TEST_SECRET, ACCESS_TTL, Duration.ofDays(30)), clock);
    }

    @Test
    void 만든_출입증에서_회원_번호를_꺼낸다() {
        String token = jwtProvider.createAccessToken(7L);

        assertThat(jwtProvider.parseMemberId(token)).isEqualTo(7L);
    }

    @Test
    void 삼십분_안에는_쓸_수_있고_지나면_만료() {
        String token = jwtProvider.createAccessToken(7L);

        clock.advance(Duration.ofMinutes(29).plusSeconds(59));
        assertThat(jwtProvider.parseMemberId(token)).isEqualTo(7L);

        clock.advance(Duration.ofSeconds(2));
        assertThatThrownBy(() -> jwtProvider.parseMemberId(token))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.TOKEN_EXPIRED);
    }

    @Test
    void 다른_키로_도장_찍은_출입증은_거절() {
        JwtProvider otherServer = new JwtProvider(
                new JwtProperties(OTHER_SECRET, ACCESS_TTL, Duration.ofDays(30)), clock);
        String forged = otherServer.createAccessToken(7L);

        assertThatThrownBy(() -> jwtProvider.parseMemberId(forged))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_TOKEN);
    }

    @Test
    void 내용을_고친_출입증은_거절() {
        String token = jwtProvider.createAccessToken(7L);
        String[] parts = token.split("\\.");
        // 내용 부분을 "회원 8번"으로 바꿔치기하고 도장은 그대로 둔다.
        String fakePayload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"sub\":\"8\",\"exp\":9999999999}".getBytes());
        String tampered = parts[0] + "." + fakePayload + "." + parts[2];

        assertThatThrownBy(() -> jwtProvider.parseMemberId(tampered))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_TOKEN);
    }

    @Test
    void 엉터리_문자열은_거절() {
        assertThatThrownBy(() -> jwtProvider.parseMemberId("not-a-jwt"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_TOKEN);
    }

    // 원하는 만큼 앞으로 돌릴 수 있는 시계.
    private static class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("Asia/Seoul");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }
}
