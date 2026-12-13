package com.sessafy.travelplanner.member.application;

import java.util.List;
import java.util.random.RandomGenerator;
import org.springframework.stereotype.Component;

// 형용사 + 명사 + 숫자 3자리. 예: 설레는 + 고양이 + 284 → "설레는고양이284"
// 겹치는지는 여기서 보지 않는다. 가입할 때 DB를 보고 겹치면 다시 부른다.
@Component
public class NicknameGenerator {

    private final NicknameWords words;
    // 무작위는 바깥에서 받는다. 테스트에서는 정해진 값을 돌려주는 가짜를 넣는다.
    private final RandomGenerator random;

    public NicknameGenerator(NicknameWords words, RandomGenerator random) {
        this.words = words;
        this.random = random;
    }

    public String generate() {
        String adjective = pick(words.adjectives());
        String noun = pick(words.nouns());
        int number = random.nextInt(1000); // 0~999
        return adjective + noun + String.format("%03d", number); // 7 → "007"
    }

    private String pick(List<String> list) {
        return list.get(random.nextInt(list.size()));
    }
}
