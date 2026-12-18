package com.sessafy.travelplanner.trip.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.security.SecureRandom;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.Test;

class InviteCodeGeneratorTest {

    @Test
    void 정해진_무작위면_정해진_코드가_나온다() {
        // 0번째 글자(A), 1번째(B), 30번째(9)를 차례로 고르게 한다
        RandomGenerator fixed = new RandomGenerator() {
            private final int[] picks = {0, 1, 30, 0, 1, 30};
            private int next;

            @Override
            public long nextLong() {
                return 0;
            }

            @Override
            public int nextInt(int bound) {
                return picks[next++];
            }
        };

        assertThat(new InviteCodeGenerator(fixed).generate()).isEqualTo("AB9AB9");
    }

    @Test
    void 헷갈리는_글자_없이_6글자() {
        InviteCodeGenerator generator = new InviteCodeGenerator(new SecureRandom());
        for (int i = 0; i < 1000; i++) {
            assertThat(generator.generate()).hasSize(6).matches("[A-Z2-9]{6}").doesNotContain("O", "I", "L", "0", "1");
        }
    }
}
