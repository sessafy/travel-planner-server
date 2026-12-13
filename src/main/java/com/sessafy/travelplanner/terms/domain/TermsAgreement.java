package com.sessafy.travelplanner.terms.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// terms_agreements 표 한 줄 = "회원 7번이 서비스 약관 1버전에 동의함" 기록 하나.
// 탈퇴 후에도 5년 보관(AUTH-06)이라 회원이 지워져도 남아야 한다.
// 그래서 회원은 Member 객체로 잇지 않고 번호(memberId)만 적어 둔다. 약관은 지우지 않으니 객체로 잇는다.
@Entity
@Table(name = "terms_agreements")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TermsAgreement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long memberId;

    // 약관 하나에 동의 기록 여러 개(N:1).
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "terms_id", nullable = false)
    private Terms terms;

    @Column(nullable = false)
    private boolean agreed;

    @Column(nullable = false)
    private LocalDateTime agreedAt;

    private TermsAgreement(Long memberId, Terms terms, boolean agreed, LocalDateTime now) {
        this.memberId = memberId;
        this.terms = terms;
        this.agreed = agreed;
        this.agreedAt = now;
    }

    public static TermsAgreement record(Long memberId, Terms terms, boolean agreed, LocalDateTime now) {
        return new TermsAgreement(memberId, terms, agreed, now);
    }
}
