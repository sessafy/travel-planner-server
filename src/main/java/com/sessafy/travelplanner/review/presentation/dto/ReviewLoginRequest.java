package com.sessafy.travelplanner.review.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record ReviewLoginRequest(
        @Schema(description = "심사용 아이디", example = "review-id")
        @NotBlank
        String loginId,

        @Schema(description = "심사용 비밀번호", example = "review-password")
        @NotBlank
        String password
) {

    // 요청 객체가 로그에 찍혀도 비밀번호는 보이지 않게 한다.
    @Override
    public String toString() {
        return "ReviewLoginRequest[비밀 값이라 생략]";
    }
}
