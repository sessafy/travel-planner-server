package com.sessafy.travelplanner.auth.infrastructure.kakao;

import org.springframework.boot.context.properties.ConfigurationProperties;

// application.yaml의 kakao.* 값을 담는다.
// appId: 카카오 개발자 콘솔의 "앱 ID"(숫자). 받은 토큰이 우리 앱에서 발급된 것인지 비교할 때 쓴다. 환경 변수 KAKAO_APP_ID.
// apiUrl: 카카오 API 주소. 테스트에서 가짜 서버 주소로 바꿀 수 있게 설정으로 뺐다.
@ConfigurationProperties("kakao")
public record KakaoProperties(long appId, String apiUrl) {
}
