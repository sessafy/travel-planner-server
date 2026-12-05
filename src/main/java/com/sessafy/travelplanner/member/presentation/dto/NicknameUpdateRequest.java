package com.sessafy.travelplanner.member.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record NicknameUpdateRequest(
        @Schema(description = "새 닉네임. 2~13자, 한글(완성된 글자)·영문·숫자만. 띄어쓰기, 특수문자, 이모지는 안 된다. 다른 회원과 겹칠 수 없다", example = "부산가자")
        @NotNull
        @Pattern(regexp = "^[가-힣a-zA-Z0-9]{2,13}$")
        String nickname
) {
}
