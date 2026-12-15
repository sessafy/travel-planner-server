package com.sessafy.travelplanner.auth.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.github.benmanes.caffeine.cache.Scheduler;
import com.github.benmanes.caffeine.cache.Ticker;
import com.sessafy.travelplanner.member.domain.SocialProvider;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SignupTokenStoreTest {

    private static final SignupCandidate KAKAO_USER = new SignupCandidate(SocialProvider.KAKAO, "4012345678");
    private static final String APPLE_USER_ID = "001234.0a1b2c3d4e5f60718293a4b5c6d7e8f9.0123";
    private static final SignupCandidate APPLE_USER_FIRST =
            new SignupCandidate(SocialProvider.APPLE, APPLE_USER_ID, "r-first-login.test-only");
    private static final SignupCandidate APPLE_USER_SECOND =
            new SignupCandidate(SocialProvider.APPLE, APPLE_USER_ID, "r-second-login.test-only");

    private FakeTicker ticker;
    // "가입 안 하고 떠남"으로 넘겨진 칸들. 진짜로는 AppleSignupRevoker가 받아서 Apple 연결을 끊는다.
    private List<SignupCandidate> abandoned;
    private SignupTokenStore store;

    @BeforeEach
    void setUp() {
        ticker = new FakeTicker();
        abandoned = new CopyOnWriteArrayList<>();
        // 알람 시계는 끄고 cleanUp()으로 직접 정리한다. 일꾼은 부른 스레드에서 바로 실행한다.
        store = new SignupTokenStore(ticker, Scheduler.disabledScheduler(), Runnable::run, abandoned::add);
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

    // ---- 칸이 사라질 때 Apple 연결 끊기 ----

    @Test
    void Apple로_로그인하고_10분_안에_가입하지_않으면_끊기로_넘긴다() {
        store.issue(APPLE_USER_FIRST);

        ticker.advance(Duration.ofMinutes(10));
        store.cleanUp();

        assertThat(abandoned).containsExactly(APPLE_USER_FIRST);
    }

    @Test
    void 가입이_끝나서_서버가_지운_칸은_끊지_않는다() {
        String token = store.issue(APPLE_USER_FIRST);

        store.remove(token);
        store.cleanUp();

        assertThat(abandoned).isEmpty();
    }

    @Test
    void 카카오_칸은_만료돼도_끊을_것이_없다() {
        store.issue(KAKAO_USER);

        ticker.advance(Duration.ofMinutes(10));
        store.cleanUp();

        assertThat(abandoned).isEmpty();
    }

    @Test
    void 같은_사람이_다시_로그인해서_가입_중이면_옛_칸이_만료돼도_끊지_않는다() {
        store.issue(APPLE_USER_FIRST);                  // 14:00 첫 로그인
        ticker.advance(Duration.ofMinutes(3));
        store.issue(APPLE_USER_SECOND);                 // 14:03 다시 로그인

        ticker.advance(Duration.ofMinutes(7));          // 14:10 첫 칸만 만료
        store.cleanUp();

        assertThat(abandoned).isEmpty();
    }

    @Test
    void 다시_로그인한_칸까지_만료되면_그때_끊는다() {
        store.issue(APPLE_USER_FIRST);
        ticker.advance(Duration.ofMinutes(3));
        store.issue(APPLE_USER_SECOND);

        ticker.advance(Duration.ofMinutes(7));
        store.cleanUp();                                // 14:10 첫 칸: 두 번째 칸이 있어서 넘어감
        ticker.advance(Duration.ofMinutes(3));
        store.cleanUp();                                // 14:13 두 번째 칸: 이제 남은 칸이 없음

        assertThat(abandoned).containsExactly(APPLE_USER_SECOND);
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
