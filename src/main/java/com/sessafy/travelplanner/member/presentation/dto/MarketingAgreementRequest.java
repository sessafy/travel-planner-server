package com.sessafy.travelplanner.member.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record MarketingAgreementRequest(
        @Schema(description = "마케팅 정보 수신 동의 여부", example = "true")
        @NotNull
        Boolean agreed
) {
}
