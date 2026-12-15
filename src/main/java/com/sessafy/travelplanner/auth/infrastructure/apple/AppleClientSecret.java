package com.sessafy.travelplanner.auth.infrastructure.apple;

import io.jsonwebtoken.Jwts;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import org.springframework.stereotype.Component;

// Apple에게 "우리가 진짜 이 앱 주인이다"를 증명하는 증명서(client_secret)를 만든다.
// 1단계와 방향이 반대다. 1단계는 Apple 도장을 우리가 확인했고, 여기서는 우리 .p8 도장을 Apple이 확인한다.
//
// 모양 (Apple 문서 "Creating a client secret"):
//   머리말: { "alg": "ES256", "kid": Key ID }
//   내용:   { "iss": Team ID, "iat": 지금, "exp": 지금 + 5분, "aud": "https://appleid.apple.com", "sub": Bundle ID }
// Apple은 최대 6개월짜리까지 받지만, 새어 나가도 피해가 짧도록 부를 때마다 5분짜리로 새로 만든다.
@Component
public class AppleClientSecret {

    static final Duration TIME_TO_LIVE = Duration.ofMinutes(5);

    private final AppleProperties properties;
    private final PrivateKey privateKey;
    private final Clock clock;

    public AppleClientSecret(AppleProperties properties, Clock clock) {
        this.properties = properties;
        this.privateKey = readPrivateKey(properties.privateKey());
        this.clock = clock;
    }

    public String create() {
        Instant now = clock.instant();
        return Jwts.builder()
                .header().keyId(properties.keyId()).and()
                .issuer(properties.teamId())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(TIME_TO_LIVE)))
                // Apple은 aud를 배열이 아니라 글자 하나로 받는다. audience().add()는 배열로 만들어서 claim으로 넣는다.
                .claim("aud", AppleClient.ISSUER)
                .subject(properties.bundleId())
                .signWith(privateKey, Jwts.SIG.ES256)
                .compact();
    }

    // .p8 가운데 글자(Base64)를 진짜 비밀키 객체로 바꾼다. 값이 틀리면 서버가 켜지지 않는다.
    private static PrivateKey readPrivateKey(String base64) {
        if (base64 == null || base64.isBlank()) {
            throw new IllegalStateException("APPLE_PRIVATE_KEY가 비어 있습니다");
        }
        try {
            byte[] der = Base64.getDecoder().decode(base64);
            return KeyFactory.getInstance("EC").generatePrivate(new PKCS8EncodedKeySpec(der));
        } catch (IllegalArgumentException | GeneralSecurityException e) {
            // 원래 예외 메시지에 키 내용이 섞이지 않도록 예외를 감싸지 않고 새로 던진다.
            throw new IllegalStateException("APPLE_PRIVATE_KEY를 .p8 키로 읽지 못했습니다. 가운데 글자만 한 줄로 넣었는지 확인하세요");
        }
    }
}
