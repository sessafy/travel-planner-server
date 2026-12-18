package com.sessafy.travelplanner.trip.domain;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TripRepository extends JpaRepository<Trip, Long> {

    // 상세·수정 응답에 지역 전체 이름(시·도 이름)이 필요해서 지역과 시·도를 같이 읽는다.
    @Query("select t from Trip t join fetch t.region r join fetch r.group where t.id = :id")
    Optional<Trip> findWithRegion(@Param("id") Long id);

    boolean existsByInviteCode(String inviteCode);

    // 멤버 줄은 DB가 함께 지운다(trip_members ON DELETE CASCADE). 후보·반응·일정 표도 같은 규칙으로 만든다.
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from Trip t where t.id = :id")
    int deleteTrip(@Param("id") Long id);
}
