package com.sessafy.travelplanner.trip.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TripMemberRepository extends JpaRepository<TripMember, Long> {

    Optional<TripMember> findByTripIdAndMemberId(Long tripId, Long memberId);

    boolean existsByTripIdAndMemberId(Long tripId, Long memberId);

    long countByTripId(Long tripId);

    // 초대 미리보기에 보여 줄 계획자(닉네임, 아이콘)
    @Query("select tm from TripMember tm join fetch tm.member where tm.trip.id = :tripId "
            + "and tm.role = com.sessafy.travelplanner.trip.domain.TripRole.PLANNER")
    Optional<TripMember> findPlanner(@Param("tripId") Long tripId);

    // 홈 "내 여행": 내가 들어간 여행을 지역·시·도까지 한 번에 읽는다(여행마다 따로 읽지 않게).
    @Query("select tm from TripMember tm join fetch tm.trip t join fetch t.region r join fetch r.group "
            + "where tm.member.id = :memberId")
    List<TripMember> findMyTrips(@Param("memberId") Long memberId);

    // 여러 여행의 멤버 수를 한 번에 센다. 결과 한 줄 = [여행 번호, 멤버 수]
    @Query("select tm.trip.id, count(tm) from TripMember tm where tm.trip.id in :tripIds group by tm.trip.id")
    List<Object[]> countByTripIds(@Param("tripIds") Collection<Long> tripIds);

    // 상세의 멤버 목록: 회원 정보(닉네임, 아이콘)를 같이 읽는다. 순서는 서비스에서 정한다.
    @Query("select tm from TripMember tm join fetch tm.member where tm.trip.id = :tripId")
    List<TripMember> findWithMemberByTripId(@Param("tripId") Long tripId);

    // 탈퇴할 때 내가 속한 여행 번호. 작은 번호부터 잠가야 두 탈퇴가 서로를 기다리며 멈추지(교착) 않는다.
    @Query("select tm.trip.id from TripMember tm where tm.member.id = :memberId order by tm.trip.id asc")
    List<Long> findTripIdsByMemberId(@Param("memberId") Long memberId);

    // 계획자를 넘길 동행자 후보: 가장 먼저 참여한 순서(같으면 먼저 들어간 줄 번호 순).
    @Query("select tm from TripMember tm where tm.trip.id = :tripId and tm.role = com.sessafy.travelplanner.trip.domain.TripRole.COMPANION "
            + "order by tm.joinedAt asc, tm.id asc")
    List<TripMember> findCompanionsByJoinOrder(@Param("tripId") Long tripId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from TripMember tm where tm.id = :id")
    int deleteMembership(@Param("id") Long id);
}
