package com.sessafy.travelplanner.schedule.application;

import java.time.LocalDate;
import java.util.List;

// 일정 탭(05)에 필요한 값. DAY 1부터 마지막 날까지 빈 날도 들어 있다.
public record ScheduleView(List<Day> days) {

    public record Day(int day, LocalDate date, List<Item> items) {
    }

    public record Item(Long scheduleItemId, Long candidateId, String name, String address) {
    }
}
