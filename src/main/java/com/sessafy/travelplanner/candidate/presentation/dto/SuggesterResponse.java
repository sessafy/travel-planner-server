package com.sessafy.travelplanner.candidate.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;

// 후보를 추가한 사람. 여행에서 나간 사람이어도 후보와 함께 남는다.
public record SuggesterResponse(
        @Schema(description = "회원 ID", example = "8")
        Long memberId,

        @Schema(description = "닉네임. '여행가는구름 제안'처럼 보여 준다", example = "여행가는구름")
        String nickname
) {
}
