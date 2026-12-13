package com.sessafy.travelplanner.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

// Swagger 화면을 여는 아이디·비밀번호. 환경 변수 SWAGGER_USERNAME, SWAGGER_PASSWORD로만 받는다.
@ConfigurationProperties("swagger")
public record SwaggerProperties(String username, String password) {
}
