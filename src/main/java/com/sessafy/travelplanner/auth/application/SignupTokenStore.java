package com.sessafy.travelplanner.auth.application;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.RemovalCause;
import com.github.benmanes.caffeine.cache.Scheduler;
import com.github.benmanes.caffeine.cache.Ticker;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.Optional;
import jakarta.annotation.PreDestroy;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

// 가입용 임시 토큰 보관함. 약관 동의 전이라 DB에 남기지 않고 서버 메모리에만 둔다(2026-12-07 팀 결정).
//
// - 꺼낼 때(find)는 지우지 않는다. 약관을 빠뜨려 400을 받은 사람이 같은 토큰으로 다시 가입할 수 있다.
// - 가입이 DB에 확정된 뒤 remove로 지운다.
// - 같은 토큰으로 가입이 동시에 두 번 와도 social_accounts의 UNIQUE가 하나만 저장되게 막는다(409 ALREADY_SIGNED_UP).
// - 서버를 다시 켜면 모두 사라진다. 그때 가입 중이던 사람은 다시 로그인한다.
//   그때 들어 있던 Apple 열쇠는 끊지 못한다(메모리에만 두기로 한 결정의 한계).
//
// Apple 열쇠가 든 칸이 저절로 사라지면(10분 만료, 칸 수 상한) Apple 연결을 끊는다(onRemoval).
//
// Caffeine 캐시는 여러 요청이 동시에 써도 안전하다.
@Component
public class SignupTokenStore {

    static final Duration TIME_TO_LIVE = Duration.ofMinutes(10);
    // 로그인만 계속 반복하는 요청이 와도 메모리가 끝없이 커지지 않게 상한을 둔다.
    private static final long MAX_SIZE = 10_000;
    private static final int TOKEN_BYTES = 32;

    // 정리 일을 하는 일꾼 수. Apple 끊기 요청은 가끔만 생겨서 2명이면 충분하다.
    private static final int CLEANUP_THREADS = 2;

    private final Cache<String, SignupCandidate> cache;
    private final Executor cleanupExecutor;
    private final Consumer<SignupCandidate> abandonedAppleSignup;
    private final SecureRandom random = new SecureRandom();

    @Autowired
    public SignupTokenStore(AppleSignupRevoker revoker) {
        // systemScheduler: Caffeine에 알람 시계를 단다. 없으면 만료된 칸은 누군가 보관함을 쓸 때에야 정리되어,
        // 새벽처럼 로그인이 없으면 몇 시간 늦게 끊긴다.
        // 일꾼: Apple 끊기처럼 몇 초 걸릴 수 있는 요청을 보낸다. 공용 일꾼(ForkJoinPool.commonPool)을 쓰면
        // Apple 응답을 기다리는 동안 서버의 다른 일이 밀릴 수 있어 따로 둔다.
        // (Executor를 Spring bean으로 등록하면 Spring Boot 기본 일꾼이 꺼져서, 여기 안에서 만든다.)
        this(Ticker.systemTicker(), Scheduler.systemScheduler(),
                Executors.newFixedThreadPool(CLEANUP_THREADS, Thread.ofPlatform().name("signup-cleanup-", 0).factory()),
                revoker::revokeIfAbandoned);
    }

    // 테스트에서는 시계(ticker)를 바깥에서 넣어 10분이 지난 상황을 바로 만들고,
    // 일꾼을 Runnable::run(부른 스레드에서 바로 실행)으로 넣어 결과를 바로 확인한다.
    SignupTokenStore(Ticker ticker, Scheduler scheduler, Executor cleanupExecutor,
                     Consumer<SignupCandidate> abandonedAppleSignup) {
        this.cleanupExecutor = cleanupExecutor;
        this.abandonedAppleSignup = abandonedAppleSignup;
        this.cache = Caffeine.newBuilder()
                .expireAfterWrite(TIME_TO_LIVE)
                .maximumSize(MAX_SIZE)
                .ticker(ticker)
                .scheduler(scheduler)
                // 칸이 사라졌을 때 처리(Apple 요청 포함)는 이 일꾼이 한다. 로그인·가입 요청은 기다리지 않는다.
                .executor(cleanupExecutor)
                .removalListener((String token, SignupCandidate candidate, RemovalCause cause) ->
                        onRemoval(candidate, cause))
                .build();
    }

    public String issue(SignupCandidate candidate) {
        String token = newToken();
        cache.put(token, candidate);
        return token;
    }

    public Optional<SignupCandidate> find(String token) {
        return Optional.ofNullable(cache.getIfPresent(token));
    }

    public void remove(String token) {
        cache.invalidate(token);
    }

    // 서버가 꺼질 때 일꾼도 정리해서 스레드가 남지 않게 한다.
    // 아직 못 한 끊기 요청은 버린다(서버를 다시 켜면 보관함이 비는 것과 같은 한계).
    @PreDestroy
    void shutdown() {
        if (cleanupExecutor instanceof ExecutorService executorService) {
            executorService.shutdown();
        }
    }

    // 테스트용: 만료된 칸을 지금 바로 정리한다(알람 시계를 기다리지 않는다).
    void cleanUp() {
        cache.cleanUp();
    }

    private void onRemoval(SignupCandidate candidate, RemovalCause cause) {
        // 카카오·네이버, 또는 열쇠 없이 들어온 칸은 끊을 것이 없다.
        if (candidate == null || candidate.appleRefreshToken() == null) {
            return;
        }
        // wasEvicted: 저절로 사라진 경우(EXPIRED 10분 만료, SIZE 칸 수 상한)만 true.
        // 서버가 직접 지운 경우(EXPLICIT, 가입 성공)는 false라서 끊지 않는다.
        if (!cause.wasEvicted()) {
            return;
        }
        // 같은 사람이 다시 로그인해서 다른 칸으로 가입하는 중이면 끊지 않는다.
        // 끊으면 허락 전체가 취소되어 그 칸의 새 열쇠도 못 쓰게 된다. 그 칸이 사라질 때 다시 판단한다.
        if (hasOtherCandidateFor(candidate)) {
            return;
        }
        abandonedAppleSignup.accept(candidate);
    }

    // 만료됐지만 아직 정리되지 않은 칸은 asMap()에서 보이지 않는다. 그런 칸은 정리될 때 따로 판단된다.
    private boolean hasOtherCandidateFor(SignupCandidate candidate) {
        return cache.asMap().values().stream()
                .anyMatch(other -> other.provider() == candidate.provider()
                        && other.providerUserId().equals(candidate.providerUserId()));
    }

    // 추측할 수 없는 무작위 문자열(32바이트 = 43글자). 순서 번호를 쓰면 남의 토큰을 짐작할 수 있다.
    private String newToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
