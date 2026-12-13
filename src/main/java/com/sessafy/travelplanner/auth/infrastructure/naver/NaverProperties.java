package com.sessafy.travelplanner.auth.infrastructure.naver;

import org.springframework.boot.context.properties.ConfigurationProperties;

// application.yaml의 naver.* 값을 담는다.
// apiUrl: 네이버 API 주소. 테스트에서 가짜 서버 주소로 바꿀 수 있게 설정으로 뺐다.
// 로그인에는 네이버 키(Client ID, Secret)가 필요 없다. 키는 탈퇴 때 연결 끊기(/oauth2.0/revoke)에서만 쓴다.
@ConfigurationProperties("naver")
public record NaverProperties(String apiUrl) {
}
