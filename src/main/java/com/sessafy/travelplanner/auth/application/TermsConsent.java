package com.sessafy.travelplanner.auth.application;

// 약관 하나에 대한 사용자의 선택. 예: (1번 약관, 동의함)
public record TermsConsent(Long termsId, boolean agreed) {
}
