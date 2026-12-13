package com.sessafy.travelplanner.auth.infrastructure.jwt;

import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.common.exception.ErrorCode;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

// access token(출입증)을 만들고 확인한다. 확인할 때 DB는 보지 않고 서명과 유효기간만 본다.
// 내용 예: { "sub": "7", "iat": 발급 시각, "exp": 발급 + 30분 }
@Component
@EnableConfigurationProperties(JwtProperties.class)
public class JwtProvider {

    private final SecretKey key;
    private final Duration accessTokenTtl;
    private final Clock clock;
    private final JwtParser parser;

    public JwtProvider(JwtProperties properties, Clock clock) {
        // HS256 서명 키. 32바이트보다 짧으면 Keys.hmacShaKeyFor가 서버 시작을 막는다.
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(properties.secret()));
        this.accessTokenTtl = properties.accessTokenTtl();
        this.clock = clock;
        // 유효기간 판단에도 주입받은 시계를 쓴다. 그래야 테스트에서 "31분 뒤"를 만들 수 있다.
        this.parser = Jwts.parser()
                .verifyWith(key)
                .clock(() -> Date.from(clock.instant()))
                .build();
    }

    public String createAccessToken(Long memberId) {
        Instant now = clock.instant();
        return Jwts.builder()
                .subject(String.valueOf(memberId))
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(accessTokenTtl)))
                .signWith(key)
                .compact();
    }

    // 출입증이 진짜이고 아직 유효하면 회원 번호를 돌려준다.
    // 기간이 지났으면 TOKEN_EXPIRED(앱이 refresh token으로 새로 받는다),
    // 서명이 안 맞거나 모양이 이상하면 INVALID_TOKEN.
    public Long parseMemberId(String accessToken) {
        try {
            Claims claims = parser.parseSignedClaims(accessToken).getPayload();
            return Long.valueOf(claims.getSubject());
        } catch (ExpiredJwtException e) {
            throw new BusinessException(ErrorCode.TOKEN_EXPIRED);
        } catch (JwtException | IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.INVALID_TOKEN);
        }
    }
}
