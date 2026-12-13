package com.sessafy.travelplanner.member.application;

import java.util.List;
import java.util.random.RandomGenerator;
import org.springframework.stereotype.Component;

// 가입할 때 줄 프로필 아이콘: 단색 6가지 중 무작위 하나.
// [변경 가능] 이름표는 디자인이 정하기 전 임시 이름이다. 정해지면 이 목록과 iOS를 함께 바꾼다.
@Component
public class ProfileIconPicker {

    static final List<String> SOLID_COLORS = List.of("CORAL", "MINT", "SKY", "LEMON", "LAVENDER", "PEACH");

    private final RandomGenerator random;

    public ProfileIconPicker(RandomGenerator random) {
        this.random = random;
    }

    public String pickSolidColor() {
        return SOLID_COLORS.get(random.nextInt(SOLID_COLORS.size()));
    }
}
