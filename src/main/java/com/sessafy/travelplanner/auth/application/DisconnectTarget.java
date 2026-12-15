package com.sessafy.travelplanner.auth.application;

import com.sessafy.travelplanner.member.domain.SocialProvider;

// 탈퇴한 회원의 소셜 연결을 끊는 데 필요한 값만 담는다.
// DB 거래가 끝난 뒤에 쓰기 때문에 엔티티(SocialAccount)가 아니라 값만 옮긴다.
// encryptedAppleRefreshToken: Apple 회원만 있다. 잠긴 값 그대로다(여는 일은 SocialDisconnector가 한다).
// naverAccessToken: 네이버 회원만 앱이 보낸다. 서버는 저장하지 않는다.
public record DisconnectTarget(
        Long memberId,
        Long socialAccountId,
        SocialProvider provider,
        String providerUserId,
        String encryptedAppleRefreshToken,
        String naverAccessToken
) {

    // record는 기본으로 모든 값을 글자로 보여 준다. 로그에 찍혀도 토큰이 남지 않게 숨긴다.
    @Override
    public String toString() {
        return "DisconnectTarget[memberId=" + memberId + ", provider=" + provider + "]";
    }
}
