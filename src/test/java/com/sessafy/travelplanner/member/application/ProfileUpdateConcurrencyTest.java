package com.sessafy.travelplanner.member.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.common.exception.ErrorCode;
import com.sessafy.travelplanner.member.domain.Member;
import com.sessafy.travelplanner.member.domain.MemberRepository;
import java.time.Clock;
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

// 두 사람이 같은 닉네임으로 "동시에" 바꾸는 경우.
// 진짜 거래(트랜잭션)가 각각 커밋되어야 해서 되돌리기 테스트가 아니라 진짜 서버처럼 돌리고, 끝나면 직접 지운다.
@SpringBootTest
class ProfileUpdateConcurrencyTest {

    private static final String WANTED = "동시에고른닉";

    @Autowired private MemberService memberService;
    @Autowired private MemberRepository memberRepository;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private Clock clock;

    private final List<Long> createdIds = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        for (Long id : createdIds) {
            jdbc.update("delete from members where id = ?", id);
        }
    }

    private Long newMember(String nickname) {
        Long id = memberRepository.save(Member.join(nickname, "color_sky", LocalDateTime.now(clock))).getId();
        createdIds.add(id);
        return id;
    }

    @Test
    void 같은_닉네임으로_동시에_바꾸면_한_명만_되고_다른_사람은_409() throws Exception {
        Long minsu = newMember("동시테스트민수");
        Long jiyoung = newMember("동시테스트지영");

        CountDownLatch startLine = new CountDownLatch(1);
        List<Callable<String>> tasks = List.of(minsu, jiyoung).stream()
                .map(id -> (Callable<String>) () -> {
                    startLine.await(); // 두 요청이 출발선에서 기다렸다가 같이 출발한다
                    try {
                        memberService.updateProfile(id, WANTED, "char_momo");
                        return "OK";
                    } catch (BusinessException e) {
                        return e.getErrorCode().name();
                    }
                })
                .toList();

        List<String> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            List<Future<String>> futures = tasks.stream().map(pool::submit).toList();
            startLine.countDown();
            for (Future<String> future : futures) {
                results.add(future.get());
            }
        }

        // 둘 다 검사를 통과해도 DB가 늦은 쪽을 거절하고, 그 거절이 500이 아니라 409로 나가야 한다.
        assertThat(results).containsExactlyInAnyOrder("OK", ErrorCode.DUPLICATE_NICKNAME.name());
        assertThat(jdbc.queryForObject("select count(*) from members where nickname = ?", Integer.class, WANTED))
                .isEqualTo(1);
    }
}
