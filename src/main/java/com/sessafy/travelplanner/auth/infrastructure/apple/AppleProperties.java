package com.sessafy.travelplanner.auth.infrastructure.apple;

import org.springframework.boot.context.properties.ConfigurationProperties;

// application.yaml의 apple.* 값을 담는다.
// bundleId:           우리 앱의 Bundle ID. Apple 쪽지(identityToken)의 aud(받는 앱)가 이 값이어야 한다.
//                     비밀 값이 아니다(앱스토어에 공개된다). 그래서 환경 변수가 아니라 yaml에 바로 적는다.
// apiUrl:             Apple 주소. 테스트에서 가짜 서버 주소로 바꿀 수 있게 설정으로 뺐다.
// teamId, keyId:      우리 증명서(client_secret)에 적는 Apple 개발자 팀 번호와 .p8 키 이름표.
// privateKey:         .p8 파일에서 첫 줄·마지막 줄을 빼고 가운데 글자만 한 줄로 이은 값. 증명서에 도장을 찍는다.
// tokenEncryptionKey: Apple refresh token을 DB에 잠가 둘 때 쓰는 열쇠(32바이트, Base64).
//                     서버에서 한 번 정하면 바꾸지 않는다. 바꾸면 그 전에 잠근 토큰을 열 수 없다.
// 뒤의 4개는 비밀 값이라 환경 변수(.env)로만 받는다.
@ConfigurationProperties("apple")
public record AppleProperties(
        String bundleId,
        String apiUrl,
        String teamId,
        String keyId,
        String privateKey,
        String tokenEncryptionKey
) {

    // 비밀 값이 로그나 오류 메시지에 찍히지 않게, 기본 toString(모든 값을 보여 줌)을 바꾼다.
    @Override
    public String toString() {
        return "AppleProperties[bundleId=" + bundleId + ", apiUrl=" + apiUrl + ", 나머지는 비밀 값이라 생략]";
    }
}
