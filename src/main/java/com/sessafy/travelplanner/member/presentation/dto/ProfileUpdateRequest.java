package com.sessafy.travelplanner.member.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record ProfileUpdateRequest(
        @Schema(description = "[변경 가능] 고를 캐릭터 이름표. null을 보내면 캐릭터 없이 단색으로 돌아간다. 색은 사용자가 고르지 않는다", example = "CAT", nullable = true)
        String character
) {
}
