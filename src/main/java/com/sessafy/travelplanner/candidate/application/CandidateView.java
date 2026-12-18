package com.sessafy.travelplanner.candidate.application;

import com.sessafy.travelplanner.reaction.domain.ReactionType;
import java.util.List;

// 후보 카드 한 장에 필요한 값. 추가한 사람이 없으면(탈퇴) suggesterId와 suggesterNickname이 null이다.
public record CandidateView(
        Long candidateId,
        String name,
        String address,
        String memo,
        Long suggesterId,
        String suggesterNickname,
        List<Integer> scheduledDays,
        int likeCount,
        int dislikeCount,
        ReactionType myReaction
) {
}
