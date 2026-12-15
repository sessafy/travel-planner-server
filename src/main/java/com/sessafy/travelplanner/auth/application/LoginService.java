package com.sessafy.travelplanner.auth.application;

import com.sessafy.travelplanner.auth.infrastructure.apple.AppleClient;
import com.sessafy.travelplanner.auth.infrastructure.jwt.JwtProvider;
import com.sessafy.travelplanner.auth.infrastructure.kakao.KakaoClient;
import com.sessafy.travelplanner.auth.infrastructure.naver.NaverClient;
import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.common.exception.ErrorCode;
import com.sessafy.travelplanner.member.domain.Member;
import com.sessafy.travelplanner.member.domain.SocialAccount;
import com.sessafy.travelplanner.member.domain.SocialAccountRepository;
import com.sessafy.travelplanner.member.domain.SocialProvider;
import com.sessafy.travelplanner.terms.application.TermsAgreementChecker;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// POST /auth/login. 소셜 토큰을 확인하고, 우리 회원인지에 따라 갈림길로 보낸다.
//   처음 온 사람     → 회원은 저장하지 않고 가입용 임시 토큰(10분)
//   탈퇴 처리된 회원 → 403 WITHDRAWN_MEMBER (30일 동안 재가입 불가)
//   가입한 회원      → 우리 토큰 + 약관이 바뀌었는지
@Service
public class LoginService {

    private final KakaoClient kakaoClient;
    private final NaverClient naverClient;
    private final AppleClient appleClient;
    private final SocialAccountRepository socialAccountRepository;
    private final SignupTokenStore signupTokenStore;
    private final TermsAgreementChecker termsAgreementChecker;
    private final JwtProvider jwtProvider;
    private final RefreshTokenService refreshTokenService;

    public LoginService(KakaoClient kakaoClient, NaverClient naverClient, AppleClient appleClient,
                        SocialAccountRepository socialAccountRepository, SignupTokenStore signupTokenStore,
                        TermsAgreementChecker termsAgreementChecker, JwtProvider jwtProvider,
                        RefreshTokenService refreshTokenService) {
        this.kakaoClient = kakaoClient;
        this.naverClient = naverClient;
        this.appleClient = appleClient;
        this.socialAccountRepository = socialAccountRepository;
        this.signupTokenStore = signupTokenStore;
        this.termsAgreementChecker = termsAgreementChecker;
        this.jwtProvider = jwtProvider;
        this.refreshTokenService = refreshTokenService;
    }

    // authorizationCode: Apple 교환권. Apple로 처음 온 사람일 때만 쓴다. 카카오·네이버는 null.
    @Transactional
    public LoginResult login(SocialProvider provider, String socialToken, String authorizationCode) {
        // 회원번호는 앱이 보낸 값이 아니라 소셜이 확인해 준 값에서만 꺼낸다.
        String providerUserId = fetchProviderUserId(provider, socialToken);

        Optional<SocialAccount> socialAccount = socialAccountRepository.findWithMember(provider, providerUserId);
        if (socialAccount.isEmpty()) {
            // Apple 교환권은 5분짜리라 가입을 기다리지 않고 지금 바꿔서 임시 표와 함께 보관한다.
            String appleRefreshToken = provider == SocialProvider.APPLE
                    ? exchangeAppleCode(authorizationCode, providerUserId)
                    : null;
            String signupToken = signupTokenStore.issue(
                    new SignupCandidate(provider, providerUserId, appleRefreshToken));
            return LoginResult.needsSignup(signupToken);
        }

        Member member = socialAccount.get().getMember();
        // 탈퇴 후 30일이 지나면 회원 줄이 지워져서 위의 "처음 온 사람"으로 간다.
        // 아직 남아 있으면 30일 안이라는 뜻이다.
        if (member.isWithdrawn()) {
            throw new BusinessException(ErrorCode.WITHDRAWN_MEMBER);
        }

        IssuedTokens tokens = new IssuedTokens(jwtProvider.createAccessToken(member.getId()),
                refreshTokenService.issue(member.getId()));
        boolean termsAgreementRequired = !termsAgreementChecker.hasAgreedToCurrentRequired(member.getId());
        return LoginResult.loggedIn(tokens, termsAgreementRequired);
    }

    // 교환권이 없으면 탈퇴 때 Apple 연결을 끊을 수 없다. 앱이 빠뜨린 것이라 400으로 알린다.
    private String exchangeAppleCode(String authorizationCode, String providerUserId) {
        if (authorizationCode == null || authorizationCode.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        return appleClient.exchangeCode(authorizationCode, providerUserId);
    }

    private String fetchProviderUserId(SocialProvider provider, String socialToken) {
        return switch (provider) {
            case KAKAO -> kakaoClient.fetchUserId(socialToken);
            case NAVER -> naverClient.fetchUserId(socialToken);
            case APPLE -> appleClient.fetchUserId(socialToken);
        };
    }
}
