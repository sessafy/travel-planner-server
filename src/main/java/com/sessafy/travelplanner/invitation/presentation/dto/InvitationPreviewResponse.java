package com.sessafy.travelplanner.invitation.presentation.dto;

import com.sessafy.travelplanner.member.presentation.dto.ProfileResponse;
import com.sessafy.travelplanner.region.presentation.dto.RegionResponse;
import com.sessafy.travelplanner.trip.domain.TripStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

// 로그인 전에도 보이는 정보라서, 후보·반응·일정과 멤버 목록은 넣지 않는다.
public record InvitationPreviewResponse(
        @Schema(description = "여행 ID. 참여한 뒤 여행 화면으로 갈 때 쓴다", example = "3")
        Long tripId,

        @Schema(description = "COLLECTING이면 참여 화면(7.1), CONFIRMED이면 확정 일정(7.5)을 보여 준다", example = "COLLECTING")
        TripStatus status,

        @Schema(description = "여행 이름", example = "강릉 바다 여행")
        String title,

        @Schema(description = "계획자 닉네임", example = "설레는고양이284")
        String plannerNickname,

        @Schema(description = "계획자 프로필")
        ProfileResponse plannerProfile,

        @Schema(description = "지역")
        RegionResponse region,

        @Schema(description = "시작일", example = "2026-12-24")
        LocalDate startDate,

        @Schema(description = "종료일", example = "2026-12-25")
        LocalDate endDate,

        @Schema(description = "지금 멤버 수 (계획자 포함)", example = "2")
        int memberCount,

        @Schema(description = "최대 인원 (계획자 포함)", example = "4")
        int maxMemberCount,

        @Schema(description = "지금까지 모인 후보 수. 참여 화면(7.1)의 '후보 n곳'", example = "5")
        int candidateCount
) {
}
