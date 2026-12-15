package com.sessafy.travelplanner.auth.infrastructure.kakao;

import org.springframework.boot.context.properties.ConfigurationProperties;

// application.yaml의 kakao.* 값을 담는다.
// appId: 카카오 개발자 콘솔의 "앱 ID"(숫자). 받은 토큰이 우리 앱에서 발급된 것인지 비교할 때 쓴다. 환경 변수 KAKAO_APP_ID.
// apiUrl: 카카오 API 주소. 테스트에서 가짜 서버 주소로 바꿀 수 있게 설정으로 뺐다.
// adminKey: 카카오 개발자 콘솔의 "어드민 키". 탈퇴 때 연결 끊기(/v1/user/unlink)에 쓴다. 환경 변수 KAKAO_ADMIN_KEY.
//   이 키 하나로 우리 앱의 모든 사용자 연결을 끊을 수 있어서 비밀 중에서도 특히 조심한다.
@ConfigurationProperties("kakao")
public record KakaoProperties(long appId, String apiUrl, String adminKey) {

    // record는 기본으로 모든 값을 글자로 보여 준다. 로그에 찍혀도 어드민 키가 남지 않게 숨긴다.
    @Override
    public String toString() {
        return "KakaoProperties[appId=" + appId + ", apiUrl=" + apiUrl + ", adminKey=(숨김)]";
    }
}
