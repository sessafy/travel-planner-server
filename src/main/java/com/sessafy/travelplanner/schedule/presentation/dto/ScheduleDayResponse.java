package com.sessafy.travelplanner.schedule.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

// 일정 탭(05)의 하루치. 화면의 1, 2, 3 번호는 items 순서다.
public record ScheduleDayResponse(
        @Schema(description = "DAY 번호. 1부터 시작", example = "1")
        int day,

        @Schema(description = "그날 날짜. '첫째 날 12.27' 탭에 쓴다", example = "2026-12-27")
        LocalDate date,

        @Schema(description = "그날 일정. 방문 순서대로. 비어 있으면 빈 배열")
        List<ScheduleItemResponse> items
) {
}
