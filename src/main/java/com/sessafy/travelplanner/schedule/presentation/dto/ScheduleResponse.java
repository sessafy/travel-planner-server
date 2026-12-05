package com.sessafy.travelplanner.schedule.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record ScheduleResponse(
        @Schema(description = "DAY 1부터 마지막 날까지 하루도 빠짐없이. 일정이 없는 날도 들어 있다")
        List<ScheduleDayResponse> days
) {
}
