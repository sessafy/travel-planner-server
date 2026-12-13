package com.sessafy.travelplanner.member.domain;

// DB에는 순서 번호가 아니라 이름 글자('ACTIVE')로 저장한다(Member의 @Enumerated(EnumType.STRING)).
// 그래서 값의 순서를 바꾸거나 중간에 새 값을 넣어도 이미 저장된 회원의 상태가 바뀌지 않는다.
public enum MemberStatus {
    ACTIVE,
    WITHDRAWN
}
