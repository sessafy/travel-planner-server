package com.sessafy.travelplanner.terms.application;

import com.sessafy.travelplanner.terms.domain.Terms;
import com.sessafy.travelplanner.terms.domain.TermsAgreementRepository;
import com.sessafy.travelplanner.terms.domain.TermsRepository;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

// "이 회원이 지금 버전의 필수 약관에 모두 동의했나?"
// 약관이 바뀌어 새 버전 줄이 생기면, 옛 버전에만 동의한 회원은 false가 된다 → 다시 동의 화면.
// 로그인 응답의 termsAgreementRequired와, 나중에 다른 API를 막는 검사(403 TERMS_NOT_AGREED)가 같이 쓴다.
@Component
public class TermsAgreementChecker {

    private final TermsRepository termsRepository;
    private final TermsAgreementRepository termsAgreementRepository;

    public TermsAgreementChecker(TermsRepository termsRepository,
                                 TermsAgreementRepository termsAgreementRepository) {
        this.termsRepository = termsRepository;
        this.termsAgreementRepository = termsAgreementRepository;
    }

    @Transactional(readOnly = true)
    public boolean hasAgreedToCurrentRequired(Long memberId) {
        List<Long> requiredIds = termsRepository.findCurrent().stream()
                .filter(Terms::isRequired)
                .map(Terms::getId)
                .toList();
        if (requiredIds.isEmpty()) {
            return true;
        }
        Set<Long> agreedIds = new HashSet<>(termsAgreementRepository.findAgreedTermsIds(memberId, requiredIds));
        return agreedIds.containsAll(requiredIds);
    }
}
