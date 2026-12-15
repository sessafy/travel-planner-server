package com.sessafy.travelplanner.auth.infrastructure.apple;

import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.common.exception.ErrorCode;
import java.security.PublicKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;
import org.springframework.stereotype.Component;

// Apple 도장 견본(공개키)을 서버 메모리에 보관하고, 쪽지의 kid로 찾아 준다.
//
// 로그인할 때마다 Apple에서 받아 오면 느리고 Apple이 멈추면 우리 로그인도 멈춘다. 그래서 보관해 둔다.
// Apple은 가끔 새 견본을 추가한다. 보관함에 없는 kid가 오면 그때 목록을 다시 받는다.
// 단, 다시 받기는 1분에 한 번까지다(2026-12-15 결정).
// 없는 kid를 1초에 1,000번 보내는 공격이 와도 Apple 요청은 1분에 1번이라,
// 우리 서버가 Apple을 두드리다 차단되거나 일꾼(스레드)이 Apple을 기다리느라 묶이지 않는다.
//
// 동시성:
// - 보관함(keys)은 통째로 새 Map을 만든 뒤 한 번에 바꿔 끼운다. 읽는 쪽이 반쯤 바뀐 목록을 보지 않는다.
//   volatile이라 바꿔 끼운 순간 모든 스레드가 새 목록을 본다.
// - 다시 받기는 잠금(lock)으로 한 번에 한 스레드만 한다. 새 kid 쪽지 100개가 동시에 와도 Apple 요청은 1번이고,
//   나머지는 기다렸다가 새 목록에서 찾는다.
// - 아는 kid는 잠금 없이 바로 찾는다. 대부분의 로그인은 이 길이라 느려지지 않는다.
@Component
public class AppleKeyStore {

    static final Duration REFRESH_COOLDOWN = Duration.ofMinutes(1);

    private final AppleKeyFetcher fetcher;
    private final Clock clock;
    private final ReentrantLock refreshLock = new ReentrantLock();

    private volatile Map<String, PublicKey> keys = Map.of();
    // 마지막으로 다시 받기를 "시도한" 시각. 실패한 시도도 센다.
    // Apple이 멈췄을 때도 1분에 한 번만 두드리게 하려는 것이다.
    private Instant lastRefreshAttemptAt;

    public AppleKeyStore(AppleKeyFetcher fetcher, Clock clock) {
        this.fetcher = fetcher;
        this.clock = clock;
    }

    // kid에 맞는 견본을 돌려준다. 다시 받아도 없으면(또는 1분 안이라 다시 받지 못하면) SOCIAL_AUTH_FAILED.
    public PublicKey find(String kid) {
        PublicKey key = keys.get(kid);
        if (key != null) {
            return key;
        }

        refreshLock.lock();
        try {
            // 기다리는 동안 다른 스레드가 이미 새 목록을 받아 왔을 수 있다. 그러면 다시 받지 않는다.
            key = keys.get(kid);
            if (key != null) {
                return key;
            }

            Instant now = clock.instant();
            if (lastRefreshAttemptAt != null && now.isBefore(lastRefreshAttemptAt.plus(REFRESH_COOLDOWN))) {
                throw new BusinessException(ErrorCode.SOCIAL_AUTH_FAILED);
            }
            lastRefreshAttemptAt = now;
            keys = Map.copyOf(fetcher.fetch());
            key = keys.get(kid);
        } finally {
            refreshLock.unlock();
        }

        if (key == null) {
            throw new BusinessException(ErrorCode.SOCIAL_AUTH_FAILED);
        }
        return key;
    }
}
