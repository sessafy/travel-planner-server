package com.sessafy.travelplanner.auth.presentation;

import com.sessafy.travelplanner.auth.application.IssuedTokens;
import com.sessafy.travelplanner.auth.application.LoginResult;
import com.sessafy.travelplanner.auth.application.LoginService;
import com.sessafy.travelplanner.auth.application.RefreshTokenService;
import com.sessafy.travelplanner.auth.application.RotatedRefreshToken;
import com.sessafy.travelplanner.auth.application.SignupService;
import com.sessafy.travelplanner.auth.application.TermsConsent;
import com.sessafy.travelplanner.auth.infrastructure.jwt.JwtProvider;
import com.sessafy.travelplanner.auth.presentation.dto.LoginRequest;
import com.sessafy.travelplanner.auth.presentation.dto.LoginResponse;
import com.sessafy.travelplanner.auth.presentation.dto.LogoutRequest;
import com.sessafy.travelplanner.auth.presentation.dto.SignupRequest;
import com.sessafy.travelplanner.auth.presentation.dto.TokenRefreshRequest;
import com.sessafy.travelplanner.auth.presentation.dto.TokenResponse;
import com.sessafy.travelplanner.config.OpenApiConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

// 인증 API. 일은 서비스가 하고, 컨트롤러는 요청을 서비스 모양으로 바꾸고 결과를 응답 모양으로 바꾼다.
@Tag(name = "인증", description = "소셜 로그인, 회원가입, 토큰 재발급, 로그아웃")
@RestController
@RequestMapping("/auth")
public class AuthController {

    private final LoginService loginService;
    private final SignupService signupService;
    private final RefreshTokenService refreshTokenService;
    private final JwtProvider jwtProvider;

    public AuthController(LoginService loginService, SignupService signupService,
                          RefreshTokenService refreshTokenService, JwtProvider jwtProvider) {
        this.loginService = loginService;
        this.signupService = signupService;
        this.refreshTokenService = refreshTokenService;
        this.jwtProvider = jwtProvider;
    }

    @Operation(
            summary = "소셜 로그인",
            description = """
                    소셜 로그인 SDK가 준 토큰을 보내면, 서버가 소셜 서비스에 확인한다.
                    - 이미 가입한 회원: 우리 토큰을 준다 (signupRequired = false).
                      약관이 바뀌었으면 termsAgreementRequired가 true다 → 다시 동의 화면, POST /terms/agreements
                    - 처음 온 사람: **회원을 저장하지 않고** 가입용 임시 토큰을 준다 (signupRequired = true).
                      약관 동의 화면(1.6)을 보여 주고, 동의하면 POST /auth/signup을 보낸다.
                      약관에 동의하기 전에는 개인정보(소셜 계정 번호)를 저장하지 않기 위해서다.

                    실패 code
                    - 400 BAD_REQUEST: 필수 값 누락
                    - 400 INVALID_INPUT: Apple로 처음 왔는데 authorizationCode가 없음 → Apple 로그인이면 항상 함께 보낸다
                    - 401 SOCIAL_AUTH_FAILED: 소셜 토큰 확인 실패 (Apple은 authorizationCode가 틀렸거나 5분이 지난 경우도 포함 → 다시 로그인)
                    - 403 WITHDRAWN_MEMBER: 탈퇴한 지 30일이 안 된 소셜 계정 → 안내 팝업(1.3)을 보여 주고 로그인 화면에 머문다
                    """)
    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        LoginResult result = loginService.login(request.provider(), request.token(), request.authorizationCode());
        return new LoginResponse(result.signupRequired(), result.signupToken(), result.accessToken(),
                result.refreshToken(), result.termsAgreementRequired());
    }

    @Operation(
            summary = "회원가입 (약관 동의)",
            description = """
                    로그인 응답의 signupRequired가 true일 때, 약관 동의 화면(1.6)에서 '동의하고 시작하기'를 누르면 보낸다.
                    서버는 이때 회원과 약관 동의 기록을 함께 저장하고, 닉네임과 프로필 아이콘(단색 중 하나)을 자동으로 만든 뒤 우리 토큰을 준다.

                    실패 code
                    - 400 BAD_REQUEST: 필수 값 누락
                    - 400 REQUIRED_TERMS_NOT_AGREED: 필수 약관 중 동의하지 않은 것이 있음 (임시 토큰은 그대로라 체크 후 다시 보내면 된다)
                    - 400 INVALID_INPUT: 현재 약관 중 빠진 것이 있거나, 없는 약관 ID를 보냄 → GET /terms를 다시 불러 전체를 보낸다
                    - 401 INVALID_SIGNUP_TOKEN: 가입용 임시 토큰이 만료(10분)됐거나 가짜임 → 안내 후 로그인 화면으로 보낸다
                    - 409 ALREADY_SIGNED_UP: 이미 가입이 끝난 소셜 계정 (가입 버튼을 두 번 누른 경우 등) → 다시 로그인하면 된다
                    """)
    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public TokenResponse signup(@Valid @RequestBody SignupRequest request) {
        List<TermsConsent> consents = request.agreements().stream()
                .map(agreement -> new TermsConsent(agreement.termsId(), agreement.agreed()))
                .toList();
        IssuedTokens tokens = signupService.signup(request.signupToken(), consents);
        return new TokenResponse(tokens.accessToken(), tokens.refreshToken());
    }

    @Operation(
            summary = "토큰 재발급",
            description = """
                    access token이 만료되어 TOKEN_EXPIRED를 받으면, refresh token으로 새 토큰을 받는다.
                    받은 뒤에는 실패했던 요청을 새 access token으로 다시 보낸다.
                    refresh token도 새로 바뀐다. 옛 refresh token은 바로 못 쓰게 되므로 받은 값으로 바꿔 저장한다.
                    **재발급 요청은 한 번에 하나만 보낸다.** 여러 요청이 동시에 TOKEN_EXPIRED를 받아도 재발급은 한 번만 하고,
                    나머지는 그 결과를 기다렸다가 새 access token으로 다시 보낸다. 같은 refresh token으로 두 번 보내면 하나는 INVALID_TOKEN이다.

                    실패 code
                    - 401 INVALID_TOKEN: refresh token이 가짜이거나 만료됨 → 로그인 화면으로 보낸다
                    """)
    @PostMapping("/refresh")
    public TokenResponse refresh(@Valid @RequestBody TokenRefreshRequest request) {
        RotatedRefreshToken rotated = refreshTokenService.rotate(request.refreshToken());
        return new TokenResponse(jwtProvider.createAccessToken(rotated.memberId()), rotated.refreshToken());
    }

    @Operation(
            summary = "로그아웃",
            description = "이 기기의 refresh token을 무효로 만든다. 이미 무효인 토큰이어도 성공(204)이다. 성공하면 앱은 저장된 토큰을 지운다.")
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody LogoutRequest request) {
        refreshTokenService.revoke(request.refreshToken());
    }
}
