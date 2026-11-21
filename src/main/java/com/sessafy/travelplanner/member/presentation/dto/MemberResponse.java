package com.sessafy.travelplanner.member.presentation.dto;

import com.sessafy.travelplanner.member.domain.SocialProvider;
import io.swagger.v3.oas.annotations.media.Schema;

public record MemberResponse(
        @Schema(description = "회원 ID", example = "7")
        Long memberId,

        @Schema(description = "닉네임. 가입할 때 서버가 자동으로 만들고, 마이페이지에서 바꿀 수 있다", example = "여행자1234")
        String nickname,

        @Schema(description = "가입한 소셜 로그인 종류", example = "KAKAO")
        SocialProvider provider
) {
}
