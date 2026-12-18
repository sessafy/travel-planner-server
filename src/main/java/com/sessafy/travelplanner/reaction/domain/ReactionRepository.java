package com.sessafy.travelplanner.reaction.domain;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReactionRepository extends JpaRepository<Reaction, Long> {

    // 반응 남기기·바꾸기를 SQL 한 번으로 한다(PostgreSQL의 INSERT ... ON CONFLICT).
    // 없으면 넣고, 이미 있으면 종류만 바꾼다. 같은 사람이 버튼을 동시에 두 번 눌러도 DB가 한 줄만 남긴다.
    @Modifying(flushAutomatically = true)
    @Query(value = """
            INSERT INTO reactions (candidate_id, member_id, type, created_at, updated_at)
            VALUES (:candidateId, :memberId, :type, :now, :now)
            ON CONFLICT (candidate_id, member_id)
            DO UPDATE SET type = EXCLUDED.type, updated_at = EXCLUDED.updated_at
            """, nativeQuery = true)
    int upsert(@Param("candidateId") Long candidateId, @Param("memberId") Long memberId,
               @Param("type") String type, @Param("now") LocalDateTime now);

    @Modifying(flushAutomatically = true)
    @Query("delete from Reaction r where r.candidate.id = :candidateId and r.member.id = :memberId")
    int deleteMine(@Param("candidateId") Long candidateId, @Param("memberId") Long memberId);

    // 한 여행의 모든 반응을 [후보 번호, 회원 번호, 종류]로 한 번에 읽는다. 후보 수가 많지 않아 조회할 때 센다.
    @Query("select r.candidate.id, r.member.id, r.type from Reaction r where r.candidate.trip.id = :tripId "
            + "order by r.createdAt asc, r.id asc")
    List<Object[]> findRowsByTripId(@Param("tripId") Long tripId);

    // 여행에서 나갈 때: 그 여행에서 남긴 내 반응만 지운다(내가 추가한 후보는 남긴다).
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from Reaction r where r.member.id = :memberId "
            + "and r.candidate.id in (select c.id from Candidate c where c.trip.id = :tripId)")
    int deleteMineInTrip(@Param("memberId") Long memberId, @Param("tripId") Long tripId);

    // 탈퇴할 때: 모든 여행에서 남긴 내 반응을 지운다(정책: 복구해도 반응은 돌아오지 않는다).
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from Reaction r where r.member.id = :memberId")
    int deleteAllByMemberId(@Param("memberId") Long memberId);
}
