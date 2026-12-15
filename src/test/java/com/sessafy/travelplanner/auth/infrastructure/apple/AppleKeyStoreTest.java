package com.sessafy.travelplanner.auth.infrastructure.apple;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.common.exception.ErrorCode;
import io.jsonwebtoken.Jwts;
import java.security.PublicKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

class AppleKeyStoreTest {

    private static final PublicKey OLD_KEY = Jwts.SIG.RS256.keyPair().build().getPublic();
    private static final PublicKey NEW_KEY = Jwts.SIG.RS256.keyPair().build().getPublic();

    private MovableClock clock;
    private FakeAppleKeyFetcher fetcher;
    private AppleKeyStore keyStore;

    @BeforeEach
    void setUp() {
        clock = new MovableClock(Instant.parse("2026-12-15T01:00:00Z"));
        fetcher = new FakeAppleKeyFetcher();
        fetcher.applePublishes(Map.of("old-kid", OLD_KEY));
        keyStore = new AppleKeyStore(fetcher, clock);
    }

    @Test
    void 처음에는_Apple에서_받아_오고_그다음부터는_보관한_견본을_쓴다() {
        assertThat(keyStore.find("old-kid")).isEqualTo(OLD_KEY);
        assertThat(keyStore.find("old-kid")).isEqualTo(OLD_KEY);
        assertThat(keyStore.find("old-kid")).isEqualTo(OLD_KEY);

        assertThat(fetcher.calls.get()).isEqualTo(1);
    }

    @Test
    void 모르는_kid가_오면_1분이_지난_뒤에는_다시_받아서_새_견본을_찾는다() {
        keyStore.find("old-kid");
        fetcher.applePublishes(Map.of("old-kid", OLD_KEY, "new-kid", NEW_KEY));
        clock.passes(Duration.ofMinutes(1));

        assertThat(keyStore.find("new-kid")).isEqualTo(NEW_KEY);
        assertThat(fetcher.calls.get()).isEqualTo(2);
    }

    @Test
    void 마지막으로_받은_지_1분이_안_됐으면_다시_받지_않고_거절한다() {
        keyStore.find("old-kid");
        clock.passes(Duration.ofSeconds(59));

        for (int i = 0; i < 1000; i++) {
            String randomKid = "random-" + i;
            assertThatThrownBy(() -> keyStore.find(randomKid))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.SOCIAL_AUTH_FAILED);
        }
        // 없는 kid를 1,000번 보내도 Apple 요청은 처음 1번뿐이다.
        assertThat(fetcher.calls.get()).isEqualTo(1);
    }

    @Test
    void 다시_받아도_없는_kid면_거절한다() {
        keyStore.find("old-kid");
        clock.passes(Duration.ofMinutes(1));

        assertThatThrownBy(() -> keyStore.find("made-up-kid"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.SOCIAL_AUTH_FAILED);
        assertThat(fetcher.calls.get()).isEqualTo(2);
    }

    @Test
    void Apple이_실패한_시도도_1분_제한에_센다() {
        fetcher.appleIsDown = true;
        assertThatThrownBy(() -> keyStore.find("old-kid")).isInstanceOf(IllegalStateException.class);

        // Apple이 멈춘 동안 1분 안에 다시 온 요청은 Apple을 또 두드리지 않는다.
        assertThatThrownBy(() -> keyStore.find("old-kid"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.SOCIAL_AUTH_FAILED);
        assertThat(fetcher.calls.get()).isEqualTo(1);

        // 1분 뒤 Apple이 살아나면 다시 받는다.
        fetcher.appleIsDown = false;
        clock.passes(Duration.ofMinutes(1));
        assertThat(keyStore.find("old-kid")).isEqualTo(OLD_KEY);
    }

    @Test
    void 새_kid_쪽지_100개가_동시에_와도_Apple_요청은_1번이다() throws Exception {
        keyStore.find("old-kid");
        fetcher.applePublishes(Map.of("old-kid", OLD_KEY, "new-kid", NEW_KEY));
        clock.passes(Duration.ofMinutes(1));

        int threads = 100;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<PublicKey>> results = new ArrayList<>();
        try {
            for (int i = 0; i < threads; i++) {
                results.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    return keyStore.find("new-kid");
                }));
            }
            ready.await();
            start.countDown();

            for (Future<PublicKey> result : results) {
                assertThat(result.get()).isEqualTo(NEW_KEY);
            }
        } finally {
            executor.shutdownNow();
        }
        // 처음 1번 + 새 kid 때문에 1번 = 2번
        assertThat(fetcher.calls.get()).isEqualTo(2);
    }

    // 진짜 Apple을 부르지 않는다. 몇 번 불렸는지 센다. 여러 스레드가 부를 수 있어 AtomicInteger를 쓴다.
    private static class FakeAppleKeyFetcher extends AppleKeyFetcher {
        private final AtomicInteger calls = new AtomicInteger();
        private volatile Map<String, PublicKey> published = Map.of();
        private volatile boolean appleIsDown;

        FakeAppleKeyFetcher() {
            super(RestClient.create());
        }

        void applePublishes(Map<String, PublicKey> keys) {
            published = Map.copyOf(keys);
        }

        @Override
        public Map<String, PublicKey> fetch() {
            calls.incrementAndGet();
            if (appleIsDown) {
                throw new IllegalStateException("Apple 서버 오류");
            }
            return new HashMap<>(published);
        }
    }

    // 테스트에서 "1분 지났다"를 바로 만들기 위한 시계.
    private static class MovableClock extends Clock {
        private volatile Instant now;

        MovableClock(Instant now) {
            this.now = now;
        }

        void passes(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }
}
