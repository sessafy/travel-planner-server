package com.sessafy.travelplanner.member.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;

// 서버는 그림을 갖지 않고 "어떤 아이콘"이라는 이름표만 준다. 그림은 앱이 가진다.
// 여행 멤버 목록, 후보 제안자 등 다른 사람의 프로필에도 같은 모양을 쓴다.
public record ProfileResponse(
        @Schema(description = "프로필 아이콘 이름표. 12가지 중 하나이고 항상 값이 있다. 디자인의 이름을 그대로 쓴다. "
                + "가입할 때 서버가 단색 6가지 중 하나를 무작위로 고르고, 프로필 변경에서 12가지 중 하나로 바꿀 수 있다",
                example = "color_lavender",
                allowableValues = {"color_lavender", "color_sky", "color_yellow", "color_mint", "color_peach", "color_gray",
                        "char_momo", "char_capcap", "char_bobo", "char_pupu", "char_nono", "char_titi"})
        String icon
) {
}
