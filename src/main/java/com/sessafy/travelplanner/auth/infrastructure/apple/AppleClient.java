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
import org.springframework.stereotype.Component;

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
@Component
public class AppleClient {

    static final String ISSUER = "https://appleid.apple.com";

    private final JwtParser parser;

    public AppleClient(AppleKeyStore keyStore, AppleProperties properties, Clock clock) {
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
}
