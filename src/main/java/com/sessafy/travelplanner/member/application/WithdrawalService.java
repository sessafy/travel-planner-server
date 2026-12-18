package com.sessafy.travelplanner.member.application;

import com.sessafy.travelplanner.auth.application.DisconnectTarget;
import com.sessafy.travelplanner.auth.application.SocialDisconnector;
import com.sessafy.travelplanner.auth.domain.RefreshTokenRepository;
import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.common.exception.ErrorCode;
import com.sessafy.travelplanner.member.domain.Member;
import com.sessafy.travelplanner.member.domain.MemberRepository;
import com.sessafy.travelplanner.member.domain.SocialAccount;
import com.sessafy.travelplanner.member.domain.SocialAccountRepository;
import com.sessafy.travelplanner.candidate.domain.CandidateRepository;
import com.sessafy.travelplanner.reaction.domain.ReactionRepository;
import com.sessafy.travelplanner.trip.application.TripService;
import java.time.Clock;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

// 회원 탈퇴. 두 부분으로 나뉜다.
// 1) 우리 DB: 회원을 탈퇴 상태로 바꾸고, 그 회원의 우리 refresh token을 모두 지운다. 한 거래로 묶는다.
// 2) 소셜 연결 끊기: 1)이 DB에 확정된 뒤에 한다. 남의 서버를 기다리는 동안 DB 거래를 붙잡지 않고,
//    소셜이 실패해도 우리 탈퇴는 그대로 둔다(2026-12-16 결정).
// 소셜 계정 줄(social_accounts)은 지우지 않는다. 30일 동안 같은 소셜 계정의 재가입을 막을 때 필요하다.
// 여행: 동행자였던 여행에서는 빠지고, 계획자였던 여행은 넘기거나 지운다(TripService). 내 반응은 모두 지운다.
@Service
public class WithdrawalService {

    private final MemberRepository memberRepository;
    private final SocialAccountRepository socialAccountRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final SocialDisconnector socialDisconnector;
    private final TripService tripService;
    private final CandidateRepository candidateRepository;
    private final ReactionRepository reactionRepository;
    private final Clock clock;

    public WithdrawalService(MemberRepository memberRepository, SocialAccountRepository socialAccountRepository,
                             RefreshTokenRepository refreshTokenRepository, SocialDisconnector socialDisconnector,
                             TripService tripService, CandidateRepository candidateRepository,
                             ReactionRepository reactionRepository, Clock clock) {
        this.memberRepository = memberRepository;
        this.socialAccountRepository = socialAccountRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.socialDisconnector = socialDisconnector;
        this.tripService = tripService;
        this.candidateRepository = candidateRepository;
        this.reactionRepository = reactionRepository;
        this.clock = clock;
    }

    // naverAccessToken: 네이버 회원만 앱이 보낸다. 다른 회원은 null이고, 보내도 쓰지 않는다.
    @Transactional
    public void withdraw(Long memberId, String naverAccessToken) {
        Member member = memberRepository.findById(memberId)
                .filter(found -> !found.isWithdrawn())
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_TOKEN));

        member.withdraw(LocalDateTime.now(clock));
        refreshTokenRepository.deleteAllByMemberId(memberId);
        tripService.leaveAllOnWithdrawal(memberId);
        candidateRepository.clearSuggester(memberId); // 내가 추가한 후보는 남기고 "탈퇴한 회원"으로 보이게
        reactionRepository.deleteAllByMemberId(memberId); // 내 반응은 모두 지운다(복구해도 돌아오지 않음)

        socialAccountRepository.findByMemberId(memberId)
                .map(account -> toTarget(memberId, account, naverAccessToken))
                .ifPresent(this::disconnectAfterCommit);
    }

    private static DisconnectTarget toTarget(Long memberId, SocialAccount account, String naverAccessToken) {
        return new DisconnectTarget(memberId, account.getId(), account.getProvider(), account.getProviderUserId(),
                account.getAppleRefreshToken(), naverAccessToken);
    }

    // 거래가 확정된 다음에만 소셜 연결을 끊는다. 거래가 되돌려지면(실패) 끊지 않는다.
    private void disconnectAfterCommit(DisconnectTarget target) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                socialDisconnector.disconnect(target);
            }
        });
    }
}
