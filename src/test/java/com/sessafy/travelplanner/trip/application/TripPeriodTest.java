package com.sessafy.travelplanner.trip.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.common.exception.ErrorCode;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class TripPeriodTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 18);

    @Test
    void 오늘_출발도_된다() {
        assertThat(TripPeriod.validate(TODAY, TODAY, TODAY).days()).isEqualTo(1);
    }

    @Test
    void 어제_출발이면_실패() {
        assertInvalid(TODAY.minusDays(1), TODAY);
    }

    @Test
    void 종료일이_시작일보다_앞이면_실패() {
        assertInvalid(TODAY.plusDays(3), TODAY.plusDays(2));
    }

    @Test
    void 최대_98박_99일까지_되고_100일은_실패() {
        assertThat(TripPeriod.validate(TODAY, TODAY.plusDays(98), TODAY).days()).isEqualTo(99);
        assertInvalid(TODAY, TODAY.plusDays(99));
    }

    @Test
    void 수정할_때_시작일을_그대로_두면_지난_날짜여도_된다() {
        LocalDate yesterday = TODAY.minusDays(1);

        assertThat(TripPeriod.validateChange(yesterday, TODAY.plusDays(1), TODAY, yesterday).days()).isEqualTo(3);
    }

    @Test
    void 수정할_때_시작일을_지난_날짜로_바꾸면_실패() {
        assertThatThrownBy(() -> TripPeriod.validateChange(TODAY.minusDays(2), TODAY, TODAY, TODAY.minusDays(1)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_TRIP_PERIOD);
    }

    @Test
    void 수정할_때도_종료일이_시작일보다_앞이거나_99일을_넘으면_실패() {
        LocalDate yesterday = TODAY.minusDays(1);

        assertThatThrownBy(() -> TripPeriod.validateChange(yesterday, yesterday.minusDays(1), TODAY, yesterday))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> TripPeriod.validateChange(yesterday, yesterday.plusDays(99), TODAY, yesterday))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void 자동_이름은_시도_시군구_N박_M일() {
        assertThat(TripPeriod.validate(TODAY, TODAY.plusDays(2), TODAY).autoTitle("강원 강릉")).isEqualTo("강원 강릉 2박 3일");
        assertThat(TripPeriod.validate(TODAY, TODAY, TODAY).autoTitle("서울")).isEqualTo("서울 0박 1일");
    }

    private static void assertInvalid(LocalDate start, LocalDate end) {
        assertThatThrownBy(() -> TripPeriod.validate(start, end, TODAY))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_TRIP_PERIOD);
    }
}
