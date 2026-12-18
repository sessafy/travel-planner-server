package com.sessafy.travelplanner.schedule;

import static org.assertj.core.api.Assertions.assertThat;

import com.sessafy.travelplanner.candidate.application.CandidateService;
import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.common.exception.ErrorCode;
import com.sessafy.travelplanner.invitation.application.InvitationService;
import com.sessafy.travelplanner.member.domain.Member;
import com.sessafy.travelplanner.member.domain.MemberRepository;
import com.sessafy.travelplanner.reaction.application.ReactionService;
import com.sessafy.travelplanner.reaction.domain.ReactionType;
import com.sessafy.travelplanner.schedule.application.ScheduleService;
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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

// 일정 편집·확정이 다른 요청과 "동시에" 오는 경우. 진짜 거래가 각각 커밋되어야 해서 끝나면 직접 지운다.
@SpringBootTest
class ScheduleConcurrencyTest {

    @Autowired private ScheduleService scheduleService;
    @Autowired private ReactionService reactionService;
    @Autowired private CandidateService candidateService;
    @Autowired private InvitationService invitationService;
    @Autowired private TripService tripService;
    @Autowired private MemberRepository memberRepository;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private Clock clock;

    private final List<Long> memberIds = new ArrayList<>();
    private Long tripId;

    @AfterEach
    void cleanUp() {
        if (tripId != null) {
            jdbc.update("delete from trips where id = ?", tripId); // 멤버·후보·반응·일정 줄은 DB가 함께 지운다
        }
        for (Long id : memberIds) {
            jdbc.update("delete from members where id = ?", id);
        }
    }

    private Long newMember(String nickname) {
        Long id = memberRepository.save(Member.join(nickname, "color_sky", LocalDateTime.now(clock))).getId();
        memberIds.add(id);
        return id;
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

    @Test
    void 같은_날에_동시에_넣어도_순서가_1부터_겹치지_않는다() throws Exception {
        Long planner = newMember("동시일정계획자");
        LocalDate today = LocalDate.now(clock);
        TripDetail trip = tripService.create(planner, null, "51150", today, today);
        tripId = trip.tripId();
        Long candidateId = candidateService.create(planner, tripId, "경포해변", null, null).candidateId();

        List<Callable<String>> tasks = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            tasks.add(() -> {
                scheduleService.addItems(planner, tripId, 1, List.of(candidateId));
                return "OK";
            });
        }
        assertThat(runAtOnce(tasks)).containsOnly("OK");

        List<Integer> positions = jdbc.queryForList(
                "select position from schedule_items where trip_id = ? order by position", Integer.class, tripId);
        assertThat(positions).containsExactly(1, 2, 3, 4, 5, 6);
    }

    @Test
    void 반응과_확정이_동시에_와도_확정된_뒤에_남은_반응은_없다() throws Exception {
        Long planner = newMember("동시확정계획자");
        LocalDate today = LocalDate.now(clock);
        TripDetail trip = tripService.create(planner, null, "51150", today, today);
        tripId = trip.tripId();
        List<Long> companions = new ArrayList<>();
        for (int i = 1; i <= 3; i++) {
            Long companion = newMember("동시확정동행" + i);
            invitationService.join(companion, trip.inviteCode());
            companions.add(companion);
        }
        Long candidateId = candidateService.create(planner, tripId, "경포해변", null, null).candidateId();
        scheduleService.addItems(planner, tripId, 1, List.of(candidateId));

        List<Callable<String>> tasks = new ArrayList<>();
        tasks.add(() -> {
            scheduleService.confirm(planner, tripId);
            return "CONFIRMED";
        });
        for (Long companion : companions) {
            tasks.add(() -> {
                try {
                    reactionService.react(companion, tripId, candidateId, ReactionType.LIKE);
                    return "REACTED";
                } catch (BusinessException e) {
                    return e.getErrorCode().name();
                }
            });
        }
        List<String> results = runAtOnce(tasks);

        // 확정보다 먼저 끝난 반응만 남고, 확정 뒤에 온 반응은 409로 거절된다. 둘 중 어느 쪽이든 오류(500)는 없다.
        assertThat(results).contains("CONFIRMED");
        long reacted = results.stream().filter("REACTED"::equals).count();
        long rejected = results.stream().filter(ErrorCode.TRIP_CONFIRMED.name()::equals).count();
        assertThat(reacted + rejected).isEqualTo(3);
        Integer rows = jdbc.queryForObject("select count(*) from reactions where candidate_id = ?", Integer.class,
                candidateId);
        assertThat(rows).isEqualTo((int) reacted);
        // 확정 시각 뒤에 만들어진 반응이 없어야 한다
        Integer afterConfirm = jdbc.queryForObject("select count(*) from reactions r, trips t where t.id = ? "
                + "and r.candidate_id = ? and r.created_at > t.updated_at", Integer.class, tripId, candidateId);
        assertThat(afterConfirm).isZero();
    }
}
