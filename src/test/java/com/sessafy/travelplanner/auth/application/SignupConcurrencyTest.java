package com.sessafy.travelplanner.auth.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.common.exception.ErrorCode;
import com.sessafy.travelplanner.member.domain.SocialProvider;
import com.sessafy.travelplanner.terms.domain.TermsRepository;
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

// 가입 버튼을 빠르게 두 번 눌러 같은 임시 표로 요청 두 개가 "동시에" 온 경우.
// 진짜 거래(트랜잭션)가 각각 커밋되어야 해서 되돌리기 테스트가 아니라 진짜 서버처럼 돌리고, 끝나면 직접 지운다.
@SpringBootTest
class SignupConcurrencyTest {

    private static final String PROVIDER_USER_ID = "concurrency-test-user";

    @Autowired private SignupService signupService;
    @Autowired private SignupTokenStore signupTokenStore;
    @Autowired private TermsRepository termsRepository;
    @Autowired private JdbcTemplate jdbc;

    @AfterEach
    void cleanUp() {
        List<Long> memberIds = jdbc.queryForList(
                "select member_id from social_accounts where provider_user_id = ?", Long.class, PROVIDER_USER_ID);
        for (Long memberId : memberIds) {
            jdbc.update("delete from members where id = ?", memberId); // 소셜 계정, refresh token, 동의 기록은 CASCADE로 함께 지워진다
        }
    }

    @Test
    void 같은_임시_표로_두_요청이_동시에_와도_회원은_한_명이고_다른_요청은_409() throws Exception {
        String signupToken = signupTokenStore.issue(new SignupCandidate(SocialProvider.KAKAO, PROVIDER_USER_ID));
        List<TermsConsent> agreeAll = termsRepository.findCurrent().stream()
                .map(terms -> new TermsConsent(terms.getId(), true)).toList();

        CountDownLatch startLine = new CountDownLatch(1);
        Callable<String> signupOnce = () -> {
            startLine.await(); // 두 요청이 출발선에서 기다렸다가 같이 출발한다
            try {
                signupService.signup(signupToken, agreeAll);
                return "OK";
            } catch (BusinessException e) {
                return e.getErrorCode().name();
            }
        };

        List<String> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<String> first = pool.submit(signupOnce);
            Future<String> second = pool.submit(signupOnce);
            startLine.countDown();
            results.add(first.get());
            results.add(second.get());
        }

        assertThat(results).containsExactlyInAnyOrder("OK", ErrorCode.ALREADY_SIGNED_UP.name());
        assertThat(jdbc.queryForObject("select count(*) from social_accounts where provider_user_id = ?",
                Integer.class, PROVIDER_USER_ID)).isEqualTo(1);
        // 진짜로 확정(커밋)됐으니 afterCommit이 불려서 임시 표가 지워졌다.
        assertThat(signupTokenStore.find(signupToken)).isEmpty();
    }
}
