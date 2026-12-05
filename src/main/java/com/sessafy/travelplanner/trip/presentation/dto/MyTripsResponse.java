package com.sessafy.travelplanner.trip.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

// 홈 화면(1.5)이 "내가 만든 여행 / 참여한 여행"으로 나뉘어 있어서 둘로 나눠서 준다.
public record MyTripsResponse(
        @Schema(description = "내가 만든 여행. 최근에 만든 순서")
        List<TripSummaryResponse> created,

        @Schema(description = "동행자로 참여한 여행. 최근에 참여한 순서")
        List<TripSummaryResponse> joined
) {
}
