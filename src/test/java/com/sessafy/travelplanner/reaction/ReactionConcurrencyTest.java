package com.sessafy.travelplanner.reaction;

import static org.assertj.core.api.Assertions.assertThat;

import com.sessafy.travelplanner.candidate.application.CandidateService;
import com.sessafy.travelplanner.member.domain.Member;
import com.sessafy.travelplanner.member.domain.MemberRepository;
import com.sessafy.travelplanner.reaction.application.ReactionService;
import com.sessafy.travelplanner.reaction.domain.ReactionType;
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

// 같은 사람이 같은 후보에 반응 버튼을 "동시에" 여러 번 누르는 경우(좋아요와 별로를 번갈아 빠르게 누르기 등).
// 진짜 거래가 각각 커밋되어야 해서 되돌리기 테스트가 아니라 진짜 서버처럼 돌리고, 끝나면 직접 지운다.
@SpringBootTest
class ReactionConcurrencyTest {

    @Autowired private ReactionService reactionService;
    @Autowired private CandidateService candidateService;
    @Autowired private TripService tripService;
    @Autowired private MemberRepository memberRepository;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private Clock clock;

    private Long memberId;
    private Long tripId;

    @AfterEach
    void cleanUp() {
        if (tripId != null) {
            jdbc.update("delete from trips where id = ?", tripId); // 후보·반응·멤버 줄은 DB가 함께 지운다
        }
        if (memberId != null) {
            jdbc.update("delete from members where id = ?", memberId);
        }
    }

    @Test
    void 동시에_여러_번_눌러도_반응은_한_줄이고_오류가_없다() throws Exception {
        LocalDate today = LocalDate.now(clock);
        memberId = memberRepository.save(Member.join("동시반응민수", "color_sky", LocalDateTime.now(clock))).getId();
        TripDetail trip = tripService.create(memberId, null, "51150", today, today);
        tripId = trip.tripId();
        Long candidateId = candidateService.create(memberId, tripId, "경포해변", null, null).candidateId();

        CountDownLatch startLine = new CountDownLatch(1);
        List<Callable<String>> tasks = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            ReactionType type = i % 2 == 0 ? ReactionType.LIKE : ReactionType.DISLIKE;
            tasks.add(() -> {
                startLine.await();
                try {
                    reactionService.react(memberId, tripId, candidateId, type);
                    return "OK";
                } catch (RuntimeException e) {
                    return e.getClass().getSimpleName();
                }
            });
        }

        List<String> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
            List<Future<String>> futures = tasks.stream().map(pool::submit).toList();
            startLine.countDown();
            for (Future<String> future : futures) {
                results.add(future.get());
            }
        }

        assertThat(results).containsOnly("OK");
        assertThat(jdbc.queryForObject("select count(*) from reactions where candidate_id = ?", Integer.class,
                candidateId)).isEqualTo(1);
    }
}
