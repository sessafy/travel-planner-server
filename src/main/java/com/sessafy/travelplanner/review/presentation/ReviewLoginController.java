package com.sessafy.travelplanner.review.presentation;

import com.sessafy.travelplanner.auth.application.IssuedTokens;
import com.sessafy.travelplanner.auth.presentation.dto.LoginResponse;
import com.sessafy.travelplanner.review.application.ReviewLoginService;
import com.sessafy.travelplanner.review.presentation.dto.ReviewLoginRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "인증")
@RestController
public class ReviewLoginController {

    private final ReviewLoginService reviewLoginService;

    public ReviewLoginController(ReviewLoginService reviewLoginService) {
        this.reviewLoginService = reviewLoginService;
    }

    @Operation(
            summary = "심사용 로그인",
            description = """
                    App Store 심사자만 쓴다. GET /app/config의 reviewLoginEnabled가 true일 때만 버튼을 보여 준다.
                    응답은 소셜 로그인과 같은 모양이다. signupRequired와 termsAgreementRequired는 항상 false라 바로 홈으로 간다.
                    예시 여행이 하나 들어 있다. 심사자가 탈퇴한 뒤 다시 로그인하면 새 계정으로 들어온다.

                    실패 code
                    - 400 BAD_REQUEST: 필수 값 누락
                    - 401 REVIEW_LOGIN_FAILED: 아이디나 비밀번호가 틀렸거나, 심사 기간이 아님
                    """)
    @PostMapping("/auth/review-login")
    public LoginResponse login(@Valid @RequestBody ReviewLoginRequest request) {
        IssuedTokens tokens = reviewLoginService.login(request.loginId(), request.password());
        return new LoginResponse(false, null, tokens.accessToken(), tokens.refreshToken(), false);
    }
}
