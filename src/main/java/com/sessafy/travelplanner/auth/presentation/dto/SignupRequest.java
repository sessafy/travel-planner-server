package com.sessafy.travelplanner.auth.presentation.dto;

import com.sessafy.travelplanner.terms.presentation.dto.TermsAgreementRequest.Agreement;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

// 처음 온 사람이 약관 동의 화면(1.6)에서 '동의하고 시작하기'를 누를 때 보낸다.
public record SignupRequest(
        @Schema(description = "로그인 응답으로 받은 가입용 임시 토큰", example = "signup-token")
        @NotBlank
        String signupToken,

        @Schema(description = "GET /terms로 받은 모든 약관에 대한 동의 여부. 모양은 POST /terms/agreements와 같다")
        @NotEmpty
        List<@Valid Agreement> agreements
) {
}
