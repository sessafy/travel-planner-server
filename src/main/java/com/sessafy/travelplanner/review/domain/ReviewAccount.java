package com.sessafy.travelplanner.review.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Arrays;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// review_accounts 표의 하나뿐인 줄. 심사용 회원과 예시 여행 동행자 3명의 회원 번호를 기억한다.
@Entity
@Table(name = "review_accounts")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReviewAccount {

    @Id
    private Long id;

    private Long reviewerId;

    private Long companionId;

    private Long secondCompanionId;

    private Long thirdCompanionId;

    public void changeReviewer(Long reviewerId) {
        this.reviewerId = reviewerId;
    }

    // 동행자 3명의 회원 번호. 아직 만들지 않은 자리는 null이다.
    public List<Long> companionIds() {
        return Arrays.asList(companionId, secondCompanionId, thirdCompanionId);
    }

    public void changeCompanions(List<Long> companionIds) {
        this.companionId = companionIds.get(0);
        this.secondCompanionId = companionIds.get(1);
        this.thirdCompanionId = companionIds.get(2);
    }
}
