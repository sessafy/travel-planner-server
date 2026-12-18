package com.sessafy.travelplanner.invitation;

import static org.assertj.core.api.Assertions.assertThat;

import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.common.exception.ErrorCode;
import com.sessafy.travelplanner.invitation.application.InvitationService;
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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

// 여러 사람이 같은 여행에 "동시에" 참여하는 경우. 자리는 계획자 포함 4명이다.
// 진짜 거래가 각각 커밋되어야 해서 되돌리기 테스트가 아니라 진짜 서버처럼 돌리고, 끝나면 직접 지운다.
@SpringBootTest
class InvitationJoinConcurrencyTest {

    @Autowired private InvitationService invitationService;
    @Autowired private TripService tripService;
    @Autowired private MemberRepository memberRepository;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private Clock clock;

    private final List<Long> memberIds = new ArrayList<>();
    private Long tripId;
    private String inviteCode;

    @AfterEach
    void cleanUp() {
        if (tripId != null) {
            jdbc.update("delete from trips where id = ?", tripId); // 멤버 줄은 DB가 함께 지운다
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

    private void newTrip() {
        LocalDate today = LocalDate.now(clock);
        TripDetail trip = tripService.create(newMember("동시참여계획자"), null, "51150", today, today);
        tripId = trip.tripId();
        inviteCode = trip.inviteCode();
    }

    private List<String> joinAtOnce(List<Long> people) throws Exception {
        CountDownLatch startLine = new CountDownLatch(1);
        List<Callable<String>> tasks = people.stream()
                .map(id -> (Callable<String>) () -> {
                    startLine.await(); // 모두 출발선에서 기다렸다가 같이 출발한다
                    try {
                        invitationService.join(id, inviteCode);
                        return "OK";
                    } catch (BusinessException e) {
                        return e.getErrorCode().name();
                    }
                })
                .toList();

        List<String> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(people.size())) {
            List<Future<String>> futures = tasks.stream().map(pool::submit).toList();
            startLine.countDown();
            for (Future<String> future : futures) {
                results.add(future.get());
            }
        }
        return results;
    }

    private int memberCount() {
        return jdbc.queryForObject("select count(*) from trip_members where trip_id = ?", Integer.class, tripId);
    }

    @Test
    void 남은_자리_3개에_6명이_동시에_참여하면_3명만_되고_나머지는_TRIP_FULL() throws Exception {
        newTrip();
        List<Long> people = new ArrayList<>();
        for (int i = 1; i <= 6; i++) {
            people.add(newMember("동시참여자" + i));
        }

        List<String> results = joinAtOnce(people);

        assertThat(results).filteredOn("OK"::equals).hasSize(3);
        assertThat(results).filteredOn(ErrorCode.TRIP_FULL.name()::equals).hasSize(3);
        assertThat(memberCount()).isEqualTo(4);
    }

    @Test
    void 같은_사람이_동시에_두_번_눌러도_한_번만_들어간다() throws Exception {
        newTrip();
        Long minsu = newMember("두번누른민수");

        List<String> results = joinAtOnce(List.of(minsu, minsu));

        assertThat(results).containsExactly("OK", "OK"); // 두 번째는 "이미 멤버"라 오류 없이 여행 정보를 준다
        assertThat(memberCount()).isEqualTo(2);
    }
}
