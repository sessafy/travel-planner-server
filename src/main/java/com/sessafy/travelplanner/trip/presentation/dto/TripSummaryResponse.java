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

        @Schema(description = "멤버 수 (계획자 포함). 카드의 'n/4명'에서 n", example = "3")
        int memberCount,

        @Schema(description = "최대 인원 (계획자 포함)", example = "4")
        int maxMemberCount,

        @Schema(description = "일정에 들어간 장소 수 (모든 날 합계). 확정된 여행 카드의 '장소 n곳'", example = "7")
        int placeCount
) {
}
