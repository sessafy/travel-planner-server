package com.sessafy.travelplanner.auth.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record TokenRefreshRequest(
        @Schema(description = "로그인 때 받은 refresh token", example = "refresh-token")
        @NotBlank
        String refreshToken
) {
}
