package com.sessafy.travelplanner.auth.application;

import com.sessafy.travelplanner.member.domain.SocialProvider;

// 소셜 확인은 끝났지만 아직 약관에 동의하지 않은 사람. 예: KAKAO + "4012345678"
// 가입용 임시 토큰으로 10분 동안만 서버 메모리에 기억한다.
//
// appleRefreshToken: Apple로 처음 온 사람만 있다. 로그인 때 교환권을 바로 바꿔 받은 Apple 열쇠(아직 잠그지 않은 원래 값).
//                    가입이 끝나면 잠가서 DB에 저장한다. 카카오·네이버는 null.
public record SignupCandidate(SocialProvider provider, String providerUserId, String appleRefreshToken) {

    public SignupCandidate(SocialProvider provider, String providerUserId) {
        this(provider, providerUserId, null);
    }

    // Apple 열쇠가 로그에 찍히지 않게 기본 toString(모든 값을 보여 줌)을 바꾼다.
    @Override
    public String toString() {
        return "SignupCandidate[provider=" + provider + ", appleRefreshToken="
                + (appleRefreshToken == null ? "없음" : "있음(생략)") + "]";
    }
}
