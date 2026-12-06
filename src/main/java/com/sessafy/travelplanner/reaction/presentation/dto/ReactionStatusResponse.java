package com.sessafy.travelplanner.reaction.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

// 반응 현황 탭(4.1). 정책(ROLE): 계획자는 전체를, 동행자는 응답 진행(n/m명)만 본다.
public record ReactionStatusResponse(
        @Schema(description = "멤버 수 (계획자 포함). '응답 n/m명'에서 m", example = "3")
        int memberCount,

        @Schema(description = "응답을 끝낸 멤버 수. '응답 n/m명'에서 n", example = "2")
        int respondedMemberCount,

        @Schema(description = "멤버별 응답 진행. 동행자가 부르면 null", nullable = true)
        List<MemberProgressResponse> members,

        @Schema(description = "후보별 반응. 추가한 순서. 확정된 여행이면 일정에 들어간 후보만. 동행자가 부르면 null", nullable = true)
        List<CandidateReactionResponse> candidates
) {
}
