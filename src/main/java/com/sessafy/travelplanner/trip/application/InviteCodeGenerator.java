package com.sessafy.travelplanner.trip.application;

import java.util.random.RandomGenerator;
import org.springframework.stereotype.Component;

// 초대 코드 6글자. 예: XF2KQ7
// 헷갈리는 글자(숫자 0·1과 영문 O·I·L)는 뺐다. 사용자가 코드를 볼 일은 없지만(링크 안에 들어감),
// 링크가 깨져서 손으로 옮겨 적거나 문의할 때 읽기 쉽게 하려는 것이다.
// 31글자 × 6칸 = 약 8억 8천만 가지라 무작위로 뽑아도 겹칠 일이 거의 없다. 겹치는지는 부르는 쪽이 DB를 보고 확인한다.
@Component
public class InviteCodeGenerator {

    static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    static final int LENGTH = 6;

    // 무작위는 바깥에서 받는다(SecureRandom). 테스트에서는 정해진 값을 넣는다.
    private final RandomGenerator random;

    public InviteCodeGenerator(RandomGenerator random) {
        this.random = random;
    }

    public String generate() {
        StringBuilder code = new StringBuilder(LENGTH);
        for (int i = 0; i < LENGTH; i++) {
            code.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return code.toString();
    }
}
