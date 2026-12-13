package com.sessafy.travelplanner.auth.infrastructure.naver;

// 네이버 "회원 프로필 조회" 응답. 예: { "resultcode": "00", "message": "success", "response": { "id": "aB3x..." } }
// 이름, 이메일 같은 다른 항목은 우리 앱이 동의 항목으로 요청하지 않으므로 받지 않는다(받아도 읽지 않는다).
record NaverProfileResponse(
        String resultcode,
        String message,
        Profile response
) {

    record Profile(String id) {
    }
}
