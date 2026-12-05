package com.sessafy.travelplanner.reaction.presentation.dto;

import com.sessafy.travelplanner.reaction.domain.ReactionGroup;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

// 반응 현황(4.1)의 후보 한 줄
public record CandidateReactionResponse(
        @Schema(description = "후보 ID", example = "11")
        Long candidateId,

        @Schema(description = "장소명", example = "안목해변 카페거리")
        String name,

        @Schema(description = "이 후보가 들어 있는 DAY 번호. 없으면 빈 배열", example = "[1]")
        List<Integer> scheduledDays,

        @Schema(description = "좋아요 수", example = "3")
        int likeCount,

        @Schema(description = "별로 수", example = "0")
        int dislikeCount,

        @Schema(description = "[변경 가능] 묶음. 서버가 반응한 사람만 놓고 계산한다. NONE이면 어느 묶음에도 보여 주지 않는다", example = "ALL_LIKE")
        ReactionGroup group,

        @Schema(description = "멤버별 반응. 반응하지 않은 멤버는 들어 있지 않다")
        List<MemberReactionResponse> reactions
) {
}
