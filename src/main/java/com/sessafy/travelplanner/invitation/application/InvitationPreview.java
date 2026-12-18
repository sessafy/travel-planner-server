package com.sessafy.travelplanner.invitation.application;

import com.sessafy.travelplanner.trip.domain.TripStatus;
import java.time.LocalDate;

// 초대 링크 미리보기에 필요한 값. 로그인 전에도 보이는 정보만 담는다(후보 내용, 반응, 일정, 멤버 목록은 없음).
public record InvitationPreview(
        Long tripId,
        TripStatus status,
        String title,
        String plannerNickname,
        String plannerProfileIcon,
        String regionCode,
        String regionName,
        String regionFullName,
        LocalDate startDate,
        LocalDate endDate,
        int memberCount,
        int maxMemberCount,
        int candidateCount
) {
}
