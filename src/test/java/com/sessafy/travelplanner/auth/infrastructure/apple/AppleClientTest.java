package com.sessafy.travelplanner.auth.infrastructure.apple;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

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
import java.util.Base64;
import java.util.Map;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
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
    private static final String API_URL = "https://appleid.apple.test";
    private static final String APPLE_REFRESH_TOKEN = "r0123456789abcdef0123456789abcdef.0.abcd.test-only";

    private MockRestServiceServer appleServer;
    private AppleClient appleClient;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl(API_URL);
        appleServer = MockRestServiceServer.bindTo(builder).build();
        appleClient = new AppleClient(builder.build(), new FakeAppleKeyStore(clock), new FakeClientSecret(clock),
                new AppleProperties(BUNDLE_ID, API_URL, null, null, null, null), clock);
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

    // ---- 교환권 → Apple 열쇠 ----

    private void appleAnswersToken(String idToken) {
        appleServer.expect(requestTo(API_URL + "/auth/token"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().formDataContains(Map.of(
                        "client_id", BUNDLE_ID,
                        "client_secret", "test-client-secret",
                        "code", "apple-code",
                        "grant_type", "authorization_code")))
                .andRespond(withSuccess("""
                        {"access_token": "a-test", "token_type": "Bearer", "expires_in": 3600,
                         "refresh_token": "%s", "id_token": "%s"}
                        """.formatted(APPLE_REFRESH_TOKEN, idToken), MediaType.APPLICATION_JSON));
    }

    @Test
    void 교환권을_보내면_Apple_열쇠를_돌려준다() {
        appleAnswersToken(appleToken().compact());

        String refreshToken = appleClient.exchangeCode("apple-code", APPLE_USER_ID);

        assertThat(refreshToken).isEqualTo(APPLE_REFRESH_TOKEN);
        appleServer.verify();
    }

    @Test
    void 교환권_주인이_로그인한_사람과_다르면_거절한다() {
        // 쪽지는 민수(APPLE_USER_ID), 교환권은 나쁜 사람 것
        appleAnswersToken(appleToken().subject("001999.bad-person").compact());

        assertThatThrownBy(() -> appleClient.exchangeCode("apple-code", APPLE_USER_ID))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.SOCIAL_AUTH_FAILED);
    }

    @Test
    void 교환_결과의_쪽지가_위조면_거절한다() {
        appleAnswersToken(appleToken().signWith(HACKER_KEY_PAIR.getPrivate(), Jwts.SIG.RS256).compact());

        assertThatThrownBy(() -> appleClient.exchangeCode("apple-code", APPLE_USER_ID))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.SOCIAL_AUTH_FAILED);
    }

    @Test
    void 교환권이_틀렸거나_5분이_지나면_거절한다() {
        appleServer.expect(requestTo(API_URL + "/auth/token"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\": \"invalid_grant\"}"));

        assertThatThrownBy(() -> appleClient.exchangeCode("apple-code", APPLE_USER_ID))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.SOCIAL_AUTH_FAILED);
    }

    @Test
    void Apple_서버_오류는_그대로_던진다() {
        appleServer.expect(requestTo(API_URL + "/auth/token")).andRespond(withServerError());

        assertThatThrownBy(() -> appleClient.exchangeCode("apple-code", APPLE_USER_ID))
                .isInstanceOf(HttpServerErrorException.class);
    }

    // ---- Apple 연결 끊기 ----

    @Test
    void 연결_끊기는_Apple_문서_모양대로_열쇠를_보낸다() {
        appleServer.expect(requestTo(API_URL + "/auth/revoke"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().formDataContains(Map.of(
                        "client_id", BUNDLE_ID,
                        "client_secret", "test-client-secret",
                        "token", APPLE_REFRESH_TOKEN,
                        "token_type_hint", "refresh_token")))
                .andRespond(withSuccess()); // Apple은 성공하면 본문 없이 200

        appleClient.revoke(APPLE_REFRESH_TOKEN);

        appleServer.verify();
    }

    @Test
    void 연결_끊기를_Apple이_거절하면_던진다() {
        appleServer.expect(requestTo(API_URL + "/auth/revoke"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\": \"invalid_client\"}"));

        assertThatThrownBy(() -> appleClient.revoke(APPLE_REFRESH_TOKEN))
                .isInstanceOf(HttpClientErrorException.class);
    }

    private void assertRejected(String token) {
        assertThatThrownBy(() -> appleClient.fetchUserId(token))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.SOCIAL_AUTH_FAILED);
    }

    // 증명서 만들기는 AppleClientSecretTest에서 따로 본다. 여기서는 정해진 글자를 돌려준다.
    private static class FakeClientSecret extends AppleClientSecret {
        FakeClientSecret(Clock clock) {
            super(new AppleProperties(BUNDLE_ID, API_URL, "TEAMID1234", "KEYID12345",
                    Base64.getEncoder().encodeToString(Jwts.SIG.ES256.keyPair().build().getPrivate().getEncoded()),
                    null), clock);
        }

        @Override
        public String create() {
            return "test-client-secret";
        }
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
