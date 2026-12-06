package com.sessafy.travelplanner.schedule.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;

// 일정 한 칸. 같은 후보가 다른 DAY에 또 들어갈 수 있어서 후보 ID와 별개인 일정 항목 ID를 가진다.
public record ScheduleItemResponse(
        @Schema(description = "일정 항목 ID. 빼기, 순서 바꾸기에 쓴다", example = "21")
        Long scheduleItemId,

        @Schema(description = "어떤 후보인지", example = "11")
        Long candidateId,

        @Schema(description = "장소명", example = "안목해변 카페거리")
        String name,

        @Schema(description = "주소. 없으면 null", example = "강원 강릉시 창해로", nullable = true)
        String address
) {
}
