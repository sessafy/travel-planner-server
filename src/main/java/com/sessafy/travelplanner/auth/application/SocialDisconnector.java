package com.sessafy.travelplanner.auth.application;

import com.sessafy.travelplanner.auth.infrastructure.apple.AppleClient;
import com.sessafy.travelplanner.auth.infrastructure.apple.AppleTokenCipher;
import com.sessafy.travelplanner.auth.infrastructure.kakao.KakaoClient;
import com.sessafy.travelplanner.auth.infrastructure.naver.NaverClient;
import com.sessafy.travelplanner.member.domain.SocialAccountRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

// 탈퇴한 회원과 소셜 서비스(카카오, 네이버, Apple)의 연결을 끊는다.
// 우리 탈퇴는 이미 DB에 확정된 뒤에 부른다. 그래서 소셜 쪽이 실패해도 탈퇴를 되돌리지 않고 로그만 남긴다(2026-12-16 결정).
// 로그에는 회원 번호와 소셜 종류만 남긴다. 토큰이나 소셜 회원번호는 남기지 않는다.
@Slf4j
@Component
public class SocialDisconnector {

    private final KakaoClient kakaoClient;
    private final NaverClient naverClient;
    private final AppleClient appleClient;
    private final AppleTokenCipher appleTokenCipher;
    private final SocialAccountRepository socialAccountRepository;
    // 탈퇴 거래가 이미 끝난 뒤에 DB를 고치므로, 새 거래를 따로 연다(REQUIRES_NEW).
    // 끝난 거래에 그냥 붙으면 저장이 확정되지 않을 수 있다(Spring 문서: afterCommit 안의 DB 작업).
    private final TransactionTemplate newTransaction;

    public SocialDisconnector(KakaoClient kakaoClient, NaverClient naverClient, AppleClient appleClient,
                              AppleTokenCipher appleTokenCipher, SocialAccountRepository socialAccountRepository,
                              PlatformTransactionManager transactionManager) {
        this.kakaoClient = kakaoClient;
        this.naverClient = naverClient;
        this.appleClient = appleClient;
        this.appleTokenCipher = appleTokenCipher;
        this.socialAccountRepository = socialAccountRepository;
        this.newTransaction = new TransactionTemplate(transactionManager);
        this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    // 어떤 실패도 밖으로 던지지 않는다. 탈퇴 응답은 소셜 결과와 상관없이 성공이다.
    public void disconnect(DisconnectTarget target) {
        try {
            switch (target.provider()) {
                case KAKAO -> kakaoClient.unlink(target.providerUserId());
                case NAVER -> disconnectNaver(target);
                case APPLE -> disconnectApple(target);
            }
        } catch (RuntimeException e) {
            // 카카오는 어드민 키로, Apple은 남겨 둔 열쇠로 나중에 다시 끊을 수 있다. 네이버는 사용자 토큰이 없어서 다시 못 끊는다.
            log.warn("소셜 연결 끊기 실패: memberId={}, provider={}, error={}",
                    target.memberId(), target.provider(), e.getClass().getSimpleName());
        }
    }

    private void disconnectNaver(DisconnectTarget target) {
        if (target.naverAccessToken() == null || target.naverAccessToken().isBlank()) {
            log.warn("네이버 토큰이 없어서 연결을 끊지 못함: memberId={}", target.memberId());
            return;
        }
        naverClient.revoke(target.naverAccessToken());
    }

    private void disconnectApple(DisconnectTarget target) {
        if (target.encryptedAppleRefreshToken() == null) {
            log.warn("Apple 열쇠가 없어서 연결을 끊지 못함: memberId={}", target.memberId());
            return;
        }
        appleClient.revoke(appleTokenCipher.decrypt(target.encryptedAppleRefreshToken()));
        // 끊기에 성공했을 때만 지운다. 실패하면 남겨 두어서 나중에 다시 끊을 수 있게 한다.
        newTransaction.executeWithoutResult(
                status -> socialAccountRepository.clearAppleRefreshToken(target.socialAccountId()));
    }
}
