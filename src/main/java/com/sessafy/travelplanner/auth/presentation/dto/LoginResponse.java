package com.sessafy.travelplanner.auth.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;

// 로그인 결과는 두 가지다.
// - 이미 가입한 회원: signupRequired = false, 우리 토큰을 준다.
// - 처음 온 사람: signupRequired = true, 회원을 저장하지 않고 가입용 임시 토큰(signupToken)만 준다.
//   약관에 동의하기 전에는 개인정보(소셜 계정 번호)를 DB에 저장하지 않기 위해서다.
public record LoginResponse(
        @Schema(description = "true면 처음 온 사람이다. 약관 동의 화면을 보여 주고, 동의하면 POST /auth/signup에 signupToken을 보낸다", example = "false")
        boolean signupRequired,

        @Schema(description = "가입용 임시 토큰. signupRequired가 true일 때만 있다. 10분 뒤 만료된다. 가입이 끝나면 버린다", example = "signup-token", nullable = true)
        String signupToken,

        @Schema(description = "모든 API 요청에 붙이는 토큰. 짧게 만료된다. signupRequired가 true면 null", example = "access-token", nullable = true)
        String accessToken,

        @Schema(description = "access token이 만료됐을 때 새 토큰을 받는 데 쓴다. 기기에 안전하게 보관한다(Keychain). signupRequired가 true면 null", example = "refresh-token", nullable = true)
        String refreshToken,

        @Schema(description = "이미 가입한 회원인데 약관이 바뀌어 다시 동의가 필요하면 true다. true면 다시 동의 화면을 보여 주고 POST /terms/agreements를 보낸다. 동의하기 전에는 다른 API가 TERMS_NOT_AGREED로 막힌다(탈퇴는 가능). signupRequired가 true면 항상 false", example = "false")
        boolean termsAgreementRequired
) {
}
