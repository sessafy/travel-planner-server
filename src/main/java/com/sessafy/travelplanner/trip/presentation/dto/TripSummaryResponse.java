package com.sessafy.travelplanner.trip.presentation.dto;

import com.sessafy.travelplanner.region.presentation.dto.RegionResponse;
import com.sessafy.travelplanner.trip.domain.TripStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

// 홈(02)의 여행 카드 한 장
public record TripSummaryResponse(
        @Schema(description = "여행 ID", example = "3")
        Long tripId,

        @Schema(description = "여행 이름", example = "강릉 바다 보러 가자")
        String title,

        @Schema(description = "지역")
        RegionResponse region,

        @Schema(description = "시작일", example = "2026-12-27")
        LocalDate startDate,

        @Schema(description = "종료일", example = "2026-12-29")
        LocalDate endDate,

        @Schema(description = "COLLECTING: 의견 받는 중, CONFIRMED: 확정", example = "COLLECTING")
        TripStatus status,

        @Schema(description = "끝난 여행이면 true (종료일이 오늘보다 앞, 한국 시간). true면 status와 상관없이 '끝남' 배지를 보여 준다. 목록 정렬과 같은 기준이다", example = "false")
        boolean ended
) {
}
