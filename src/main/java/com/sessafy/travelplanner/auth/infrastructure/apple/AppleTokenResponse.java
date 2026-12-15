package com.sessafy.travelplanner.auth.infrastructure.apple;

import com.fasterxml.jackson.annotation.JsonProperty;

// Apple POST /auth/token 응답 중 우리가 쓰는 것.
// 예: { "access_token": "...", "token_type": "Bearer", "expires_in": 3600, "refresh_token": "r9z...", "id_token": "eyJ..." }
// refresh_token: 탈퇴 때 연결 끊기(/auth/revoke)에 쓰는 열쇠. 오래 쓴다.
// id_token:      교환권 주인의 쪽지. 로그인 쪽지와 같은 사람인지 비교하는 데 쓴다.
record AppleTokenResponse(
        @JsonProperty("refresh_token") String refreshToken,
        @JsonProperty("id_token") String idToken
) {

    // 열쇠가 로그에 찍히지 않게 기본 toString을 바꾼다.
    @Override
    public String toString() {
        return "AppleTokenResponse[비밀 값이라 생략]";
    }
}
