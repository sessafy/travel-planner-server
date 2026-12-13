package com.sessafy.travelplanner.auth.application;

// 재발급 결과: 옛 refresh token이 누구 것이었는지(memberId)와 새로 만든 refresh token 원문.
// 새 access token은 이 memberId로 만든다.
public record RotatedRefreshToken(Long memberId, String refreshToken) {
}
