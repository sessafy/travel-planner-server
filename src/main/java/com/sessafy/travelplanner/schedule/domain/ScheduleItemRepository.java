package com.sessafy.travelplanner.schedule.domain;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ScheduleItemRepository extends JpaRepository<ScheduleItem, Long> {

    // 일정 보기: 장소명·주소가 필요해서 후보를 같이 읽는다. DAY → 순서
    @Query("select s from ScheduleItem s join fetch s.candidate where s.trip.id = :tripId "
            + "order by s.day asc, s.position asc, s.id asc")
    List<ScheduleItem> findAllInOrder(@Param("tripId") Long tripId);

    @Query("select s from ScheduleItem s join fetch s.candidate where s.trip.id = :tripId and s.day = :day "
            + "order by s.position asc, s.id asc")
    List<ScheduleItem> findDayInOrder(@Param("tripId") Long tripId, @Param("day") int day);

    @Query("select coalesce(max(s.position), 0) from ScheduleItem s where s.trip.id = :tripId and s.day = :day")
    int lastPosition(@Param("tripId") Long tripId, @Param("day") int day);

    @Query("select s from ScheduleItem s where s.id = :id and s.trip.id = :tripId")
    Optional<ScheduleItem> findInTrip(@Param("id") Long id, @Param("tripId") Long tripId);

    boolean existsByTripId(Long tripId);

    // 후보마다 들어 있는 DAY. 한 줄 = [후보 번호, DAY]. 후보 카드의 scheduledDays와 확정 후 숨김에 쓴다.
    @Query("select distinct s.candidate.id, s.day from ScheduleItem s where s.trip.id = :tripId")
    List<Object[]> findCandidateDays(@Param("tripId") Long tripId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from ScheduleItem s where s.id = :id")
    int deleteItem(@Param("id") Long id);

    // 여행 기간을 줄이면 범위 밖 DAY의 일정을 지운다.
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from ScheduleItem s where s.trip.id = :tripId and s.day > :lastDay")
    int deleteAfterDay(@Param("tripId") Long tripId, @Param("lastDay") int lastDay);

    // 빈자리를 당긴다: 각 DAY 안에서 지금 순서를 지키며 1, 2, 3...으로 다시 매긴다.
    // 예: DAY 1이 [1, 3, 4]만 남았으면 [1, 2, 3]이 된다. 일정에서 빼거나 후보를 지운 뒤에 부른다.
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            UPDATE schedule_items s
            SET position = ranked.new_position
            FROM (SELECT id, ROW_NUMBER() OVER (PARTITION BY day ORDER BY position, id) AS new_position
                  FROM schedule_items WHERE trip_id = :tripId) ranked
            WHERE s.id = ranked.id AND s.position <> ranked.new_position
            """, nativeQuery = true)
    int compact(@Param("tripId") Long tripId);
}
