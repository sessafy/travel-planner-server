package com.sessafy.travelplanner.reaction;

import static org.assertj.core.api.Assertions.assertThat;

import com.sessafy.travelplanner.reaction.application.ReactionTally;
import com.sessafy.travelplanner.reaction.domain.ReactionGroup;
import org.junit.jupiter.api.Test;

class ReactionTallyTest {

    @Test
    void 묶음은_반응한_사람만_놓고_센다() {
        assertThat(ReactionTally.groupOf(0, 0)).isEqualTo(ReactionGroup.NONE);
        assertThat(ReactionTally.groupOf(3, 0)).isEqualTo(ReactionGroup.ALL_LIKE);
        assertThat(ReactionTally.groupOf(1, 0)).isEqualTo(ReactionGroup.ALL_LIKE);
        assertThat(ReactionTally.groupOf(2, 1)).isEqualTo(ReactionGroup.MAJORITY_LIKE);
        assertThat(ReactionTally.groupOf(1, 1)).isEqualTo(ReactionGroup.SPLIT);
        assertThat(ReactionTally.groupOf(1, 2)).isEqualTo(ReactionGroup.DISLIKE);
        assertThat(ReactionTally.groupOf(0, 1)).isEqualTo(ReactionGroup.DISLIKE);
    }
}
