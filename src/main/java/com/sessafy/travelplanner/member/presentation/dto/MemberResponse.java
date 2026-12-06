package com.sessafy.travelplanner.member.presentation.dto;

import com.sessafy.travelplanner.member.domain.SocialProvider;
import io.swagger.v3.oas.annotations.media.Schema;

public record MemberResponse(
        @Schema(description = "회원 ID. 여행 멤버 목록, 반응 등에서 '나'를 찾을 때 비교에 쓴다", example = "7")
        Long memberId,

        @Schema(description = "닉네임. 가입할 때 서버가 자동으로 만들고, 프로필 변경에서 바꿀 수 있다", example = "설레는고양이284")
        String nickname,

        @Schema(description = "프로필")
        ProfileResponse profile,

        @Schema(description = "가입한 소셜 로그인 종류. 본인에게만 보여 준다", example = "KAKAO")
        SocialProvider provider,

        @Schema(description = "마케팅 정보 수신 동의 여부. 마이페이지 토글에 쓴다", example = "false")
        boolean marketingAgreed
) {
}
