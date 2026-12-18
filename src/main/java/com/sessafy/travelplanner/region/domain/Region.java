package com.sessafy.travelplanner.region.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// regions 표 한 줄. 여행 지역 하나(강릉). 코드가 기본 키다. 데이터는 Flyway V5로만 넣고 서버는 읽기만 한다.
@Entity
@Table(name = "regions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Region {

    @Id
    @Column(length = 5)
    private String code;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_id", nullable = false)
    private RegionGroup group;

    @Column(nullable = false, length = 10)
    private String name;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    // 화면에 보여 줄 전체 이름. 시·도 이름을 붙인다(강원 강릉, 전남광주 광주).
    // 시 단위 광역시처럼 시·도와 이름이 같으면 한 번만 쓴다(서울).
    public String fullName() {
        String groupName = group.getName();
        return groupName.equals(name) ? name : groupName + " " + name;
    }
}
