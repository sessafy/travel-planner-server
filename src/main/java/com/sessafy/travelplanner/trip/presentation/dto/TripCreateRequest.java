package com.sessafy.travelplanner.trip.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record TripCreateRequest(
        @Schema(description = "[변경 가능] 여행 이름. 최대 15자. 비우거나 null이면 서버가 \"시도 시군구 N박 M일\"로 만든다 (예: 강원 강릉 2박 3일). 변경 가능한 부분: 99박 100일 여행은 자동 이름이 16자가 될 수 있어 기획에 질문 중", example = "강릉 바다 여행", nullable = true)
        @Size(max = 15)
        String title,

        @Schema(description = "GET /regions로 받은 지역 코드", example = "51150")
        @NotBlank
        String regionCode,

        @Schema(description = "시작일. 오늘(한국 시간) 이후여야 한다", example = "2026-12-24")
        @NotNull
        LocalDate startDate,

        @Schema(description = "종료일. 시작일과 같거나 뒤여야 하고, 여행은 최대 99박 100일이다", example = "2026-12-25")
        @NotNull
        LocalDate endDate
) {
}
