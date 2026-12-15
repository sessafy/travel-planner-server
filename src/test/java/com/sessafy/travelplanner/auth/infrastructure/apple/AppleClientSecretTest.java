package com.sessafy.travelplanner.auth.infrastructure.apple;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Base64;
import java.util.Date;
import org.junit.jupiter.api.Test;

// 진짜 .p8 대신 테스트용 EC 열쇠 한 쌍을 만들어서, 증명서에 찍힌 도장과 내용을 확인한다.
class AppleClientSecretTest {

    private static final KeyPair TEST_P8 = Jwts.SIG.ES256.keyPair().build();
    private final Instant now = Instant.parse("2026-12-15T01:00:00Z");
    private final Clock clock = Clock.fixed(now, ZoneId.of("Asia/Seoul"));

    private AppleProperties properties(String privateKey) {
        return new AppleProperties("com.kyh.travelplanner", "https://appleid.apple.test",
                "TEAMID1234", "KEYID12345", privateKey, null);
    }

    @Test
    void Apple_문서_모양대로_증명서를_만들고_p8로_도장을_찍는다() {
        String p8Body = Base64.getEncoder().encodeToString(TEST_P8.getPrivate().getEncoded());
        String secret = new AppleClientSecret(properties(p8Body), clock).create();

        Jws<Claims> parsed = Jwts.parser()
                .verifyWith(TEST_P8.getPublic())
                .clock(() -> Date.from(now))
                .build()
                .parseSignedClaims(secret);

        assertThat(parsed.getHeader().getAlgorithm()).isEqualTo("ES256");
        assertThat(parsed.getHeader().getKeyId()).isEqualTo("KEYID12345");
        Claims claims = parsed.getPayload();
        assertThat(claims.getIssuer()).isEqualTo("TEAMID1234");
        assertThat(claims.getSubject()).isEqualTo("com.kyh.travelplanner");
        assertThat(claims.getIssuedAt()).isEqualTo(Date.from(now));
        assertThat(claims.getExpiration()).isEqualTo(Date.from(now.plus(AppleClientSecret.TIME_TO_LIVE)));
        // Apple은 aud를 배열이 아니라 글자 하나로 받는다.
        String payloadJson = new String(Base64.getUrlDecoder().decode(secret.split("\\.")[1]), StandardCharsets.UTF_8);
        assertThat(payloadJson).contains("\"aud\":\"https://appleid.apple.com\"");
    }

    @Test
    void p8_값이_틀리면_서버가_켜지지_않고_오류에_키_내용이_섞이지_않는다() {
        assertThatThrownBy(() -> new AppleClientSecret(properties("not-a-p8-key"), clock))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageNotContaining("not-a-p8-key")
                .hasNoCause();
    }
}
