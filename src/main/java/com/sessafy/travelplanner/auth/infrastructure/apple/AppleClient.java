package com.sessafy.travelplanner.auth.infrastructure.apple;

import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.common.exception.ErrorCode;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwsHeader;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.LocatorAdapter;
import java.security.Key;
import java.time.Clock;
import java.util.Date;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

// 앱이 보낸 Apple identityToken(Apple 도장이 찍힌 쪽지, JWT)을 확인하고 Apple 회원 식별자(sub)를 꺼낸다.
// 카카오·네이버처럼 Apple에 "누구 토큰이야?"라고 묻지 않는다. 도장을 Apple 공개키로 직접 확인한다.
//
// 확인하는 것 (하나라도 틀리면 SOCIAL_AUTH_FAILED):
//   1. 도장: 쪽지 머리말의 kid로 Apple 견본을 찾아 서명이 맞는지
//   2. iss: https://appleid.apple.com 이 만든 쪽지인지
//   3. aud: 우리 앱(Bundle ID)에게 준 쪽지인지. 다른 앱에서 받은 민수의 쪽지는 여기서 막힌다.
//   4. exp: 아직 유효한지
//   5. sub: 회원 식별자가 있는지
// 회원 식별자는 앱이 보낸 값이 아니라 도장이 확인된 쪽지 안에서만 꺼낸다.
//
// exchangeCode: 처음 온 사람의 교환권(authorizationCode)을 Apple refresh token으로 바꾼다.
// 이 열쇠는 탈퇴 때 Apple 연결을 끊는 데 쓴다(앱스토어 심사 규칙).
//
// revoke: 열쇠로 Apple 연결을 끊는다. 가입하지 않고 떠난 사람(임시 표 만료)과 탈퇴한 회원에게 쓴다.
@Component
public class AppleClient {

    static final String ISSUER = "https://appleid.apple.com";
    private static final String TOKEN_PATH = "/auth/token";
    private static final String REVOKE_PATH = "/auth/revoke";

    private final RestClient appleRestClient;
    private final AppleClientSecret clientSecret;
    private final String bundleId;
    private final JwtParser parser;

    public AppleClient(@Qualifier("appleRestClient") RestClient appleRestClient, AppleKeyStore keyStore,
                       AppleClientSecret clientSecret, AppleProperties properties, Clock clock) {
        this.appleRestClient = appleRestClient;
        this.clientSecret = clientSecret;
        this.bundleId = properties.bundleId();
        this.parser = Jwts.parser()
                // 쪽지마다 머리말의 kid를 보고 맞는 견본을 고른다.
                .keyLocator(new LocatorAdapter<Key>() {
                    @Override
                    protected Key locate(JwsHeader header) {
                        String kid = header.getKeyId();
                        if (kid == null || kid.isBlank()) {
                            throw new BusinessException(ErrorCode.SOCIAL_AUTH_FAILED);
                        }
                        return keyStore.find(kid);
                    }
                })
                .requireIssuer(ISSUER)
                .requireAudience(properties.bundleId())
                // 유효기간 판단에도 주입받은 시계를 쓴다. 그래야 테스트에서 "만료된 쪽지"를 만들 수 있다.
                .clock(() -> Date.from(clock.instant()))
                .build();
    }

    // 쪽지가 진짜이고 우리 앱 것이면 Apple 회원 식별자(sub)를 돌려준다.
    // Apple 견본 목록을 받아 오다가 Apple 서버 오류나 시간 초과가 나면 그대로 던져서 500으로 응답된다.
    public String fetchUserId(String identityToken) {
        Claims claims;
        try {
            // parseSignedClaims는 도장이 없는 쪽지를 받지 않는다.
            claims = parser.parseSignedClaims(identityToken).getPayload();
        } catch (JwtException | IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.SOCIAL_AUTH_FAILED);
        }

        // jjwt는 exp가 없으면 기간 검사를 건너뛴다. Apple 쪽지에는 항상 있으므로, 없으면 이상한 쪽지로 본다.
        String sub = claims.getSubject();
        if (claims.getExpiration() == null || sub == null || sub.isBlank()) {
            throw new BusinessException(ErrorCode.SOCIAL_AUTH_FAILED);
        }
        return sub;
    }

    // 교환권을 Apple refresh token으로 바꾼다. 교환권은 5분 안에 한 번만 쓸 수 있어서 로그인 때 바로 바꾼다.
    // expectedUserId: 로그인 쪽지에서 꺼낸 sub. 교환권 주인이 같은 사람인지 비교한다.
    //   다른 사람의 교환권이 섞여 오면 남의 열쇠를 민수 계정에 저장하게 되고,
    //   민수가 탈퇴할 때 민수가 아닌 다른 사람의 연결을 끊게 된다. 그래서 다르면 거절한다.
    // 교환권이 틀렸거나 만료됨(Apple이 4xx), 응답에 열쇠나 쪽지가 없음, 주인이 다름 → SOCIAL_AUTH_FAILED.
    // Apple 서버 오류나 시간 초과는 그대로 던져서 500으로 응답된다.
    public String exchangeCode(String authorizationCode, String expectedUserId) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", bundleId);
        form.add("client_secret", clientSecret.create());
        form.add("code", authorizationCode);
        form.add("grant_type", "authorization_code");

        AppleTokenResponse body = appleRestClient.post()
                .uri(TOKEN_PATH)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .onStatus(HttpStatusCode::is4xxClientError, (request, clientResponse) -> {
                    throw new BusinessException(ErrorCode.SOCIAL_AUTH_FAILED);
                })
                .body(AppleTokenResponse.class);

        if (body == null || body.refreshToken() == null || body.refreshToken().isBlank() || body.idToken() == null) {
            throw new BusinessException(ErrorCode.SOCIAL_AUTH_FAILED);
        }
        // 새 쪽지도 로그인 쪽지와 똑같이 도장·iss·aud·exp를 확인한 뒤 sub를 꺼낸다.
        if (!fetchUserId(body.idToken()).equals(expectedUserId)) {
            throw new BusinessException(ErrorCode.SOCIAL_AUTH_FAILED);
        }
        return body.refreshToken();
    }

    // Apple refresh token으로 "이 사용자가 우리 앱에 Apple 로그인을 허락함"을 취소한다.
    // Apple 문서: 토큰과 그에 연결된 사용자 허락을 무효로 만든다. 그래서 같은 사람의 다른 열쇠도 함께 못 쓰게 된다고 보고 쓴다.
    // 이미 무효인 열쇠를 보내도 Apple은 200으로 답한다. 실패(4xx, 5xx, 시간 초과)는 그대로 던진다.
    public void revoke(String refreshToken) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", bundleId);
        form.add("client_secret", clientSecret.create());
        form.add("token", refreshToken);
        form.add("token_type_hint", "refresh_token");

        appleRestClient.post()
                .uri(REVOKE_PATH)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .toBodilessEntity();
    }
}
