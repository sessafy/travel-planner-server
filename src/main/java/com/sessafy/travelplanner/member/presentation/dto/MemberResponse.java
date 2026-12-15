package com.sessafy.travelplanner.member.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record MemberResponse(
        @Schema(description = "회원 ID. 여행 멤버 목록, 반응 등에서 '나'를 찾을 때 비교에 쓴다", example = "7")
        Long memberId,

        @Schema(description = "닉네임. 가입할 때 서버가 자동으로 만들고, 프로필 변경에서 바꿀 수 있다", example = "설레는고양이284")
        String nickname,

        // 가입한 소셜 종류(provider)는 2026-12-16 기획에서 마이페이지의 "카카오로 로그인 중" 글자가 빠져 함께 뺐다.
        @Schema(description = "프로필")
        ProfileResponse profile
) {
}
