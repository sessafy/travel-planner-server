package com.sessafy.travelplanner.auth.application;

// 로그인 결과는 둘 중 하나다.
// - 처음 온 사람: signupRequired = true, signupToken만 있다.
// - 이미 가입한 회원: signupRequired = false, 우리 토큰 두 개와 약관 다시 동의 필요 여부가 있다.
public record LoginResult(
        boolean signupRequired,
        String signupToken,
        String accessToken,
        String refreshToken,
        boolean termsAgreementRequired
) {

    static LoginResult needsSignup(String signupToken) {
        return new LoginResult(true, signupToken, null, null, false);
    }

    static LoginResult loggedIn(IssuedTokens tokens, boolean termsAgreementRequired) {
        return new LoginResult(false, null, tokens.accessToken(), tokens.refreshToken(), termsAgreementRequired);
    }
}
