package com.sessafy.travelplanner.auth.infrastructure.jwt;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

// application.yaml의 jwt.* 값.
// secret: 서명용 비밀 키(Base64, 32바이트 이상). 환경 변수 JWT_SECRET. 새어 나가면 누구나 출입증을 만들 수 있다.
// accessTokenTtl / refreshTokenTtl: 유효기간. 30분 / 30일.
@ConfigurationProperties("jwt")
public record JwtProperties(String secret, Duration accessTokenTtl, Duration refreshTokenTtl) {
}
