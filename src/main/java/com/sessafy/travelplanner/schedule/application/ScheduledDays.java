package com.sessafy.travelplanner.schedule.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

// 후보마다 들어 있는 DAY를 모아 둔다. 예: rows = [(11, 1), (13, 1), (13, 2)] → daysOf(13) = [1, 2]
// 후보 카드의 scheduledDays, 확정 후 "일정에 없는 후보 숨기기"에 쓴다.
public class ScheduledDays {

    private final Map<Long, Set<Integer>> byCandidate = new TreeMap<>();

    private ScheduledDays() {
    }

    public static ScheduledDays of(List<Object[]> rows) {
        ScheduledDays result = new ScheduledDays();
        for (Object[] row : rows) {
            result.byCandidate.computeIfAbsent((Long) row[0], key -> new TreeSet<>()).add((Integer) row[1]);
        }
        return result;
    }

    // 작은 순, 겹치지 않음. 없으면 빈 목록
    public List<Integer> daysOf(Long candidateId) {
        return new ArrayList<>(byCandidate.getOrDefault(candidateId, Set.of()));
    }

    public boolean isScheduled(Long candidateId) {
        return byCandidate.containsKey(candidateId);
    }
}
