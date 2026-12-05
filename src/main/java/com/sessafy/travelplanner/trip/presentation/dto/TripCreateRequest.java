package com.sessafy.travelplanner.trip.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record TripCreateRequest(
        @Schema(description = "[변경 가능] 여행 이름. 최대 12자. 비우거나 null이면 서버가 '지역 + 기간'으로 만든다 (예: 강릉 1박 2일)", example = "강릉 바다 여행", nullable = true)
        @Size(max = 12)
        String title,

        @Schema(description = "GET /regions로 받은 지역 코드", example = "51150")
        @NotBlank
        String regionCode,

        @Schema(description = "시작일. 오늘(한국 시간) 이후여야 한다", example = "2026-12-24")
        @NotNull
        LocalDate startDate,

        @Schema(description = "종료일. 시작일과 같거나 뒤여야 하고, 여행은 최대 14일이다", example = "2026-12-25")
        @NotNull
        LocalDate endDate
) {
}
