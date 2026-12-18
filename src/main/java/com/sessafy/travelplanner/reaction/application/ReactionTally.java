package com.sessafy.travelplanner.reaction.application;

import com.sessafy.travelplanner.reaction.domain.ReactionGroup;
import com.sessafy.travelplanner.reaction.domain.ReactionType;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 한 여행의 반응을 후보별·회원별로 세어 두는 계산기. 저장하지 않고 조회할 때마다 만든다.
// 예: rows = [(11, 7, LIKE), (11, 8, LIKE), (12, 7, DISLIKE)]
//   → likes(11) = 2, dislikes(12) = 1, typeOf(11, 8) = LIKE, reactedCount(7, [11, 12]) = 2
public class ReactionTally {

    public record MemberReaction(Long memberId, ReactionType type) {
    }

    // 후보 번호 → (회원 번호 → 반응). 들어온 순서(반응한 순서)를 지킨다.
    private final Map<Long, Map<Long, ReactionType>> byCandidate = new HashMap<>();

    private ReactionTally() {
    }

    public static ReactionTally of(List<Object[]> rows) {
        ReactionTally tally = new ReactionTally();
        for (Object[] row : rows) {
            tally.byCandidate.computeIfAbsent((Long) row[0], key -> new LinkedHashMap<>())
                    .put((Long) row[1], (ReactionType) row[2]);
        }
        return tally;
    }

    public int likes(Long candidateId) {
        return count(candidateId, ReactionType.LIKE);
    }

    public int dislikes(Long candidateId) {
        return count(candidateId, ReactionType.DISLIKE);
    }

    // 아직 안 눌렀으면 null
    public ReactionType typeOf(Long candidateId, Long memberId) {
        return byCandidate.getOrDefault(candidateId, Map.of()).get(memberId);
    }

    public List<MemberReaction> reactionsOf(Long candidateId) {
        List<MemberReaction> result = new ArrayList<>();
        byCandidate.getOrDefault(candidateId, Map.of())
                .forEach((memberId, type) -> result.add(new MemberReaction(memberId, type)));
        return result;
    }

    // 주어진 후보들 중 이 회원이 반응한 후보 수
    public int reactedCount(Long memberId, Collection<Long> candidateIds) {
        int count = 0;
        for (Long candidateId : candidateIds) {
            if (typeOf(candidateId, memberId) != null) {
                count++;
            }
        }
        return count;
    }

    // 묶음 기준(정책 2026-12-12): 반응한 사람만 놓고 센다.
    // 반응 없음 → NONE, 별로 0 → ALL_LIKE, 좋아요 > 별로 → MAJORITY_LIKE, 같음 → SPLIT, 별로 > 좋아요 → DISLIKE
    public static ReactionGroup groupOf(int likes, int dislikes) {
        if (likes == 0 && dislikes == 0) {
            return ReactionGroup.NONE;
        }
        if (dislikes == 0) {
            return ReactionGroup.ALL_LIKE;
        }
        if (likes > dislikes) {
            return ReactionGroup.MAJORITY_LIKE;
        }
        if (likes == dislikes) {
            return ReactionGroup.SPLIT;
        }
        return ReactionGroup.DISLIKE;
    }

    private int count(Long candidateId, ReactionType type) {
        return (int) byCandidate.getOrDefault(candidateId, Map.of()).values().stream()
                .filter(type::equals)
                .count();
    }
}
