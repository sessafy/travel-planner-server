package com.sessafy.travelplanner.terms.presentation.dto;

import com.sessafy.travelplanner.terms.domain.TermsType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

public record TermsResponse(
        @Schema(description = "약관 ID. 동의를 보낼 때 이 값을 쓴다", example = "1")
        Long termsId,

        @Schema(description = "약관 종류", example = "SERVICE")
        TermsType type,

        @Schema(description = "화면에 보여 줄 약관 이름", example = "서비스 이용약관")
        String title,

        @Schema(description = "약관 버전. 약관이 바뀌면 올라간다", example = "1")
        int version,

        @Schema(description = "이 버전이 적용되는 날. 약관 화면에 '시행일'로 보여 준다", example = "2026-12-22")
        LocalDate effectiveDate,

        @Schema(description = "필수 약관이면 true. 필수 약관에 모두 동의해야 다음으로 간다", example = "true")
        boolean required,

        @Schema(description = "약관 내용 페이지 주소", example = "https://example.com/terms/service")
        String contentUrl
) {
}
