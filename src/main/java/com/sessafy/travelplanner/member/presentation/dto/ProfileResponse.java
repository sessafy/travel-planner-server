package com.sessafy.travelplanner.member.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;

// 서버는 그림을 갖지 않고 "어떤 색, 어떤 캐릭터"라는 이름표만 준다. 그림은 앱이 가진다.
// 여행 멤버 목록, 후보 제안자 등 다른 사람의 프로필에도 같은 모양을 쓴다.
public record ProfileResponse(
        @Schema(description = "[변경 가능] 배경 색 이름표. 가입할 때 서버가 무작위로 고르고, 프로필 변경에서 바꿀 수 있다. 색 목록은 디자인이 정하면 확정한다", example = "CORAL")
        String color,

        @Schema(description = "[변경 가능] 캐릭터 이름표. 캐릭터를 고르지 않았으면 null이고, 이때는 단색만 보여 준다. 캐릭터 목록은 디자인이 정하면 확정한다", example = "CAT", nullable = true)
        String character
) {
}
