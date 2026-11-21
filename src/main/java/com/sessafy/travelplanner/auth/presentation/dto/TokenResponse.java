package com.sessafy.travelplanner.auth.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record TokenResponse(
        @Schema(description = "새 access token", example = "new-access-token")
        String accessToken,

        @Schema(description = "새 refresh token. 기기에 저장된 refresh token을 항상 이 값으로 바꿔 저장한다", example = "new-refresh-token")
        String refreshToken
) {
}
