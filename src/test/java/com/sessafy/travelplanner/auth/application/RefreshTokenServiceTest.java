package com.sessafy.travelplanner.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sessafy.travelplanner.auth.domain.RefreshToken;
import com.sessafy.travelplanner.auth.domain.RefreshTokenRepository;
import com.sessafy.travelplanner.auth.infrastructure.jwt.JwtProperties;
import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.common.exception.ErrorCode;
import com.sessafy.travelplanner.member.domain.Member;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

// 테스트용 PostgreSQL 컨테이너(Flyway로 만든 진짜 표)에서 돌린다. 테스트마다 끝나면 되돌려서(rollback) 데이터가 남지 않는다.
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class RefreshTokenServiceTest {

    private static final Duration REFRESH_TTL = Duration.ofDays(30);

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private TestEntityManager em;

    private MutableClock clock;
    private RefreshTokenService service;
    private Long memberId;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(Instant.parse("2026-12-01T01:00:00Z"));
        service = new RefreshTokenService(refreshTokenRepository,
                new JwtProperties("unused", Duration.ofMinutes(30), REFRESH_TTL), clock);
        Member member = em.persistAndFlush(
                Member.join("테스트회원", "color_lavender", LocalDateTime.now(clock)));
        memberId = member.getId();
    }

    @Test
    void 발급하면_DB에는_원문이_아니라_해시가_남는다() {
        String token = service.issue(memberId);

        RefreshToken saved = refreshTokenRepository.findAll().getFirst();
        assertThat(saved.getTokenHash()).hasSize(64).isNotEqualTo(token);
        assertThat(saved.getMemberId()).isEqualTo(memberId);
    }

    @Test
    void 재발급하면_새_토큰을_주고_옛_토큰은_더_못_쓴다() {
        String r1 = service.issue(memberId);

        RotatedRefreshToken rotated = service.rotate(r1);

        assertThat(rotated.memberId()).isEqualTo(memberId);
        assertThat(rotated.refreshToken()).isNotEqualTo(r1);
        assertThatThrownBy(() -> service.rotate(r1))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_TOKEN);
    }

    @Test
    void 새_토큰은_재발급한_시각부터_다시_30일이다() {
        String r1 = service.issue(memberId);          // 12월 1일 발급, 12월 31일 만료

        clock.advance(Duration.ofDays(20));           // 12월 21일에 다시 엶
        String r2 = service.rotate(r1).refreshToken(); // 1월 20일 만료

        clock.advance(Duration.ofDays(25));           // 1월 15일: 처음 로그인부터는 45일째
        assertThat(service.rotate(r2).memberId()).isEqualTo(memberId);
    }

    @Test
    void 삼십일_넘게_안_쓰면_재발급_실패() {
        String r1 = service.issue(memberId);

        clock.advance(REFRESH_TTL);

        assertThatThrownBy(() -> service.rotate(r1))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_TOKEN);
    }

    @Test
    void 로그아웃한_토큰으로는_재발급_실패() {
        String r1 = service.issue(memberId);

        service.revoke(r1);

        assertThatThrownBy(() -> service.rotate(r1))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_TOKEN);
    }

    @Test
    void 로그아웃은_그_기기_토큰만_지운다() {
        String phone = service.issue(memberId);
        String tablet = service.issue(memberId);

        service.revoke(phone);

        assertThat(service.rotate(tablet).memberId()).isEqualTo(memberId);
    }

    @Test
    void 없는_토큰은_재발급_실패() {
        assertThatThrownBy(() -> service.rotate("made-up-token"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_TOKEN);
    }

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
