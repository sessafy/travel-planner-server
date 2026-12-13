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
                                여행 계획 앱 서버 API 문서입니다. **1차 출시 API 약속**입니다.
                                - 진짜로 동작하는 API: 인증(로그인, 회원가입, 토큰 재발급, 로그아웃), 약관 목록
                                - 나머지는 아직 가짜 값을 돌려줍니다. 그래도 자물쇠 표시가 있으면 지금부터 진짜 access token이 있어야 합니다.

                                ## 응답
                                - 성공 응답은 데이터를 그대로 돌려줍니다. 성공/실패는 HTTP 상태 코드로 판단합니다.
                                - 실패 응답은 항상 `{ "code": "...", "message": "..." }` 모양입니다. 화면 분기는 `code`로 합니다. `message`는 개발용이라 화면에 그대로 쓰지 않습니다.
                                - 목록은 배열을 그대로 돌려줍니다. 1차에는 페이지 나누기가 없습니다.

                                ## 인증
                                - 자물쇠 표시가 있는 API는 `Authorization: Bearer {accessToken}` 헤더가 필요합니다.
                                  - 헤더가 없거나 가짜이면 `401 INVALID_TOKEN` → 로그인 화면으로 보냅니다.
                                  - 만료됐으면 `401 TOKEN_EXPIRED` → `POST /auth/refresh`로 새 토큰을 받고 다시 보냅니다.
                                - 자물쇠가 없는 API는 로그인 없이 부를 수 있습니다. (로그인, 회원가입, 토큰 재발급, 약관 목록, 지역 목록, 초대 링크로 여행 미리보기)
                                - 확정된 여행은 잠깁니다. 후보 추가·수정·삭제, 반응, 일정 편집, 여행 수정은 `409 TRIP_CONFIRMED`를 돌려줍니다.
                                  앱은 확정 후 이 버튼들을 숨기지만, 화면을 연 사이에 계획자가 확정하면 숨기기 전 화면에서 요청이 올 수 있습니다.
                                  `409 TRIP_CONFIRMED`를 받으면 "여행이 확정됐어요" 같은 안내를 띄우고 화면을 새로 불러오면 됩니다.

                                ## 주소
                                - 여행에 속한 것은 여행 주소 아래에 둡니다. 예: `/trips/{tripId}/candidates/{candidateId}`
                                - 내 것은 `/me`로 부릅니다. 예: `/members/me`

                                ## ID
                                - 회원, 여행, 후보, 일정 항목 ID는 숫자입니다.
                                - 소셜 계정 번호(카카오 회원번호 등)는 내려주지 않습니다.
                                - 초대 코드는 숫자 ID와 별개인 문자열입니다. 초대 링크 안에 들어가며, 사용자에게 직접 보여 주지 않습니다.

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
