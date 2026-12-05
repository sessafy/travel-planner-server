package com.sessafy.travelplanner.trip.presentation.dto;

import com.sessafy.travelplanner.region.presentation.dto.RegionResponse;
import com.sessafy.travelplanner.trip.domain.TripStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

// 홈 목록(1.5)의 여행 카드 한 장
public record TripSummaryResponse(
        @Schema(description = "여행 ID", example = "3")
        Long tripId,

        @Schema(description = "여행 이름", example = "강릉 바다 여행")
        String title,

        @Schema(description = "지역")
        RegionResponse region,

        @Schema(description = "시작일", example = "2026-12-24")
        LocalDate startDate,

        @Schema(description = "종료일", example = "2026-12-25")
        LocalDate endDate,

        @Schema(description = "COLLECTING: 의견 받는 중, CONFIRMED: 확정", example = "COLLECTING")
        TripStatus status,

        @Schema(description = "멤버 수 (계획자 포함)", example = "3")
        int memberCount,

        @Schema(description = "모든 후보에 반응을 끝낸 멤버 수. 카드의 'n/m 응답'에서 n", example = "1")
        int respondedMemberCount
) {
}
