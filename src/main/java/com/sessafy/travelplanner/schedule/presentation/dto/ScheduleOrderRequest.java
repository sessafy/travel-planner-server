package com.sessafy.travelplanner.schedule.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

// 드래그가 끝나면 그날의 새 순서를 통째로 보낸다. 한 칸씩 옮긴 기록을 보내는 것보다 단순하고, 중간에 하나가 실패해도 순서가 꼬이지 않는다.
public record ScheduleOrderRequest(
        @Schema(description = "그날 일정 항목 ID 전체를 새 순서대로", example = "[21, 23, 22]")
        @NotEmpty
        List<@NotNull Long> scheduleItemIds
) {
}
