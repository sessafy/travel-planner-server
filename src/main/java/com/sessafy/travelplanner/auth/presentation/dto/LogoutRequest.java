package com.sessafy.travelplanner.auth.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record LogoutRequest(
        @Schema(description = "이 기기에서 쓰던 refresh token. 서버가 이 토큰을 무효로 만든다", example = "refresh-token")
        @NotBlank
        String refreshToken
) {
}
