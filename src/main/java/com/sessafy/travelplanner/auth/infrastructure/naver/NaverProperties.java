package com.sessafy.travelplanner.auth.infrastructure.naver;

import org.springframework.boot.context.properties.ConfigurationProperties;

// application.yaml의 naver.* 값을 담는다.
// apiUrl: 네이버 API 주소. 테스트에서 가짜 서버 주소로 바꿀 수 있게 설정으로 뺐다.
// authUrl: 네이버 로그인 주소(https://nid.naver.com). 연결 끊기는 API 주소가 아니라 이쪽에 있다.
// 로그인에는 네이버 키(Client ID, Secret)가 필요 없다. 키는 탈퇴 때 연결 끊기(/oauth2.0/revoke)에서만 쓴다.
//   환경 변수 NAVER_CLIENT_ID, NAVER_CLIENT_SECRET.
@ConfigurationProperties("naver")
public record NaverProperties(String apiUrl, String authUrl, String clientId, String clientSecret) {

    // 로그에 찍혀도 Client Secret이 남지 않게 숨긴다.
    @Override
    public String toString() {
        return "NaverProperties[apiUrl=" + apiUrl + ", authUrl=" + authUrl + ", clientId=" + clientId
                + ", clientSecret=(숨김)]";
    }
}
