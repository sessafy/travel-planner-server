package com.sessafy.travelplanner.reaction.presentation.dto;

import com.sessafy.travelplanner.reaction.domain.ReactionType;
import io.swagger.v3.oas.annotations.media.Schema;

// 후보 하나에 멤버 한 명이 남긴 반응. 반응 현황(4.1)의 멤버별 점에 쓴다.
public record MemberReactionResponse(
        @Schema(description = "회원 ID. members의 memberId와 맞춰서 프로필을 찾는다", example = "8")
        Long memberId,

        @Schema(description = "LIKE: 좋아요, DISLIKE: 별로", example = "LIKE")
        ReactionType type
) {
}
