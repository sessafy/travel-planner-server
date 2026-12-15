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

        @Schema(description = "Apple 로그인이면 항상 보낸다(Apple SDK가 로그인할 때마다 새로 준다). 5분 안에 한 번만 쓸 수 있으니 받은 즉시 보낸다. 처음 온 사람이면 서버가 이 값으로 Apple에서 열쇠를 받아 두고(회원 탈퇴 때 Apple 연결 해제에 필요), 가입 요청에는 다시 보내지 않는다. 이미 가입한 회원이면 서버가 쓰지 않는다. 처음 온 Apple 사용자인데 없으면 400 INVALID_INPUT. 카카오·네이버는 null", example = "apple-authorization-code", nullable = true)
        String authorizationCode
) {
}
