package com.sessafy.travelplanner.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    public static final String BEARER_AUTH = "bearerAuth";

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("travel-planner API")
                        .description("""
                                여행 계획 앱 서버 API 문서입니다.

                                - 성공 응답은 데이터를 그대로 돌려줍니다. 성공/실패는 HTTP 상태 코드로 판단합니다.
                                - 실패 응답은 항상 `{ "code": "...", "message": "..." }` 모양입니다. 화면 분기는 `code`로 합니다.
                                - 자물쇠 표시가 있는 API는 `Authorization: Bearer {accessToken}` 헤더가 필요합니다.
                                """)
                        .version("v0"))
                .components(new Components()
                        .addSecuritySchemes(BEARER_AUTH, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }
}
