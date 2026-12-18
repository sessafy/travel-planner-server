package com.sessafy.travelplanner.trip.application;

import com.sessafy.travelplanner.trip.domain.TripStatus;
import java.time.LocalDate;

// 홈 여행 카드 한 장에 필요한 값
public record TripSummary(
        Long tripId,
        String title,
        String regionCode,
        String regionName,
        String regionFullName,
        LocalDate startDate,
        LocalDate endDate,
        TripStatus status,
        int memberCount,
        int maxMemberCount,
        boolean ended
) {
}
