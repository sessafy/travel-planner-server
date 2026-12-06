package com.sessafy.travelplanner.reaction.presentation.dto;

import com.sessafy.travelplanner.member.presentation.dto.ProfileResponse;
import io.swagger.v3.oas.annotations.media.Schema;

// 반응 현황(4.1)의 멤버 한 명. 누가 응답을 끝냈는지 보여 준다.
public record MemberProgressResponse(
        @Schema(description = "회원 ID", example = "8")
        Long memberId,

        @Schema(description = "닉네임", example = "여행가는구름")
        String nickname,

        @Schema(description = "프로필")
        ProfileResponse profile,

        @Schema(description = "반응한 후보 수", example = "3")
        int reactedCount,

        @Schema(description = "모든 후보에 반응했으면 true (응답 완료). 후보가 새로 늘면 다시 false가 된다", example = "true")
        boolean responded
) {
}
