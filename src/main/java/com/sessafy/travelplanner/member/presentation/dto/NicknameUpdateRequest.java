package com.sessafy.travelplanner.member.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record NicknameUpdateRequest(
        @Schema(description = "새 닉네임. 다른 회원과 겹칠 수 없다. 길이와 쓸 수 있는 문자는 아직 미정", example = "부산가자")
        @NotBlank
        String nickname
) {
}
