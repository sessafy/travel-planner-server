package com.sessafy.travelplanner.member.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;

// 탈퇴하면 서버가 소셜 서비스와의 연결을 끊는다(정책: 모든 플랫폼 연결 끊기).
// 카카오는 서버 키로, Apple은 로그인 때 받은 값으로 끊을 수 있지만, 네이버는 사용자의 네이버 토큰이 필요하다.
public record WithdrawalRequest(
        @Schema(description = "[변경 가능] 네이버로 가입한 회원만 보낸다. 네이버 로그인 SDK가 가진 현재 access token. 카카오·Apple은 null. "
                + "네이버 회원이 안 보내도 탈퇴는 되지만, 네이버 연결은 끊기지 않고 남는다", example = "naver-access-token", nullable = true)
        String naverAccessToken
) {
}
