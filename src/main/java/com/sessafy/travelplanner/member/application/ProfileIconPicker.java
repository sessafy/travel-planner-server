package com.sessafy.travelplanner.member.application;

import com.sessafy.travelplanner.member.domain.ProfileIcons;
import java.util.List;
import java.util.random.RandomGenerator;
import org.springframework.stereotype.Component;

// 가입할 때 줄 프로필 아이콘: 단색 6가지 중 무작위 하나.
@Component
public class ProfileIconPicker {

    private static final List<String> SOLID_COLORS = ProfileIcons.SOLID_COLORS;

    private final RandomGenerator random;

    public ProfileIconPicker(RandomGenerator random) {
        this.random = random;
    }

    public String pickSolidColor() {
        return SOLID_COLORS.get(random.nextInt(SOLID_COLORS.size()));
    }
}
