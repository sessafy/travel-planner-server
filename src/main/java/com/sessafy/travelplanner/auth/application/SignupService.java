package com.sessafy.travelplanner.auth.application;

import com.sessafy.travelplanner.auth.infrastructure.apple.AppleTokenCipher;
import com.sessafy.travelplanner.auth.infrastructure.jwt.JwtProvider;
import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.common.exception.ErrorCode;
import com.sessafy.travelplanner.member.application.NicknameGenerator;
import com.sessafy.travelplanner.member.application.ProfileIconPicker;
import com.sessafy.travelplanner.member.domain.Member;
import com.sessafy.travelplanner.member.domain.MemberRepository;
import com.sessafy.travelplanner.member.domain.SocialAccount;
import com.sessafy.travelplanner.member.domain.SocialAccountRepository;
import com.sessafy.travelplanner.terms.domain.Terms;
import com.sessafy.travelplanner.terms.domain.TermsAgreement;
import com.sessafy.travelplanner.terms.domain.TermsAgreementRepository;
import com.sessafy.travelplanner.terms.domain.TermsRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

// POST /auth/signup. 약관에 동의한 처음 온 사람을 회원으로 저장하고 우리 토큰을 준다.
// 회원, 소셜 계정, 약관 동의 기록은 하나의 거래로 저장한다. 중간에 실패하면 전부 취소된다.
@Service
public class SignupService {

    // 닉네임이 이미 있으면 다시 만든다. 조합이 2,000만 개라 여러 번 겹칠 일은 거의 없다.
    static final int MAX_NICKNAME_ATTEMPTS = 5;
    private static final String SOCIAL_ACCOUNT_UNIQUE = "uk_social_accounts_provider_user";

    private final SignupTokenStore signupTokenStore;
    private final TermsRepository termsRepository;
    private final TermsAgreementRepository termsAgreementRepository;
    private final MemberRepository memberRepository;
    private final SocialAccountRepository socialAccountRepository;
    private final NicknameGenerator nicknameGenerator;
    private final ProfileIconPicker profileIconPicker;
    private final JwtProvider jwtProvider;
    private final RefreshTokenService refreshTokenService;
    private final AppleTokenCipher appleTokenCipher;
    private final Clock clock;

    public SignupService(SignupTokenStore signupTokenStore, TermsRepository termsRepository,
                         TermsAgreementRepository termsAgreementRepository, MemberRepository memberRepository,
                         SocialAccountRepository socialAccountRepository, NicknameGenerator nicknameGenerator,
                         ProfileIconPicker profileIconPicker, JwtProvider jwtProvider,
                         RefreshTokenService refreshTokenService, AppleTokenCipher appleTokenCipher, Clock clock) {
        this.signupTokenStore = signupTokenStore;
        this.termsRepository = termsRepository;
        this.termsAgreementRepository = termsAgreementRepository;
        this.memberRepository = memberRepository;
        this.socialAccountRepository = socialAccountRepository;
        this.nicknameGenerator = nicknameGenerator;
        this.profileIconPicker = profileIconPicker;
        this.jwtProvider = jwtProvider;
        this.refreshTokenService = refreshTokenService;
        this.appleTokenCipher = appleTokenCipher;
        this.clock = clock;
    }

    @Transactional
    public IssuedTokens signup(String signupToken, List<TermsConsent> consents) {
        // 1. 임시 표 확인. 꺼내도 지우지 않는다(약관을 빠뜨려 400을 받으면 같은 표로 다시 보낼 수 있게).
        SignupCandidate candidate = signupTokenStore.find(signupToken)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_SIGNUP_TOKEN));

        // 2. 지금 버전의 필수 약관에 모두 동의했는지 확인.
        List<Terms> currentTerms = termsRepository.findCurrent();
        Map<Long, Boolean> agreedById = checkConsents(currentTerms, consents);

        // 3. 버튼을 두 번 눌러 두 번째 요청이 늦게 온 경우. 동시에 온 경우는 아래 저장에서 DB가 막는다.
        if (socialAccountRepository.existsByProviderAndProviderUserId(
                candidate.provider(), candidate.providerUserId())) {
            throw new BusinessException(ErrorCode.ALREADY_SIGNED_UP);
        }

        // 4. 한 번에 저장.
        LocalDateTime now = LocalDateTime.now(clock);
        Member member = memberRepository.save(
                Member.join(newUniqueNickname(nicknameGenerator, memberRepository), profileIconPicker.pickSolidColor(), now));
        SocialAccount socialAccount = SocialAccount.connect(member, candidate.provider(), candidate.providerUserId(), now);
        if (candidate.appleRefreshToken() != null) {
            // Apple 열쇠는 원래 값이 아니라 잠근 값만 DB에 넣는다. DB만 털려서는 열 수 없다.
            socialAccount.storeEncryptedAppleRefreshToken(appleTokenCipher.encrypt(candidate.appleRefreshToken()));
        }
        saveSocialAccount(socialAccount);
        for (Terms terms : currentTerms) {
            termsAgreementRepository.save(
                    TermsAgreement.record(member.getId(), terms, agreedById.get(terms.getId()), now));
        }

        // 5. 임시 표는 DB 확정(커밋)이 성공한 뒤에 지운다. 지금 지우면 안 되는 이유 두 가지:
        //    - 지운 뒤 확정 전의 짧은 순간에는 표도 없고 DB에서도 회원이 안 보인다. 그때 같은 사람의 옛 Apple 칸이
        //      만료되면 "가입 안 하고 떠남"으로 보고 Apple 연결을 끊어 버린다.
        //    - 확정이 실패하면 가입은 안 됐는데 표만 사라져서 다시 로그인해야 한다.
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                signupTokenStore.remove(signupToken);
            }
        });
        // 6. 우리 토큰을 준다.
        return new IssuedTokens(jwtProvider.createAccessToken(member.getId()),
                refreshTokenService.issue(member.getId()));
    }

    // 지금 약관을 모두 보냈고, 필수 약관은 모두 동의했는지 본다. 결과: 약관 번호 → 동의 여부.
    private Map<Long, Boolean> checkConsents(List<Terms> currentTerms, List<TermsConsent> consents) {
        if (currentTerms.isEmpty()) {
            // 약관이 DB에 없으면 동의 기록 없이 가입되는 구멍이 생긴다. 서버 설정 문제라 가입을 막는다.
            throw new IllegalStateException("DB에 약관이 없습니다. 약관을 넣는 V 파일이 실행됐는지 확인하세요");
        }
        Map<Long, Boolean> agreedById = new HashMap<>();
        for (TermsConsent consent : consents) {
            agreedById.put(consent.termsId(), consent.agreed());
        }
        for (Terms terms : currentTerms) {
            Boolean agreed = agreedById.get(terms.getId());
            if (agreed == null) {
                throw new BusinessException(ErrorCode.INVALID_INPUT); // 지금 약관 중 빠진 것이 있음
            }
            if (terms.isRequired() && !agreed) {
                throw new BusinessException(ErrorCode.REQUIRED_TERMS_NOT_AGREED);
            }
        }
        if (agreedById.size() != currentTerms.size()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT); // 없는 약관이나 옛 버전 약관 번호가 섞임
        }
        return agreedById;
    }

    // 심사용 회원을 만들 때(ReviewLoginService)도 같은 규칙을 쓴다.
    public static String newUniqueNickname(NicknameGenerator nicknameGenerator, MemberRepository memberRepository) {
        for (int attempt = 0; attempt < MAX_NICKNAME_ATTEMPTS; attempt++) {
            String nickname = nicknameGenerator.generate();
            if (!memberRepository.existsByNickname(nickname)) {
                return nickname;
            }
        }
        throw new IllegalStateException("닉네임을 " + MAX_NICKNAME_ATTEMPTS + "번 만들었지만 모두 이미 있습니다");
    }

    // 같은 소셜 계정으로 가입이 동시에 두 번 오면, 위 3번 확인은 둘 다 통과할 수 있다.
    // 그때는 DB의 UNIQUE(provider, provider_user_id)가 늦은 쪽을 거절하고, 그 거절을 409로 바꾼다.
    private void saveSocialAccount(SocialAccount socialAccount) {
        try {
            socialAccountRepository.saveAndFlush(socialAccount);
        } catch (DataIntegrityViolationException e) {
            if (e.getCause() instanceof ConstraintViolationException cause
                    && SOCIAL_ACCOUNT_UNIQUE.equals(cause.getConstraintName())) {
                throw new BusinessException(ErrorCode.ALREADY_SIGNED_UP);
            }
            throw e;
        }
    }
}
