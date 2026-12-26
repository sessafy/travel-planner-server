package com.sessafy.travelplanner.review.application;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

// 심사용 로그인 문이 열려 있는지, 아이디·비밀번호가 맞는지 판단한다.
// 버튼을 보여 줄지(GET /app/config)와 로그인을 받을지(POST /auth/review-login)가 같은 판단을 쓴다.
@Slf4j
@Component
@EnableConfigurationProperties(ReviewProperties.class)
public class ReviewGate {

    // 이 주소는 인터넷에 열려 있어서 짧은 비밀번호는 찍어서 맞힐 수 있다.
    static final int MIN_PASSWORD_LENGTH = 16;

    private final ReviewProperties properties;
    private final boolean open;

    public ReviewGate(ReviewProperties properties) {
        this.properties = properties;
        this.open = properties.build() > 0 && hasUsableCredentials(properties);
        if (properties.build() > 0 && !open) {
            // 서버를 멈추지는 않는다. 심사 설정 실수로 실제 사용자까지 앱을 못 쓰면 안 된다.
            log.error("심사용 로그인을 열지 못했습니다. REVIEW_LOGIN_ID가 비었거나 REVIEW_LOGIN_PASSWORD가 {}자보다 짧습니다",
                    MIN_PASSWORD_LENGTH);
        }
    }

    public boolean isOpen() {
        return open;
    }

    // 심사 중인 빌드에서만 버튼을 보여 준다. 그 전 버전을 쓰는 실제 사용자에게는 보이지 않는다.
    public boolean isUnderReview(int build) {
        return open && properties.build() == build;
    }

    public boolean accepts(String loginId, String password) {
        // 둘 다 끝까지 비교한다. 중간에 멈추면 응답 시간으로 어디까지 맞았는지 짐작할 수 있다.
        boolean sameId = same(properties.loginId(), loginId);
        boolean samePassword = same(properties.loginPassword(), password);
        return open && sameId && samePassword;
    }

    private static boolean hasUsableCredentials(ReviewProperties properties) {
        return properties.loginId() != null && !properties.loginId().isBlank()
                && properties.loginPassword() != null
                && properties.loginPassword().strip().length() >= MIN_PASSWORD_LENGTH;
    }

    private static boolean same(String expected, String actual) {
        return expected != null && actual != null && MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8), actual.getBytes(StandardCharsets.UTF_8));
    }
}
