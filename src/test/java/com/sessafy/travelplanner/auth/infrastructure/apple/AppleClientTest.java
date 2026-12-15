package com.sessafy.travelplanner.auth.infrastructure.apple;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.common.exception.ErrorCode;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import java.security.KeyPair;
import java.security.PublicKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Date;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

// 진짜 Apple 쪽지는 만들 수 없으니, 테스트용 열쇠 한 쌍을 만들어 "Apple인 척" 도장을 찍는다.
// 가짜 견본 보관함은 "apple-kid"에만 그 열쇠의 공개키를 돌려준다.
class AppleClientTest {

    private static final String BUNDLE_ID = "com.kyh.travelplanner";
    private static final String APPLE_USER_ID = "001234.0a1b2c3d4e5f60718293a4b5c6d7e8f9.0123";
    private static final KeyPair APPLE_KEY_PAIR = Jwts.SIG.RS256.keyPair().build();
    private static final KeyPair HACKER_KEY_PAIR = Jwts.SIG.RS256.keyPair().build();

    private final Instant now = Instant.parse("2026-12-15T01:00:00Z");
    private final Clock clock = Clock.fixed(now, ZoneId.of("Asia/Seoul"));
    private AppleClient appleClient;

    @BeforeEach
    void setUp() {
        appleClient = new AppleClient(new FakeAppleKeyStore(clock),
                new AppleProperties(BUNDLE_ID, "https://appleid.apple.test"), clock);
    }

    // 진짜 Apple 쪽지와 같은 모양. 테스트마다 한 칸씩 바꿔 본다.
    private JwtBuilder appleToken() {
        return appleTokenFor(BUNDLE_ID);
    }

    private JwtBuilder appleTokenFor(String audience) {
        return Jwts.builder()
                .header().keyId("apple-kid").and()
                .issuer("https://appleid.apple.com")
                .audience().add(audience).and()
                .subject(APPLE_USER_ID)
                .issuedAt(Date.from(now.minus(Duration.ofMinutes(1))))
                .expiration(Date.from(now.plus(Duration.ofMinutes(9))))
                .signWith(APPLE_KEY_PAIR.getPrivate(), Jwts.SIG.RS256);
    }

    @Test
    void 진짜_쪽지면_Apple_회원_식별자를_돌려준다() {
        String userId = appleClient.fetchUserId(appleToken().compact());

        assertThat(userId).isEqualTo(APPLE_USER_ID);
    }

    @Test
    void 다른_앱에게_준_쪽지면_거절한다() {
        String fortuneAppToken = appleTokenFor("com.fortune.app").compact();

        assertRejected(fortuneAppToken);
    }

    @Test
    void Apple이_만들지_않은_쪽지면_거절한다() {
        String token = appleToken()
                .issuer("https://evil.example.com")
                .compact();

        assertRejected(token);
    }

    @Test
    void 기간이_지난_쪽지면_거절한다() {
        String token = appleToken()
                .issuedAt(Date.from(now.minus(Duration.ofMinutes(20))))
                .expiration(Date.from(now.minus(Duration.ofMinutes(10))))
                .compact();

        assertRejected(token);
    }

    @Test
    void 다른_열쇠로_도장을_찍은_위조_쪽지면_거절한다() {
        String forged = appleToken()
                .signWith(HACKER_KEY_PAIR.getPrivate(), Jwts.SIG.RS256)
                .compact();

        assertRejected(forged);
    }

    @Test
    void 도장이_없는_쪽지면_거절한다() {
        String unsigned = Jwts.builder()
                .issuer("https://appleid.apple.com")
                .audience().add(BUNDLE_ID).and()
                .subject(APPLE_USER_ID)
                .expiration(Date.from(now.plus(Duration.ofMinutes(9))))
                .compact();

        assertRejected(unsigned);
    }

    @Test
    void Apple_견본에_없는_kid면_거절한다() {
        String token = appleToken()
                .header().keyId("unknown-kid").and()
                .compact();

        assertRejected(token);
    }

    @Test
    void 회원_식별자가_없으면_거절한다() {
        String token = appleToken()
                .subject(null)
                .compact();

        assertRejected(token);
    }

    @Test
    void 쪽지_모양이_아니면_거절한다() {
        assertRejected("not-a-jwt");
    }

    private void assertRejected(String token) {
        assertThatThrownBy(() -> appleClient.fetchUserId(token))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.SOCIAL_AUTH_FAILED);
    }

    // 진짜 Apple을 부르지 않는다. "apple-kid"면 테스트용 Apple 공개키, 나머지는 거절.
    private static class FakeAppleKeyStore extends AppleKeyStore {
        FakeAppleKeyStore(Clock clock) {
            super(new AppleKeyFetcher(RestClient.create()), clock);
        }

        @Override
        public PublicKey find(String kid) {
            if (kid.equals("apple-kid")) {
                return APPLE_KEY_PAIR.getPublic();
            }
            throw new BusinessException(ErrorCode.SOCIAL_AUTH_FAILED);
        }
    }
}
