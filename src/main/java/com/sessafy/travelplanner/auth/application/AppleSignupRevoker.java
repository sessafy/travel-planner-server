package com.sessafy.travelplanner.auth.application;

import com.sessafy.travelplanner.auth.infrastructure.apple.AppleClient;
import com.sessafy.travelplanner.member.domain.SocialAccountRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

// Apple로 로그인만 하고 가입하지 않고 떠난 사람의 Apple 연결을 끊는다(2026-12-07 팀 결정).
// 약관 동의 전에는 흔적을 남기지 않는다는 기준을 Apple 쪽까지 맞춘다.
//
// SignupTokenStore가 Apple 열쇠가 든 칸이 저절로 사라졌을 때(10분 만료, 칸 수 상한) 부른다.
// 보관함 안에 같은 사람의 다른 칸이 있는지는 SignupTokenStore가 먼저 확인하고, 여기서는 DB를 확인한다.
@Slf4j
@Component
public class AppleSignupRevoker {

    private final AppleClient appleClient;
    private final SocialAccountRepository socialAccountRepository;

    public AppleSignupRevoker(AppleClient appleClient, SocialAccountRepository socialAccountRepository) {
        this.appleClient = appleClient;
        this.socialAccountRepository = socialAccountRepository;
    }

    // 실패해도 던지지 않고 경고 로그만 남긴다(2026-12-15 결정: 다시 시도하지 않음).
    // 다시 시도하려면 열쇠를 어딘가에 보관해야 하는데, 동의 전 흔적을 남기지 않는다는 기준과 어긋난다.
    // 연결이 남아도 사용자 아이폰 설정의 "Apple로 로그인" 목록에 우리 앱이 남는 정도이고, 사용자가 직접 지울 수 있다.
    public void revokeIfAbandoned(SignupCandidate candidate) {
        String sub = candidate.providerUserId();
        try {
            // 같은 사람이 다른 임시 표로 이미 가입했다면 끊지 않는다.
            // 끊으면 허락 전체가 취소되어, DB에 저장한 그 회원의 열쇠도 못 쓰게 된다.
            if (socialAccountRepository.existsByProviderAndProviderUserId(candidate.provider(), sub)) {
                return;
            }
            appleClient.revoke(candidate.appleRefreshToken());
        } catch (RuntimeException e) {
            // 열쇠 값은 남기지 않는다. sub는 Apple 회원 번호라 비밀이 아니고, 나중에 직접 확인할 때 필요하다.
            log.warn("가입하지 않은 Apple 사용자의 연결을 끊지 못했습니다. sub={}, 이유={}", sub, e.toString());
        }
    }
}
