package com.sessafy.travelplanner.region.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

// 여행 만들기(03)가 "도 → 시·군" 두 칸으로 고르게 되어 있어서 시·도별로 묶어서 준다.
public record RegionGroupResponse(
        @Schema(description = "시·도 이름. 첫 번째 선택 칸에 보여 준다", example = "강원")
        String name,

        @Schema(description = "이 시·도의 지역 목록. 서버가 정한 순서대로 보여 준다. 특별시·광역시는 자기 자신 하나만 들어 있다")
        List<RegionResponse> regions
) {
}
