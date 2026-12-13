package com.sessafy.travelplanner.terms.domain;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TermsAgreementRepository extends JpaRepository<TermsAgreement, Long> {

    // 이 회원이 주어진 약관들 중 "동의함"으로 남긴 약관 번호들.
    @Query("select a.terms.id from TermsAgreement a "
            + "where a.memberId = :memberId and a.agreed = true and a.terms.id in :termsIds")
    List<Long> findAgreedTermsIds(@Param("memberId") Long memberId,
                                  @Param("termsIds") Collection<Long> termsIds);
}
