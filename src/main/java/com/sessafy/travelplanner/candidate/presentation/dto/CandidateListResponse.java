package com.sessafy.travelplanner.candidate.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

// 확정된 여행은 일정에 없는 후보를 숨기고, 숨긴 개수를 함께 알려 준다.
public record CandidateListResponse(
        @Schema(description = "후보 목록. 확정된 여행이면 일정에 들어간 후보만 들어 있다")
        List<CandidateResponse> candidates,

        @Schema(description = "확정 때문에 숨긴 후보 수. '일정에 없는 후보 N개는 확정을 취소하면 다시 보여요'의 N. 확정 전에는 0", example = "0")
        int hiddenCandidateCount
) {
}
