package com.sessafy.travelplanner.region.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;

// 여행 응답 등 지역이 나오는 모든 곳에서 같은 모양을 쓴다.
public record RegionResponse(
        @Schema(description = "[변경 가능] 지역 코드. 여행을 만들 때 이 값을 보낸다. 행정구역 코드 기반 5자리 문자열이며, 실제 값은 코드표와 대조한 뒤 확정한다", example = "51150")
        String code,

        @Schema(description = "시·군 이름. 여행 만들기의 두 번째 선택 칸에 보여 준다", example = "강릉")
        String name,

        @Schema(description = "도 이름을 붙인 전체 이름. 홈 카드, 여행 상세 등 지역을 보여 주는 모든 곳에 쓴다. 특별시·광역시는 도 이름 없이 그대로다 (예: 서울)", example = "강원 강릉")
        String fullName
) {
}
