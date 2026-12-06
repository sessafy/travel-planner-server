package com.sessafy.travelplanner.trip.presentation.dto;

import com.sessafy.travelplanner.member.presentation.dto.ProfileResponse;
import com.sessafy.travelplanner.trip.domain.TripRole;
import io.swagger.v3.oas.annotations.media.Schema;

public record TripMemberResponse(
        @Schema(description = "회원 ID. GET /members/me의 memberId와 같으면 나다", example = "7")
        Long memberId,

        @Schema(description = "닉네임", example = "설레는고양이284")
        String nickname,

        @Schema(description = "프로필")
        ProfileResponse profile,

        @Schema(description = "PLANNER: 계획자, COMPANION: 동행자", example = "PLANNER")
        TripRole role
) {
}
