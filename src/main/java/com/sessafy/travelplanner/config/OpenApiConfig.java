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
                                여행 계획 앱 서버 API 문서입니다. 지금은 **1차 출시 API 약속**이고, 응답은 가짜 값입니다.

                                ## 응답
                                - 성공 응답은 데이터를 그대로 돌려줍니다. 성공/실패는 HTTP 상태 코드로 판단합니다.
                                - 실패 응답은 항상 `{ "code": "...", "message": "..." }` 모양입니다. 화면 분기는 `code`로 합니다. `message`는 개발용이라 화면에 그대로 쓰지 않습니다.
                                - 목록은 배열을 그대로 돌려줍니다. 1차에는 페이지 나누기가 없습니다.

                                ## 인증
                                - 자물쇠 표시가 있는 API는 `Authorization: Bearer {accessToken}` 헤더가 필요합니다.
                                - 자물쇠가 없는 API는 로그인 없이 부를 수 있습니다. (로그인, 약관 목록, 지역 목록, 초대 코드로 여행 미리보기)

                                ## 주소
                                - 여행에 속한 것은 여행 주소 아래에 둡니다. 예: `/trips/{tripId}/candidates/{candidateId}`
                                - 내 것은 `/me`로 부릅니다. 예: `/members/me`

                                ## ID
                                - 회원, 여행, 후보, 일정 항목 ID는 숫자입니다.
                                - 소셜 계정 번호(카카오 회원번호 등)는 내려주지 않습니다.
                                - 초대 코드는 숫자 ID와 별개인 문자열입니다.

                                ## 날짜와 시각
                                - 날짜는 `2026-12-22` 모양입니다. (ISO 8601)
                                - 시각은 `2026-12-22T14:30:00+09:00` 모양입니다. 서버는 한국 시간으로 판단합니다. (예: "오늘 이전 날짜 불가")

                                ## 바뀔 수 있는 API
                                설명 맨 앞에 **[변경 가능]** 이 붙은 API는 기획 답변을 기다리는 중이라 모양이 바뀔 수 있습니다.
                                """)
                        .version("v1-draft"))
                .components(new Components()
                        .addSecuritySchemes(BEARER_AUTH, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }
}
