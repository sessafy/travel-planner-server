package com.sessafy.travelplanner.region.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

// 지역 선택 화면이 "시 단위 / 경기 / 강원 …" 묶음으로 보여 줄 수 있게 묶어서 준다.
public record RegionGroupResponse(
        @Schema(description = "묶음 이름", example = "강원")
        String name,

        @Schema(description = "이 묶음의 지역 목록. 서버가 정한 순서대로 보여 준다")
        List<RegionResponse> regions
) {
}
