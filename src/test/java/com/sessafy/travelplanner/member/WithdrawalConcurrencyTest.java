package com.sessafy.travelplanner.member;

import static org.assertj.core.api.Assertions.assertThat;

import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.invitation.application.InvitationService;
import com.sessafy.travelplanner.member.application.WithdrawalService;
import com.sessafy.travelplanner.member.domain.Member;
import com.sessafy.travelplanner.member.domain.MemberRepository;
import com.sessafy.travelplanner.trip.application.TripDetail;
import com.sessafy.travelplanner.trip.application.TripService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

// 계획자 탈퇴와 동행자 탈퇴·나가기가 "동시에" 와도 계획자 없는 여행이 남지 않는지 본다.
// 진짜 거래가 각각 커밋되어야 해서 끝나면 직접 지운다. 순서 운에 기대지 않도록 여러 번 돌린다.
@SpringBootTest
class WithdrawalConcurrencyTest {

    @Autowired private WithdrawalService withdrawalService;
    @Autowired private TripService tripService;
    @Autowired private InvitationService invitationService;
    @Autowired private MemberRepository memberRepository;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private Clock clock;

    private final List<Long> memberIds = new ArrayList<>();
    private Long tripId;
    private String inviteCode;

    @AfterEach
    void cleanUp() {
        jdbc.update("delete from trips where id = ?", tripId);
        jdbc.update("delete from deleted_trip_codes where invite_code = ?", inviteCode);
        for (Long id : memberIds) {
            jdbc.update("delete from members where id = ?", id);
        }
        memberIds.clear();
    }

    private Long newMember(String nickname) {
        Long id = memberRepository.save(Member.join(nickname, "color_sky", LocalDateTime.now(clock))).getId();
        memberIds.add(id);
        return id;
    }

    private Long[] plannerAndCompanion() {
        Long planner = newMember("탈퇴동시계획자");
        Long companion = newMember("탈퇴동시동행자");
        LocalDate today = LocalDate.now(clock);
        TripDetail trip = tripService.create(planner, null, "51150", today, today);
        tripId = trip.tripId();
        inviteCode = trip.inviteCode();
        invitationService.join(companion, inviteCode);
        return new Long[] {planner, companion};
    }

    private static List<String> runAtOnce(List<Callable<String>> tasks) throws Exception {
        CountDownLatch startLine = new CountDownLatch(1);
        List<String> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(tasks.size())) {
            List<Future<String>> futures = tasks.stream()
                    .map(task -> pool.submit(() -> {
                        startLine.await();
                        return task.call();
                    }))
                    .toList();
            startLine.countDown();
            for (Future<String> future : futures) {
                results.add(future.get());
            }
        }
        return results;
    }

    private static Callable<String> catching(Callable<String> task) {
        return () -> {
            try {
                return task.call();
            } catch (BusinessException e) {
                return e.getErrorCode().name();
            } catch (Exception e) {
                return e.getClass().getSimpleName() + ": " + e.getMessage();
            }
        };
    }

    // 여행이 남아 있다면 계획자가 정확히 1명이어야 한다
    private void assertNoPlannerlessTrip() {
        Integer members = jdbc.queryForObject("select count(*) from trip_members where trip_id = ?", Integer.class, tripId);
        Integer planners = jdbc.queryForObject("select count(*) from trip_members where trip_id = ? and role = 'PLANNER'",
                Integer.class, tripId);
        Integer trips = jdbc.queryForObject("select count(*) from trips where id = ?", Integer.class, tripId);
        if (trips == 1) {
            assertThat(planners).isEqualTo(1);
        } else {
            assertThat(members).isZero();
        }
    }

    @RepeatedTest(5)
    void 계획자와_동행자_둘이_동시에_탈퇴하면_여행이_지워진다() throws Exception {
        Long[] pair = plannerAndCompanion();

        List<String> results = runAtOnce(List.of(
                catching(() -> { withdrawalService.withdraw(pair[0], null); return "OK"; }),
                catching(() -> { withdrawalService.withdraw(pair[1], null); return "OK"; })));

        assertThat(results).containsOnly("OK");
        Integer trips = jdbc.queryForObject("select count(*) from trips where id = ?", Integer.class, tripId);
        assertThat(trips).isZero();
    }

    @RepeatedTest(5)
    void 계획자_탈퇴와_동행자_나가기가_동시에_와도_계획자_없는_여행이_남지_않는다() throws Exception {
        Long[] pair = plannerAndCompanion();

        List<String> results = runAtOnce(List.of(
                catching(() -> { withdrawalService.withdraw(pair[0], null); return "OK"; }),
                catching(() -> { tripService.leave(pair[1], tripId); return "OK"; })));

        // 나가기가 먼저면 둘 다 OK(계획자 혼자 남았다가 탈퇴 → 여행 삭제).
        // 탈퇴가 먼저면 동행자가 계획자가 되어 나가기는 403 PLANNER_CANNOT_LEAVE(정상 거절).
        assertThat(results.getFirst()).isEqualTo("OK");
        assertThat(results.get(1)).isIn("OK", "PLANNER_CANNOT_LEAVE");
        assertNoPlannerlessTrip();
    }
}
