package com.sessafy.travelplanner.terms.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record TermsAgreementRequest(
        @Schema(description = "GET /terms로 받은 모든 약관에 대한 동의 여부")
        @NotEmpty
        List<@Valid Agreement> agreements
) {

    public record Agreement(
            @Schema(description = "약관 ID", example = "1")
            @NotNull
            Long termsId,

            @Schema(description = "동의 여부", example = "true")
            boolean agreed
    ) {
    }
}
