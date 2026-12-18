package com.sessafy.travelplanner.reaction.application;

import com.sessafy.travelplanner.reaction.application.ReactionTally.MemberReaction;
import com.sessafy.travelplanner.reaction.domain.ReactionGroup;
import java.util.List;

// 반응 현황 탭(4.1~4.3)에 필요한 값
public record ReactionStatus(
        int memberCount,
        int respondedMemberCount,
        List<MemberProgress> members,
        List<CandidateReactions> candidates
) {

    public record MemberProgress(Long memberId, String nickname, String profileIcon, int reactedCount,
                                 boolean responded) {
    }

    public record CandidateReactions(Long candidateId, String name, List<Integer> scheduledDays, int likeCount,
                                     int dislikeCount, ReactionGroup group, List<MemberReaction> reactions) {
    }
}
