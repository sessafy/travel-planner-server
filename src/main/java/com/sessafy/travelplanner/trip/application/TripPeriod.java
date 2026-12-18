package com.sessafy.travelplanner.trip.application;

import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.common.exception.ErrorCode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

// 여행 기간 규칙(정책): 시작일은 오늘(한국 시간) 이후, 종료일 ≥ 시작일, 최대 98박 99일.
// 수정할 때 시작일을 그대로 두면 "오늘 이후"만 검사하지 않는다(validateChange).
// 하나라도 어기면 400 INVALID_TRIP_PERIOD.
public record TripPeriod(LocalDate startDate, LocalDate endDate) {

    static final int MAX_DAYS = 99;

    public static TripPeriod validate(LocalDate startDate, LocalDate endDate, LocalDate today) {
        if (startDate.isBefore(today)) {
            throw new BusinessException(ErrorCode.INVALID_TRIP_PERIOD);
        }
        return validateRange(startDate, endDate);
    }

    // 수정할 때: 시작일을 그대로 두면 "오늘 이후" 검사를 건너뛴다(팀 결정 2026-12-18).
    // 이미 출발한 여행(시작일 = 어제)도 이름이나 종료일은 고칠 수 있어야 하기 때문이다.
    // 시작일을 새로 고르면 만들 때와 같이 오늘 이후여야 한다.
    public static TripPeriod validateChange(LocalDate startDate, LocalDate endDate, LocalDate today,
                                            LocalDate currentStartDate) {
        if (startDate.equals(currentStartDate)) {
            return validateRange(startDate, endDate);
        }
        return validate(startDate, endDate, today);
    }

    private static TripPeriod validateRange(LocalDate startDate, LocalDate endDate) {
        if (endDate.isBefore(startDate)) {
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
