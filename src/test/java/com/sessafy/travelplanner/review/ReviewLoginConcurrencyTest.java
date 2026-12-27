package com.sessafy.travelplanner.review;

import static org.assertj.core.api.Assertions.assertThat;

import com.sessafy.travelplanner.review.application.ReviewLoginService;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

// 심사자 여러 명이 동시에 처음 로그인해도 회원 4명(심사자, 동행자 3명)과 예시 여행 4개만 생긴다.
// 진짜 거래가 각각 커밋되어야 해서 끝나면 직접 지운다.
@SpringBootTest(properties = {"swagger.username=test-user", "swagger.password=test-pass", "review.build=12",
        "review.login-id=test-reviewer", "review.login-password=test-review-password"})
class ReviewLoginConcurrencyTest {

    @Autowired private ReviewLoginService reviewLoginService;
    @Autowired private JdbcTemplate jdbc;

    @AfterEach
    void cleanUp() {
        Map<String, Object> account = jdbc.queryForMap("select reviewer_id, companion_id, second_companion_id, "
                + "third_companion_id from review_accounts where id = 1");
        for (Object memberId : account.values()) {
            jdbc.update("delete from trips where id in (select trip_id from trip_members where member_id = ?)", memberId);
        }
        for (Object memberId : account.values()) {
            jdbc.update("delete from members where id = ?", memberId);
        }
    }

    @Test
    void 동시에_처음_로그인해도_회원과_예시_여행은_한_벌만_생긴다() throws Exception {
        Integer membersBefore = jdbc.queryForObject("select count(*) from members", Integer.class);
        Integer tripsBefore = jdbc.queryForObject("select count(*) from trips", Integer.class);

        CountDownLatch startLine = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(4)) {
            for (int i = 0; i < 4; i++) {
                futures.add(pool.submit(() -> {
                    startLine.await();
                    return reviewLoginService.login("test-reviewer", "test-review-password");
                }));
            }
            startLine.countDown();
            for (Future<?> future : futures) {
                assertThat(future.get()).isNotNull();
            }
        }

        assertThat(jdbc.queryForObject("select count(*) from members", Integer.class)).isEqualTo(membersBefore + 4);
        assertThat(jdbc.queryForObject("select count(*) from trips", Integer.class)).isEqualTo(tripsBefore + 4);
    }
}
