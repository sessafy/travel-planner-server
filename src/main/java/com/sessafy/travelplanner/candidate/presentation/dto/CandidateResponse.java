package com.sessafy.travelplanner.candidate.presentation.dto;

import com.sessafy.travelplanner.reaction.domain.ReactionType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

// 후보 카드 한 장. 후보 탭(04), 반응 카드(7.2), 일정에 장소 추가(5.1)에서 같은 모양을 쓴다.
public record CandidateResponse(
        @Schema(description = "후보 ID", example = "11")
        Long candidateId,

        @Schema(description = "장소명", example = "안목해변 카페거리")
        String name,

        @Schema(description = "주소. 입력하지 않았으면 null", example = "강원 강릉시 창해로", nullable = true)
        String address,

        @Schema(description = "메모. 입력하지 않았으면 null", example = "일출 보고 커피 한 잔", nullable = true)
        String memo,

        @Schema(description = "추가한 사람. 탈퇴한 회원이면 null이고, 앱은 '탈퇴한 회원'으로 보여 준다", nullable = true)
        SuggesterResponse suggester,

        @Schema(description = "이 후보가 들어 있는 DAY 번호 (작은 순, 겹치지 않음). 'DAY 1' 표시와 삭제 경고의 '포함된 일정'에 쓴다. 없으면 빈 배열", example = "[1]")
        List<Integer> scheduledDays,

        @Schema(description = "좋아요 수", example = "3")
        int likeCount,

        @Schema(description = "별로 수", example = "0")
        int dislikeCount,

        @Schema(description = "내 반응. 아직 안 눌렀으면 null", example = "LIKE", nullable = true)
        ReactionType myReaction
) {
}
