package com.sessafy.travelplanner.member.application;

// 내 정보 결과. 컨트롤러가 이 값을 API 응답 모양(MemberResponse)으로 바꾼다.
public record MemberInfo(Long memberId, String nickname, String profileIcon) {
}
