package com.sessafy.travelplanner.trip.application;

import com.sessafy.travelplanner.trip.domain.TripRole;
import com.sessafy.travelplanner.trip.domain.TripStatus;
import java.time.LocalDate;
import java.util.List;

// 여행 상세 화면에 필요한 값. 거래(트랜잭션) 밖에서도 쓸 수 있게 엔티티가 아니라 값만 담는다.
public record TripDetail(
        Long tripId,
        String title,
        String regionCode,
        String regionName,
        String regionFullName,
        LocalDate startDate,
        LocalDate endDate,
        TripStatus status,
        TripRole myRole,
        String inviteCode,
        int maxMemberCount,
        List<TripMemberInfo> members
) {
}
