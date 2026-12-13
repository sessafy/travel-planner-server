package com.sessafy.travelplanner.auth.application;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.Optional;
import org.springframework.stereotype.Component;

// 가입용 임시 토큰 보관함. 약관 동의 전이라 DB에 남기지 않고 서버 메모리에만 둔다(2026-12-07 팀 결정).
//
// - 꺼낼 때(find)는 지우지 않는다. 약관을 빠뜨려 400을 받은 사람이 같은 토큰으로 다시 가입할 수 있다.
// - 가입이 성공한 뒤 remove로 지운다.
// - 같은 토큰으로 가입이 동시에 두 번 와도 social_accounts의 UNIQUE가 하나만 저장되게 막는다(409 ALREADY_SIGNED_UP).
// - 서버를 다시 켜면 모두 사라진다. 그때 가입 중이던 사람은 다시 로그인한다.
//
// Caffeine 캐시는 여러 요청이 동시에 써도 안전하다.
@Component
public class SignupTokenStore {

    static final Duration TIME_TO_LIVE = Duration.ofMinutes(10);
    // 로그인만 계속 반복하는 요청이 와도 메모리가 끝없이 커지지 않게 상한을 둔다.
    private static final long MAX_SIZE = 10_000;
    private static final int TOKEN_BYTES = 32;

    private final Cache<String, SignupCandidate> cache;
    private final SecureRandom random = new SecureRandom();

    public SignupTokenStore() {
        this(Ticker.systemTicker());
    }

    // 테스트에서는 시계(ticker)를 바깥에서 넣어 10분이 지난 상황을 바로 만든다.
    SignupTokenStore(Ticker ticker) {
        this.cache = Caffeine.newBuilder()
                .expireAfterWrite(TIME_TO_LIVE)
                .maximumSize(MAX_SIZE)
                .ticker(ticker)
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

    // 추측할 수 없는 무작위 문자열(32바이트 = 43글자). 순서 번호를 쓰면 남의 토큰을 짐작할 수 있다.
    private String newToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
