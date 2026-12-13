package com.sessafy.travelplanner.member.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ProfileIconsTest {

    @Test
    void 디자인_표대로_단색_6개_캐릭터_6개_모두_12개이고_겹치지_않는다() {
        assertThat(ProfileIcons.SOLID_COLORS).hasSize(6).allMatch(icon -> icon.startsWith("color_"));
        assertThat(ProfileIcons.CHARACTERS).hasSize(6).allMatch(icon -> icon.startsWith("char_"));
        assertThat(ProfileIcons.ALL).hasSize(12).doesNotHaveDuplicates();
    }

    @Test
    void 목록에_있는_이름표만_맞다고_한다() {
        assertThat(ProfileIcons.isValid("char_momo")).isTrue();
        assertThat(ProfileIcons.isValid("CORAL")).isFalse(); // 예전 임시 이름
        assertThat(ProfileIcons.isValid("Char_Momo")).isFalse(); // 대소문자도 정확히
        assertThat(ProfileIcons.isValid(null)).isFalse();
    }

    @Test
    void DB_칸_길이_20자_안에_들어간다() {
        assertThat(ProfileIcons.ALL).allMatch(icon -> icon.length() <= 20);
    }
}
