package com.sessafy.travelplanner.auth.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record LoginResponse(
        @Schema(description = "모든 API 요청에 붙이는 토큰. 짧게 만료된다", example = "access-token")
        String accessToken,

        @Schema(description = "access token이 만료됐을 때 새 토큰을 받는 데 쓴다. 기기에 안전하게 보관한다(Keychain)", example = "refresh-token")
        String refreshToken,

        @Schema(description = "true면 약관 동의 화면을 보여 줘야 한다. 처음 가입했거나, 약관이 바뀌어 다시 동의가 필요할 때 true다. 동의하기 전에는 다른 API가 TERMS_NOT_AGREED로 막힌다(탈퇴는 가능)", example = "true")
        boolean termsAgreementRequired
) {
}
