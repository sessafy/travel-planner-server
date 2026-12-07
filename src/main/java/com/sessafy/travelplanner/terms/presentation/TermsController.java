package com.sessafy.travelplanner.terms.presentation;

import com.sessafy.travelplanner.config.OpenApiConfig;
import com.sessafy.travelplanner.terms.domain.TermsType;
import com.sessafy.travelplanner.terms.presentation.dto.TermsAgreementRequest;
import com.sessafy.travelplanner.terms.presentation.dto.TermsResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

// 지금은 iOS와의 API 약속을 보여 주기 위한 가짜 응답이다. 실제 구현은 다음 단계에서 채운다.
@Tag(name = "약관", description = "약관 목록과 약관 동의")
@RestController
@RequestMapping("/terms")
public class TermsController {

    @Operation(
            summary = "약관 목록",
            description = "현재 버전의 약관 목록을 준다. 약관 동의 화면, 약관이 바뀌었을 때의 다시 동의 화면, 마이페이지 약관 보기에 쓴다.")
    @GetMapping
    public List<TermsResponse> getTerms() {
        return List.of(
                new TermsResponse(1L, TermsType.SERVICE, "서비스 이용약관", 1, true, "https://example.com/terms/service"),
                new TermsResponse(2L, TermsType.PRIVACY, "개인정보 수집·이용 동의", 1, true, "https://example.com/terms/privacy"),
                new TermsResponse(3L, TermsType.AGE_14, "만 14세 이상입니다", 1, true, null),
                new TermsResponse(4L, TermsType.MARKETING, "마케팅 정보 수신 동의", 1, false, "https://example.com/terms/marketing")
        );
    }

    @Operation(
            summary = "약관 다시 동의 (이미 가입한 회원)",
            description = """
                    약관이 바뀌어 이미 가입한 회원이 다시 동의할 때 쓴다.
                    로그인 응답의 termsAgreementRequired가 true이거나, 다른 API가 TERMS_NOT_AGREED를 돌려줬을 때 보낸다.
                    처음 가입할 때의 동의는 이 API가 아니라 POST /auth/signup으로 보낸다.
                    GET /terms로 받은 현재 약관 전체에 대한 동의 여부를 보낸다.
                    성공하면 다른 API를 쓸 수 있다. 마케팅 동의 여부도 이 값으로 저장된다.

                    실패 code
                    - 400 REQUIRED_TERMS_NOT_AGREED: 필수 약관 중 동의하지 않은 것이 있음
                    """)
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
    @PostMapping("/agreements")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void agree(@Valid @RequestBody TermsAgreementRequest request) {
    }
}
