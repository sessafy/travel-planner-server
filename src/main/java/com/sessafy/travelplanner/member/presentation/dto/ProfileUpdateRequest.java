package com.sessafy.travelplanner.member.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

// 프로필 변경 화면(8.6)은 아이콘과 닉네임을 한 번에 저장한다. 바꾸지 않은 값도 지금 값 그대로 보낸다.
public record ProfileUpdateRequest(
        @Schema(description = "닉네임. 2~13자, 한글(완성된 글자)·영문·숫자만. 띄어쓰기, 특수문자, 이모지는 안 된다. 다른 회원과 겹칠 수 없다", example = "부산가자")
        @NotNull
        @Pattern(regexp = "^[가-힣a-zA-Z0-9]{2,13}$")
        String nickname,

        @Schema(description = "프로필 아이콘 이름표. 12가지 중 하나. 목록에 없는 이름표면 400",
                example = "char_momo",
                allowableValues = {"color_lavender", "color_sky", "color_yellow", "color_mint", "color_peach", "color_gray",
                        "char_momo", "char_capcap", "char_bobo", "char_pupu", "char_nono", "char_titi"})
        @NotBlank
        @ValidProfileIcon
        String icon
) {
}
