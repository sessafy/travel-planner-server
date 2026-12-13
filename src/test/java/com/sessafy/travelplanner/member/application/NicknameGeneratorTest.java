package com.sessafy.travelplanner.member.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.Test;

class NicknameGeneratorTest {

    @Test
    void 형용사_명사_숫자_세자리를_붙인다() {
        NicknameWords words = new NicknameWords(List.of("설레는", "배고픈"), List.of("고양이", "푸딩"));
        // 형용사 0번, 명사 0번, 숫자 284
        NicknameGenerator generator = new NicknameGenerator(words, new FixedRandom(0, 0, 284));

        assertThat(generator.generate()).isEqualTo("설레는고양이284");
    }

    @Test
    void 숫자가_한자리면_앞을_0으로_채운다() {
        NicknameWords words = new NicknameWords(List.of("설레는", "배고픈"), List.of("고양이", "푸딩"));
        NicknameGenerator generator = new NicknameGenerator(words, new FixedRandom(1, 1, 7));

        assertThat(generator.generate()).isEqualTo("배고픈푸딩007");
    }

    @Test
    void 진짜_단어_파일은_형용사_100개_명사_200개이고_모든_조합이_닉네임_규칙에_맞다() {
        NicknameWords words = new NicknameWords();

        assertThat(words.adjectives()).hasSize(100).doesNotHaveDuplicates();
        assertThat(words.nouns()).hasSize(200).doesNotHaveDuplicates();
        // 가장 긴 형용사 + 가장 긴 명사 + 숫자 3자리도 13자를 넘지 않고, 한글만 쓴다(수정 규칙과 같은 검사).
        int longest = words.adjectives().stream().mapToInt(String::length).max().orElseThrow()
                + words.nouns().stream().mapToInt(String::length).max().orElseThrow() + 3;
        assertThat(longest).isLessThanOrEqualTo(13);
        assertThat(words.adjectives()).allMatch(word -> word.matches("[가-힣]+"));
        assertThat(words.nouns()).allMatch(word -> word.matches("[가-힣]+"));
    }

    // nextInt를 부를 때마다 정해 둔 숫자를 차례로 돌려주는 가짜 무작위.
    private static class FixedRandom implements RandomGenerator {
        private final Deque<Integer> values = new ArrayDeque<>();

        FixedRandom(Integer... values) {
            this.values.addAll(List.of(values));
        }

        @Override
        public int nextInt(int bound) {
            return values.removeFirst();
        }

        @Override
        public long nextLong() {
            throw new UnsupportedOperationException();
        }
    }
}
