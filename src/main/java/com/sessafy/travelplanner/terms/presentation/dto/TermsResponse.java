package com.sessafy.travelplanner.terms.presentation.dto;

import com.sessafy.travelplanner.terms.domain.TermsType;
import io.swagger.v3.oas.annotations.media.Schema;

public record TermsResponse(
        @Schema(description = "약관 ID. 동의를 보낼 때 이 값을 쓴다", example = "1")
        Long termsId,

        @Schema(description = "약관 종류", example = "SERVICE")
        TermsType type,

        @Schema(description = "화면에 보여 줄 약관 이름", example = "서비스 이용약관")
        String title,

        @Schema(description = "약관 버전. 약관이 바뀌면 올라간다", example = "1")
        int version,

        @Schema(description = "필수 약관이면 true. 필수 약관에 모두 동의해야 다음으로 간다. 1차에는 3개 모두 필수다(마케팅 수신 동의는 2차에 정함)", example = "true")
        boolean required,

        @Schema(description = "약관 내용 페이지 주소. 볼 내용이 없는 항목(만 14세 이상 확인)은 null이고, 이때는 [보기] 버튼을 숨긴다", example = "https://example.com/terms/service", nullable = true)
        String contentUrl
) {
}
