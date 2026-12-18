package com.sessafy.travelplanner.trip.domain;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TripRepository extends JpaRepository<Trip, Long> {

    // 상세·수정 응답에 지역 전체 이름(시·도 이름)이 필요해서 지역과 시·도를 같이 읽는다.
    @Query("select t from Trip t join fetch t.region r join fetch r.group where t.id = :id")
    Optional<Trip> findWithRegion(@Param("id") Long id);

    boolean existsByInviteCode(String inviteCode);

    // 초대 미리보기: 지역 전체 이름이 필요해서 지역과 시·도를 같이 읽는다.
    @Query("select t from Trip t join fetch t.region r join fetch r.group where t.inviteCode = :inviteCode")
    Optional<Trip> findByInviteCodeWithRegion(@Param("inviteCode") String inviteCode);

    // 참여: 여행 줄에 잠금(SELECT ... FOR UPDATE)을 건다. 같은 여행에 참여하는 요청은 한 줄로 서서
    // 한 명씩 "자리 있나 확인 → 멤버 추가"를 끝낸다. 그래서 동시에 눌러도 4명을 넘지 않는다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Trip t where t.inviteCode = :inviteCode")
    Optional<Trip> findByInviteCodeForUpdate(@Param("inviteCode") String inviteCode);

    // 나가기·탈퇴: 멤버 줄을 바꾸기 전에 여행 줄을 잠근다. 계획자 탈퇴와 동행자 나가기·탈퇴가 엇갈려
    // "계획자 없는 여행"이 남지 않게 한 번에 하나씩 처리한다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Trip t where t.id = :id")
    Optional<Trip> findByIdForUpdate(@Param("id") Long id);

    // 멤버 줄은 DB가 함께 지운다(trip_members ON DELETE CASCADE). 후보·반응·일정 표도 같은 규칙으로 만든다.
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from Trip t where t.id = :id")
    int deleteTrip(@Param("id") Long id);
}
