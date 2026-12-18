package com.sessafy.travelplanner.region.domain;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RegionRepository extends JpaRepository<Region, String> {

    // 지역 목록 화면: 시·도까지 한 번에 읽고, 시·도 순서 → 시·도 안 순서로 정렬한다.
    @Query("select r from Region r join fetch r.group g order by g.displayOrder, r.displayOrder")
    List<Region> findAllOrdered();

    // 여행을 만들 때: 전체 이름(시·도 이름 포함)이 필요해서 시·도를 같이 읽는다.
    @Query("select r from Region r join fetch r.group where r.code = :code")
    Optional<Region> findWithGroup(@Param("code") String code);
}
