package com.sessafy.travelplanner.auth.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.github.benmanes.caffeine.cache.Ticker;
import com.sessafy.travelplanner.member.domain.SocialProvider;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SignupTokenStoreTest {

    private static final SignupCandidate KAKAO_USER = new SignupCandidate(SocialProvider.KAKAO, "4012345678");

    private FakeTicker ticker;
    private SignupTokenStore store;

    @BeforeEach
    void setUp() {
        ticker = new FakeTicker();
        store = new SignupTokenStore(ticker);
    }

    @Test
    void 발급한_토큰으로_소셜_계정을_꺼낸다() {
        String token = store.issue(KAKAO_USER);

        assertThat(store.find(token)).contains(KAKAO_USER);
    }

    @Test
    void 꺼내도_지워지지_않아서_다시_꺼낼_수_있다() {
        String token = store.issue(KAKAO_USER);

        store.find(token);

        assertThat(store.find(token)).contains(KAKAO_USER);
    }

    @Test
    void 지운_뒤에는_꺼낼_수_없다() {
        String token = store.issue(KAKAO_USER);

        store.remove(token);

        assertThat(store.find(token)).isEmpty();
    }

    @Test
    void 십분이_지나면_꺼낼_수_없다() {
        String token = store.issue(KAKAO_USER);

        ticker.advance(Duration.ofMinutes(9).plusSeconds(59));
        assertThat(store.find(token)).contains(KAKAO_USER);

        ticker.advance(Duration.ofSeconds(1));
        assertThat(store.find(token)).isEmpty();
    }

    @Test
    void 없는_토큰은_빈_값이다() {
        assertThat(store.find("made-up-token")).isEmpty();
    }

    @Test
    void 같은_사람이라도_발급할_때마다_다른_토큰이다() {
        assertThat(store.issue(KAKAO_USER)).isNotEqualTo(store.issue(KAKAO_USER));
    }

    // 진짜 시간을 기다리지 않고 원하는 만큼 시계를 앞으로 돌린다.
    private static class FakeTicker implements Ticker {
        private final AtomicLong nanos = new AtomicLong();

        @Override
        public long read() {
            return nanos.get();
        }

        void advance(Duration duration) {
            nanos.addAndGet(duration.toNanos());
        }
    }
}
