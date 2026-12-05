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

        @Schema(description = "[변경 가능] 배경 색 이름표. 색 목록은 디자인이 정하면 확정한다", example = "MINT")
        @NotBlank
        String color,

        @Schema(description = "[변경 가능] 캐릭터 이름표. null이면 캐릭터 없이 단색만 보여 준다. 캐릭터 목록은 디자인이 정하면 확정한다", example = "CAT", nullable = true)
        String character
) {
}
