package com.sessafy.travelplanner.trip.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

// 지역은 바꿀 수 없다(팀 결정). 바꾸려면 여행을 새로 만든다.
public record TripUpdateRequest(
        @Schema(description = "[변경 가능] 여행 이름. 최대 15자. 비우거나 null이면 서버가 \"시도 시군구 N박 M일\"로 다시 만든다", example = "강릉 바다 여행", nullable = true)
        @Size(max = 15)
        String title,

        @Schema(description = "시작일", example = "2026-12-24")
        @NotNull
        LocalDate startDate,

        @Schema(description = "종료일. 최대 99박 100일. 기간을 줄이면 범위 밖 DAY의 일정은 지워진다", example = "2026-12-26")
        @NotNull
        LocalDate endDate
) {
}
