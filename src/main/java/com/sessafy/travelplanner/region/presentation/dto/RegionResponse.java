package com.sessafy.travelplanner.region.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;

// 여행 응답 등 지역이 나오는 모든 곳에서 같은 모양을 쓴다.
public record RegionResponse(
        @Schema(description = "[변경 가능] 지역 코드. 여행을 만들 때 이 값을 보낸다. 행정구역 코드 기반 5자리 문자열이며, 실제 값은 코드표와 대조한 뒤 확정한다", example = "51150")
        String code,

        @Schema(description = "화면에 보여 줄 이름. 이름이 겹치는 지역은 도 이름이 붙는다 (예: 강원 고성, 경남 고성)", example = "강릉")
        String name
) {
}
