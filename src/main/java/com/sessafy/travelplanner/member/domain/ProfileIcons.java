package com.sessafy.travelplanner.member.domain;

import java.util.List;
import java.util.stream.Stream;

// 프로필 아이콘 이름표 12개. 디자인 "단색 & 캐릭터 이름" 표의 이름을 그대로 쓴다(2026-12-13 확정).
// 서버는 그림을 갖지 않고 이름표만 저장한다. iOS는 같은 이름의 그림을 보여 준다.
// 이름표는 바꾸거나 지우지 않는다. DB에 저장된 값과 옛 앱이 그대로 쓰기 때문이다.
public final class ProfileIcons {

    // 가입할 때 이 중 하나를 무작위로 준다.
    public static final List<String> SOLID_COLORS = List.of(
            "color_lavender", "color_sky", "color_yellow", "color_mint", "color_peach", "color_gray");

    public static final List<String> CHARACTERS = List.of(
            "char_momo", "char_capcap", "char_bobo", "char_pupu", "char_nono", "char_titi");

    public static final List<String> ALL = Stream.concat(SOLID_COLORS.stream(), CHARACTERS.stream()).toList();

    private ProfileIcons() {
    }

    public static boolean isValid(String icon) {
        return ALL.contains(icon);
    }
}
