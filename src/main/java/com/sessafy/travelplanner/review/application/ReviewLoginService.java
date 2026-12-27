package com.sessafy.travelplanner.review.application;

import com.sessafy.travelplanner.auth.application.IssuedTokens;
import com.sessafy.travelplanner.auth.application.RefreshTokenService;
import com.sessafy.travelplanner.auth.application.SignupService;
import com.sessafy.travelplanner.auth.infrastructure.jwt.JwtProvider;
import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.common.exception.ErrorCode;
import com.sessafy.travelplanner.member.application.NicknameGenerator;
import com.sessafy.travelplanner.member.application.ProfileIconPicker;
import com.sessafy.travelplanner.member.domain.Member;
import com.sessafy.travelplanner.member.domain.MemberRepository;
import com.sessafy.travelplanner.review.domain.ReviewAccount;
import com.sessafy.travelplanner.review.domain.ReviewAccountRepository;
import com.sessafy.travelplanner.terms.domain.Terms;
import com.sessafy.travelplanner.terms.domain.TermsAgreement;
import com.sessafy.travelplanner.terms.domain.TermsAgreementRepository;
import com.sessafy.travelplanner.terms.domain.TermsRepository;
import com.sessafy.travelplanner.trip.application.TripService;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// POST /auth/review-login. App Store 심사자가 소셜 계정 없이 들어오는 문이다.
// 심사용 회원 한 명의 토큰만 준다. 로그인한 뒤에는 일반 회원과 똑같다(특별한 권한 없음).
@Service
public class ReviewLoginService {

    // 동행자 3명의 아이콘. 화면에서 서로 구분되도록 정해 둔다.
    private static final List<String> COMPANION_ICONS = List.of("char_momo", "char_bobo", "char_titi");

    private final ReviewGate reviewGate;
    private final ReviewAccountRepository reviewAccountRepository;
    private final ReviewSampleTrip reviewSampleTrip;
    private final MemberRepository memberRepository;
    private final TermsRepository termsRepository;
    private final TermsAgreementRepository termsAgreementRepository;
    private final NicknameGenerator nicknameGenerator;
    private final ProfileIconPicker profileIconPicker;
    private final TripService tripService;
    private final JwtProvider jwtProvider;
    private final RefreshTokenService refreshTokenService;
    private final Clock clock;

    public ReviewLoginService(ReviewGate reviewGate, ReviewAccountRepository reviewAccountRepository,
                              ReviewSampleTrip reviewSampleTrip, MemberRepository memberRepository,
                              TermsRepository termsRepository, TermsAgreementRepository termsAgreementRepository,
                              NicknameGenerator nicknameGenerator, ProfileIconPicker profileIconPicker,
                              TripService tripService, JwtProvider jwtProvider,
                              RefreshTokenService refreshTokenService, Clock clock) {
        this.reviewGate = reviewGate;
        this.reviewAccountRepository = reviewAccountRepository;
        this.reviewSampleTrip = reviewSampleTrip;
        this.memberRepository = memberRepository;
        this.termsRepository = termsRepository;
        this.termsAgreementRepository = termsAgreementRepository;
        this.nicknameGenerator = nicknameGenerator;
        this.profileIconPicker = profileIconPicker;
        this.tripService = tripService;
        this.jwtProvider = jwtProvider;
        this.refreshTokenService = refreshTokenService;
        this.clock = clock;
    }

    // 문이 닫혔을 때와 비밀번호가 틀렸을 때를 같은 오류로 준다. 바깥에서 문이 열려 있는지 알 수 없게 한다.
    @Transactional
    public IssuedTokens login(String loginId, String password) {
        if (!reviewGate.accepts(loginId, password)) {
            throw new BusinessException(ErrorCode.REVIEW_LOGIN_FAILED);
        }
        Long reviewerId = prepareReviewer();
        return new IssuedTokens(jwtProvider.createAccessToken(reviewerId), refreshTokenService.issue(reviewerId));
    }

    private Long prepareReviewer() {
        ReviewAccount account = lockAccount();
        if (!isActive(account.getReviewerId())) {
            // 심사자가 탈퇴하면 예시 여행의 계획자는 동행자에게 넘어간다. 아무도 못 보는 여행이 쌓이지 않게 정리한다.
            // 동행자 3명이 모두 빠지면 마지막 사람이 빠질 때 여행이 삭제된다.
            account.companionIds().stream().filter(this::isActive).forEach(tripService::leaveAllOnWithdrawal);
            account = lockAccount(); // 위 정리가 JPA가 기억하던 객체를 비워서 다시 읽는다
        }
        List<Long> companionIds = fillCompanions(account.companionIds());
        account.changeCompanions(companionIds);
        // 일반 회원은 탈퇴하면 30일 동안 다시 가입할 수 없지만, 심사자가 탈퇴를 눌러 본 뒤에도 심사는 이어져야 한다.
        if (!isActive(account.getReviewerId())) {
            account.changeReviewer(joinMember(profileIconPicker.pickSolidColor()));
        }
        Long reviewerId = account.getReviewerId();
        agreeToCurrentTerms(reviewerId);
        if (reviewSampleTrip.isNeeded(reviewerId)) {
            reviewSampleTrip.create(reviewerId, companionIds);
        }
        return reviewerId;
    }

    private ReviewAccount lockAccount() {
        return reviewAccountRepository.findForUpdate()
                .orElseThrow(() -> new IllegalStateException("review_accounts에 줄이 없습니다. V9 파일이 실행됐는지 확인하세요"));
    }

    private boolean isActive(Long memberId) {
        return memberId != null && memberRepository.findById(memberId)
                .filter(member -> !member.isWithdrawn())
                .isPresent();
    }

    // 빈 자리에만 새 회원을 채운다. 이미 있는 동행자는 그대로 쓴다.
    private List<Long> fillCompanions(List<Long> current) {
        List<Long> filled = new ArrayList<>();
        for (int i = 0; i < ReviewSampleTrip.COMPANION_COUNT; i++) {
            Long companionId = current.get(i);
            filled.add(isActive(companionId) ? companionId : joinMember(COMPANION_ICONS.get(i)));
        }
        return filled;
    }

    private Long joinMember(String profileIcon) {
        String nickname = SignupService.newUniqueNickname(nicknameGenerator, memberRepository);
        return memberRepository.save(
                Member.join(nickname, profileIcon, LocalDateTime.now(clock))).getId();
    }

    // 우리가 만든 계정이라 약관 동의를 미리 남긴다. 그래야 심사자가 다시 동의 화면에 막히지 않는다.
    private void agreeToCurrentTerms(Long memberId) {
        List<Terms> currentTerms = termsRepository.findCurrent();
        Set<Long> agreedIds = new HashSet<>(termsAgreementRepository.findAgreedTermsIds(memberId,
                currentTerms.stream().map(Terms::getId).toList()));
        LocalDateTime now = LocalDateTime.now(clock);
        for (Terms terms : currentTerms) {
            if (!agreedIds.contains(terms.getId())) {
                termsAgreementRepository.save(TermsAgreement.record(memberId, terms, true, now));
            }
        }
    }
}
