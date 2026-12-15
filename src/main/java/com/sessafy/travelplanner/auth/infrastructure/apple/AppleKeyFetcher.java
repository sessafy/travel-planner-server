package com.sessafy.travelplanner.auth.infrastructure.apple;

import io.jsonwebtoken.security.Jwk;
import io.jsonwebtoken.security.JwkSet;
import io.jsonwebtoken.security.Jwks;
import java.security.Key;
import java.security.PublicKey;
import java.util.HashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

// Apple이 공개해 둔 도장 견본(공개키) 목록을 받아 온다. GET https://appleid.apple.com/auth/keys
// 응답 예: { "keys": [ { "kid": "GNCf4J83Oh", "kty": "RSA", "alg": "RS256", "n": "...", "e": "AQAB" }, ... ] }
// 돌려주는 값: kid(견본 이름표) → 공개키
//
// 언제 다시 받을지는 여기서 정하지 않는다. 그건 AppleKeyStore가 정한다.
// Apple 서버 오류나 시간 초과는 그대로 던져서 500으로 응답된다(카카오·네이버와 같다).
@Component
public class AppleKeyFetcher {

    private static final String KEYS_PATH = "/auth/keys";

    private final RestClient appleRestClient;

    public AppleKeyFetcher(@Qualifier("appleRestClient") RestClient appleRestClient) {
        this.appleRestClient = appleRestClient;
    }

    public Map<String, PublicKey> fetch() {
        String body = appleRestClient.get()
                .uri(KEYS_PATH)
                .retrieve()
                .body(String.class);

        // JSON 모양의 견본을 jjwt가 진짜 공개키 객체로 바꿔 준다.
        JwkSet jwkSet = Jwks.setParser().build().parse(body);
        Map<String, PublicKey> keys = new HashMap<>();
        for (Jwk<?> jwk : jwkSet.getKeys()) {
            Key key = jwk.toKey();
            if (jwk.getId() != null && key instanceof PublicKey publicKey) {
                keys.put(jwk.getId(), publicKey);
            }
        }
        return keys;
    }
}
