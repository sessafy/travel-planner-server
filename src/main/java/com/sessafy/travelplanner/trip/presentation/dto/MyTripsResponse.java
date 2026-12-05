package com.sessafy.travelplanner.trip.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

// 홈 화면(02)이 "계획 중인 여행 / 확정된 여행"으로 나뉘어 있어서 둘로 나눠서 준다.
// 내가 만든 여행과 참여한 여행이 섞여 있다.
// 순서는 서버가 정해서 준다. 앱은 받은 순서대로 보여 주면 된다. (기준이 바뀌어도 서버만 고친다)
// 순서: 끝나지 않은 여행을 출발일이 빠른 순서로 먼저, 끝난 여행(종료일이 오늘보다 앞, 한국 시간)을 맨 뒤에 출발일이 빠른 순서로.
public record MyTripsResponse(
        @Schema(description = "계획 중인 여행 (status = COLLECTING). 끝나지 않은 여행이 출발일 빠른 순으로 먼저, 끝난 여행이 맨 뒤")
        List<TripSummaryResponse> planning,

        @Schema(description = "확정된 여행 (status = CONFIRMED). 끝나지 않은 여행이 출발일 빠른 순으로 먼저, 끝난 여행이 맨 뒤")
        List<TripSummaryResponse> confirmed
) {
}
