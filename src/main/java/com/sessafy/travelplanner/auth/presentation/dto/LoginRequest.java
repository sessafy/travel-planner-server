package com.sessafy.travelplanner.auth.presentation.dto;

import com.sessafy.travelplanner.member.domain.SocialProvider;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record LoginRequest(
        @Schema(description = "소셜 로그인 종류", example = "KAKAO")
        @NotNull
        SocialProvider provider,

        @Schema(description = "소셜 로그인 SDK가 앱에 준 토큰. 카카오·네이버는 access token, Apple은 identity token", example = "social-token")
        @NotBlank
        String token,

        @Schema(description = "Apple 로그인일 때만 보낸다. 회원 탈퇴 때 Apple 연결 해제에 필요하다. 처음 온 사람이면 서버가 가입이 끝날 때까지 임시로 들고 있으므로 가입 요청에 다시 보내지 않는다. 카카오·네이버는 null", example = "apple-authorization-code", nullable = true)
        String authorizationCode
) {
}
