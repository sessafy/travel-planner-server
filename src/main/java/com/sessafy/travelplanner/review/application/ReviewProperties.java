package com.sessafy.travelplanner.review.application;

import org.springframework.boot.context.properties.ConfigurationProperties;

// application.yaml의 review.* 값.
// build:                  지금 심사 중인 앱 빌드 번호. 0이면 심사용 로그인이 닫혀 있다.
// loginId, loginPassword: 심사자에게 주는 아이디·비밀번호. 비밀 값이라 환경 변수(.env)로만 받는다.
@ConfigurationProperties("review")
public record ReviewProperties(int build, String loginId, String loginPassword) {

    // 비밀 값이 로그나 오류 메시지에 찍히지 않게 한다.
    @Override
    public String toString() {
        return "ReviewProperties[build=" + build + ", 나머지는 비밀 값이라 생략]";
    }
}
