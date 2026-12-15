package com.sessafy.travelplanner.auth.infrastructure.apple;

import org.springframework.boot.context.properties.ConfigurationProperties;

// application.yaml의 apple.* 값을 담는다.
// bundleId: 우리 앱의 Bundle ID. Apple 쪽지(identityToken)의 aud(받는 앱)가 이 값이어야 한다.
//           비밀 값이 아니다(앱스토어에 공개된다). 그래서 환경 변수가 아니라 yaml에 바로 적는다.
// apiUrl:   Apple 주소. 테스트에서 가짜 서버 주소로 바꿀 수 있게 설정으로 뺐다.
@ConfigurationProperties("apple")
public record AppleProperties(String bundleId, String apiUrl) {
}
