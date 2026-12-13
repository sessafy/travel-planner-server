package com.sessafy.travelplanner.auth.application;

import com.sessafy.travelplanner.member.domain.SocialProvider;

// 소셜 확인은 끝났지만 아직 약관에 동의하지 않은 사람. 예: KAKAO + "4012345678"
// 가입용 임시 토큰으로 10분 동안만 서버 메모리에 기억한다.
public record SignupCandidate(SocialProvider provider, String providerUserId) {
}
