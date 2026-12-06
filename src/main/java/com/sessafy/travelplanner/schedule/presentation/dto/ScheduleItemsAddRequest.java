package com.sessafy.travelplanner.schedule.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

// 일정에 장소 추가(5.1)는 여러 후보를 골라 한 번에 넣는다.
public record ScheduleItemsAddRequest(
        @Schema(description = "넣을 후보 ID. 보낸 순서대로 그날 일정 맨 뒤에 붙는다", example = "[11, 13]")
        @NotEmpty
        List<@NotNull Long> candidateIds
) {
}
