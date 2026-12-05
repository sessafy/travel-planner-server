package com.sessafy.travelplanner.auth.presentation;

import com.sessafy.travelplanner.auth.presentation.dto.LoginRequest;
import com.sessafy.travelplanner.auth.presentation.dto.LoginResponse;
import com.sessafy.travelplanner.auth.presentation.dto.LogoutRequest;
import com.sessafy.travelplanner.auth.presentation.dto.TokenRefreshRequest;
import com.sessafy.travelplanner.auth.presentation.dto.TokenResponse;
import com.sessafy.travelplanner.config.OpenApiConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

// 지금은 iOS와의 API 약속을 보여 주기 위한 가짜 응답이다. 실제 로그인 구현은 다음 단계에서 채운다.
@Tag(name = "인증", description = "소셜 로그인, 토큰 재발급, 로그아웃")
@RestController
@RequestMapping("/auth")
public class AuthController {

    @Operation(
            summary = "소셜 로그인",
            description = """
                    소셜 로그인 SDK가 준 토큰을 보내면, 서버가 소셜 서비스에 확인한 뒤 우리 토큰을 발급한다.
                    처음 로그인한 사람은 이때 회원이 만들어지고, 닉네임과 프로필 색은 서버가 자동으로 만든다.

                    실패 code
                    - 400 BAD_REQUEST: 필수 값 누락
                    - 401 SOCIAL_AUTH_FAILED: 소셜 토큰 확인 실패
                    - 403 WITHDRAWN_MEMBER: 탈퇴한 지 30일이 안 된 소셜 계정 → 안내 문구를 보여 주고 로그인 화면에 머문다
                    """)
    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return new LoginResponse("fake-access-token", "fake-refresh-token", true);
    }

    @Operation(
            summary = "토큰 재발급",
            description = """
                    access token이 만료되어 TOKEN_EXPIRED를 받으면, refresh token으로 새 토큰을 받는다.
                    받은 뒤에는 실패했던 요청을 새 access token으로 다시 보낸다.

                    실패 code
                    - 401 INVALID_TOKEN: refresh token이 가짜이거나 만료됨 → 로그인 화면으로 보낸다
                    """)
    @PostMapping("/refresh")
    public TokenResponse refresh(@Valid @RequestBody TokenRefreshRequest request) {
        return new TokenResponse("fake-new-access-token", "fake-new-refresh-token");
    }

    @Operation(
            summary = "로그아웃",
            description = "이 기기의 refresh token을 무효로 만든다. 성공하면 앱은 저장된 토큰을 지운다.")
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody LogoutRequest request) {
    }
}
