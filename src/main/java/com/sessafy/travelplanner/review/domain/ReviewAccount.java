package com.sessafy.travelplanner.review.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// review_accounts 표의 하나뿐인 줄. 심사용 회원과 예시 여행 동행자의 회원 번호를 기억한다.
@Entity
@Table(name = "review_accounts")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReviewAccount {

    @Id
    private Long id;

    private Long reviewerId;

    private Long companionId;

    public void changeReviewer(Long reviewerId) {
        this.reviewerId = reviewerId;
    }

    public void changeCompanion(Long companionId) {
        this.companionId = companionId;
    }
}
