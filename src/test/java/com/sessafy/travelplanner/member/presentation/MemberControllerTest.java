package com.sessafy.travelplanner.member.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import org.springframework.http.MediaType;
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

    // ---- 프로필 변경 ----

    private static String profileBody(String nickname, String icon) {
        return """
                {"nickname": "%s", "icon": "%s"}
                """.formatted(nickname, icon);
    }

    @Test
    void 닉네임과_아이콘을_바꾸면_저장하고_새_값을_준다() throws Exception {
        Member member = signedUp("설레는고양이284", SocialProvider.KAKAO, "member-test-kakao-id");

        mockMvc.perform(put("/members/me/profile").header(HttpHeaders.AUTHORIZATION, bearerFor(member.getId()))
                        .contentType(MediaType.APPLICATION_JSON).content(profileBody("부산가자", "char_momo")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nickname").value("부산가자"))
                .andExpect(jsonPath("$.profile.icon").value("char_momo"));

        Member saved = memberRepository.findById(member.getId()).orElseThrow();
        assertThat(saved.getNickname()).isEqualTo("부산가자");
        assertThat(saved.getProfileIcon()).isEqualTo("char_momo");
    }

    @Test
    void 아이콘만_바꾸고_내_닉네임을_그대로_보내도_된다() throws Exception {
        // 앱은 바꾸지 않은 값도 지금 값 그대로 보낸다. 자기 닉네임에 409가 나면 안 된다.
        Member member = signedUp("설레는고양이284", SocialProvider.KAKAO, "member-test-kakao-id");

        mockMvc.perform(put("/members/me/profile").header(HttpHeaders.AUTHORIZATION, bearerFor(member.getId()))
                        .contentType(MediaType.APPLICATION_JSON).content(profileBody("설레는고양이284", "char_momo")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nickname").value("설레는고양이284"))
                .andExpect(jsonPath("$.profile.icon").value("char_momo"));
    }

    @Test
    void 다른_회원이_쓰는_닉네임이면_409() throws Exception {
        signedUp("부산가자", SocialProvider.NAVER, "member-test-naver-id");
        Member member = signedUp("설레는고양이284", SocialProvider.KAKAO, "member-test-kakao-id");

        mockMvc.perform(put("/members/me/profile").header(HttpHeaders.AUTHORIZATION, bearerFor(member.getId()))
                        .contentType(MediaType.APPLICATION_JSON).content(profileBody("부산가자", "char_momo")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_NICKNAME"));
    }

    @Test
    void 없는_아이콘이면_400_BAD_REQUEST() throws Exception {
        Member member = signedUp("설레는고양이284", SocialProvider.KAKAO, "member-test-kakao-id");

        mockMvc.perform(put("/members/me/profile").header(HttpHeaders.AUTHORIZATION, bearerFor(member.getId()))
                        .contentType(MediaType.APPLICATION_JSON).content(profileBody("부산가자", "char_dragon")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void 닉네임_규칙에_안_맞으면_400_BAD_REQUEST() throws Exception {
        Member member = signedUp("설레는고양이284", SocialProvider.KAKAO, "member-test-kakao-id");

        for (String bad : new String[]{"부", "부산 가자", "부산가자!", "열네글자를넘는아주아주긴닉네임"}) {
            mockMvc.perform(put("/members/me/profile").header(HttpHeaders.AUTHORIZATION, bearerFor(member.getId()))
                            .contentType(MediaType.APPLICATION_JSON).content(profileBody(bad, "char_momo")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
        }
    }

    @Test
    void 탈퇴한_회원은_프로필을_바꿀_수_없다() throws Exception {
        Member member = signedUp("설레는고양이284", SocialProvider.KAKAO, "member-test-kakao-id");
        member.withdraw(LocalDateTime.now(clock));

        mockMvc.perform(put("/members/me/profile").header(HttpHeaders.AUTHORIZATION, bearerFor(member.getId()))
                        .contentType(MediaType.APPLICATION_JSON).content(profileBody("부산가자", "char_momo")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    // ---- 탈퇴 ----
    // 이 테스트는 끝나면 되돌리므로 거래가 확정되지 않는다. 그래서 소셜 연결 끊기는 불리지 않는다(확정 뒤에만 부른다).
    // 소셜 쪽 흐름은 WithdrawalServiceTest에서 본다.

    @Test
    void 탈퇴하면_204이고_그_뒤로는_내_정보가_401() throws Exception {
        Member member = signedUp("설레는고양이284", SocialProvider.KAKAO, "member-test-kakao-id");
        String bearer = bearerFor(member.getId());

        mockMvc.perform(post("/members/me/withdrawal").header(HttpHeaders.AUTHORIZATION, bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"naverAccessToken\": null}"))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/members/me").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }
}
