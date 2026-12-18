package com.sessafy.travelplanner.trip.application;

import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.common.exception.ErrorCode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

// 여행 기간 규칙(정책): 시작일은 오늘(한국 시간) 이후, 종료일 ≥ 시작일, 최대 98박 99일.
// 하나라도 어기면 400 INVALID_TRIP_PERIOD.
public record TripPeriod(LocalDate startDate, LocalDate endDate) {

    static final int MAX_DAYS = 99;

    public static TripPeriod validate(LocalDate startDate, LocalDate endDate, LocalDate today) {
        if (startDate.isBefore(today) || endDate.isBefore(startDate)) {
            throw new BusinessException(ErrorCode.INVALID_TRIP_PERIOD);
        }
        TripPeriod period = new TripPeriod(startDate, endDate);
        if (period.days() > MAX_DAYS) {
            throw new BusinessException(ErrorCode.INVALID_TRIP_PERIOD);
        }
        return period;
    }

    // 12/27 ~ 12/29 → 3일
    public long days() {
        return ChronoUnit.DAYS.between(startDate, endDate) + 1;
    }

    // 이름을 비우면 서버가 만든다: "시도 시군구 N박 M일" (예: 강원 강릉 2박 3일). 당일이면 "0박 1일".
    // 지역 161개와 최대 99일로 계산하면 가장 긴 이름도 15자다(RegionDataTest가 확인).
    public String autoTitle(String regionFullName) {
        return regionFullName + " " + (days() - 1) + "박 " + days() + "일";
    }
}
