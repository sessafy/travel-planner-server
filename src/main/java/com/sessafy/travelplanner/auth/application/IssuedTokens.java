package com.sessafy.travelplanner.auth.application;

// 로그인·가입이 끝나면 앱에 주는 우리 토큰 두 개.
public record IssuedTokens(String accessToken, String refreshToken) {
}
