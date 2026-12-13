package com.sessafy.travelplanner.auth.infrastructure.kakao;

import com.fasterxml.jackson.annotation.JsonProperty;

// 카카오 "토큰 정보 보기" 응답. 예: { "id": 4012345678, "app_id": 12345, "expires_in": 7199 }
// 회원번호와 앱 ID만 온다. 이름, 이메일 같은 개인정보는 오지 않는다.
record KakaoTokenInfoResponse(
        Long id,
        @JsonProperty("app_id") Long appId
) {
}
