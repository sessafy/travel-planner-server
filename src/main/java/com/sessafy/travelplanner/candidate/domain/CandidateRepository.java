package com.sessafy.travelplanner.candidate.domain;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CandidateRepository extends JpaRepository<Candidate, Long> {

    // 후보 목록: 추가한 사람(닉네임)을 같이 읽고, 추가한 순서로 정렬한다(같은 시각이면 번호 순).
    @Query("select c from Candidate c left join fetch c.suggester where c.trip.id = :tripId "
            + "order by c.createdAt asc, c.id asc")
    List<Candidate> findAllByTripIdInAddedOrder(@Param("tripId") Long tripId);

    // 수정·삭제: 다른 여행의 후보 번호로 오면 "없음"(404)으로 본다.
    @Query("select c from Candidate c left join fetch c.suggester where c.id = :id and c.trip.id = :tripId")
    Optional<Candidate> findInTrip(@Param("id") Long id, @Param("tripId") Long tripId);

    long countByTripId(Long tripId);

    // 반응·일정 줄은 DB가 함께 지운다(ON DELETE CASCADE로 만든다).
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from Candidate c where c.id = :id")
    int deleteCandidate(@Param("id") Long id);

    // 탈퇴할 때: 내가 추가한 후보는 남기고 추가한 사람만 비운다.
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Candidate c set c.suggester = null where c.suggester.id = :memberId")
    int clearSuggester(@Param("memberId") Long memberId);
}
