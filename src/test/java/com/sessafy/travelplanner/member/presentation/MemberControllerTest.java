package com.sessafy.travelplanner.member.presentation;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sessafy.travelplanner.auth.infrastructure.jwt.JwtProvider;
import com.sessafy.travelplanner.member.domain.Member;
import com.sessafy.travelplanner.member.domain.MemberRepository;
import com.sessafy.travelplanner.member.domain.SocialAccount;
import com.sessafy.travelplanner.member.domain.SocialAccountRepository;
import com.sessafy.travelplanner.member.domain.SocialProvider;
import java.time.Clock;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

// 진짜 서버처럼 출입증 검사부터 DB까지 모두 거쳐 본다. 저장한 회원은 끝나면 되돌린다.
@SpringBootTest(properties = {"swagger.username=test-user", "swagger.password=test-pass"})
@AutoConfigureMockMvc
@Transactional
class MemberControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtProvider jwtProvider;
    @Autowired private MemberRepository memberRepository;
    @Autowired private SocialAccountRepository socialAccountRepository;
    @Autowired private Clock clock;

    private Member signedUp(String nickname, SocialProvider provider, String providerUserId) {
        LocalDateTime now = LocalDateTime.now(clock);
        Member member = memberRepository.save(Member.join(nickname, "color_peach", now));
        socialAccountRepository.save(SocialAccount.connect(member, provider, providerUserId, now));
        return member;
    }

    private String bearerFor(Long memberId) {
        return "Bearer " + jwtProvider.createAccessToken(memberId);
    }

    @Test
    void 출입증의_회원_정보를_준다() throws Exception {
        Member member = signedUp("설레는고양이284", SocialProvider.NAVER, "member-test-naver-id");

        mockMvc.perform(get("/members/me").header(HttpHeaders.AUTHORIZATION, bearerFor(member.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberId").value(member.getId()))
                .andExpect(jsonPath("$.nickname").value("설레는고양이284"))
                .andExpect(jsonPath("$.profile.icon").value("color_peach"))
                .andExpect(jsonPath("$.provider").doesNotExist()); // 2026-12-16 기획에서 뺐다
    }

    @Test
    void 탈퇴한_회원의_출입증이면_401_INVALID_TOKEN() throws Exception {
        // 탈퇴해도 30분짜리 출입증은 서명만 보면 아직 통과한다. 회원 상태를 보고 막는다.
        Member member = signedUp("배고픈푸딩123", SocialProvider.KAKAO, "member-test-kakao-id");
        member.withdraw(LocalDateTime.now(clock));

        mockMvc.perform(get("/members/me").header(HttpHeaders.AUTHORIZATION, bearerFor(member.getId())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    @Test
    void 회원이_없는_출입증이면_401_INVALID_TOKEN() throws Exception {
        // 탈퇴 30일 뒤 회원 줄이 지워진 경우. 출입증 서명은 진짜다.
        mockMvc.perform(get("/members/me").header(HttpHeaders.AUTHORIZATION, bearerFor(987_654_321L)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }
}
