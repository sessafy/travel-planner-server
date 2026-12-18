package com.sessafy.travelplanner.region.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// region_groups 표 한 줄. 시·도 묶음(강원, 전남광주 등). 데이터는 Flyway V5로만 넣고 서버는 읽기만 한다.
@Entity
@Table(name = "region_groups")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RegionGroup {

    @Id
    private Long id;

    @Column(nullable = false, length = 10)
    private String name;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;
}
