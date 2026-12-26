package com.sessafy.travelplanner.review;

import static org.assertj.core.api.Assertions.assertThat;

import com.sessafy.travelplanner.review.application.ReviewGate;
import com.sessafy.travelplanner.review.application.ReviewProperties;
import org.junit.jupiter.api.Test;

class ReviewGateTest {

    private static final String PASSWORD = "0123456789abcdef";

    @Test
    void 심사_중인_빌드에만_버튼을_보여_준다() {
        ReviewGate gate = new ReviewGate(new ReviewProperties(12, "reviewer", PASSWORD));

        assertThat(gate.isUnderReview(12)).isTrue();
        assertThat(gate.isUnderReview(11)).isFalse();
        assertThat(gate.isUnderReview(13)).isFalse();
    }

    @Test
    void 아이디와_비밀번호가_모두_맞아야_통과한다() {
        ReviewGate gate = new ReviewGate(new ReviewProperties(12, "reviewer", PASSWORD));

        assertThat(gate.accepts("reviewer", PASSWORD)).isTrue();
        assertThat(gate.accepts("reviewer", PASSWORD + "x")).isFalse();
        assertThat(gate.accepts("other", PASSWORD)).isFalse();
        assertThat(gate.accepts(null, null)).isFalse();
    }

    @Test
    void 빌드가_0이면_비밀번호가_맞아도_닫혀_있다() {
        ReviewGate gate = new ReviewGate(new ReviewProperties(0, "reviewer", PASSWORD));

        assertThat(gate.accepts("reviewer", PASSWORD)).isFalse();
        assertThat(gate.isUnderReview(0)).isFalse(); // 앱이 build를 빠뜨린 경우
    }

    @Test
    void 아이디가_비었거나_비밀번호가_짧으면_열리지_않는다() {
        ReviewGate blank = new ReviewGate(new ReviewProperties(12, "", ""));
        ReviewGate shortPassword = new ReviewGate(new ReviewProperties(12, "reviewer", "1234"));

        assertThat(blank.isOpen()).isFalse();
        assertThat(blank.accepts("", "")).isFalse();
        assertThat(shortPassword.isOpen()).isFalse();
        assertThat(shortPassword.accepts("reviewer", "1234")).isFalse();
    }

    @Test
    void 비밀_값은_글자로_찍히지_않는다() {
        assertThat(new ReviewProperties(12, "reviewer", PASSWORD).toString()).doesNotContain("reviewer", PASSWORD);
    }
}
