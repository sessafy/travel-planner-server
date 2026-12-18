package com.sessafy.travelplanner.auth.infrastructure.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sessafy.travelplanner.auth.application.RefreshTokenService;
import com.sessafy.travelplanner.auth.infrastructure.jwt.JwtProperties;
import com.sessafy.travelplanner.auth.infrastructure.jwt.JwtProvider;
import com.sessafy.travelplanner.member.domain.Member;
import com.sessafy.travelplanner.member.domain.MemberRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

// 진짜 서버처럼 검문소(Spring Security)를 모두 켜고, 가짜 요청을 보내 본다.
// @Transactional: 테스트에서 저장한 회원·refresh token은 끝나면 되돌린다.
@SpringBootTest(properties = {"swagger.username=test-user", "swagger.password=test-pass"})
@AutoConfigureMockMvc
@Transactional
class SecurityTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtProvider jwtProvider;
    @Autowired private JwtProperties jwtProperties;
    @Autowired private RefreshTokenService refreshTokenService;
    @Autowired private MemberRepository memberRepository;
    @Autowired private Clock clock;

    private static String bearer(String accessToken) {
        return "Bearer " + accessToken;
    }

    @Test
    void 출입증_없이_쓰는_주소는_그냥_열린다() throws Exception {
        mockMvc.perform(get("/regions")).andExpect(status().isOk());
        mockMvc.perform(get("/terms"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3)); // V2 파일이 넣은 진짜 약관
    }

    @Test
    void 출입증이_필요한_주소에_없이_오면_401_INVALID_TOKEN() throws Exception {
        mockMvc.perform(get("/trips"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    @Test
    void 진짜_출입증이면_통과한다() throws Exception {
        // /trips는 진짜 회원인지도 확인하므로 회원을 먼저 저장한다.
        Member member = memberRepository.save(Member.join("보안테스트회원", "color_peach", LocalDateTime.now(clock)));

        mockMvc.perform(get("/trips").header(HttpHeaders.AUTHORIZATION, bearer(jwtProvider.createAccessToken(member.getId()))))
                .andExpect(status().isOk());
    }

    @Test
    void 만료된_출입증이면_401_TOKEN_EXPIRED() throws Exception {
        // 같은 비밀 키로 1시간 전에 만든 출입증(30분짜리라 이미 만료).
        Clock anHourAgo = Clock.offset(clock, Duration.ofHours(-1));
        String expired = new JwtProvider(jwtProperties, anHourAgo).createAccessToken(7L);

        mockMvc.perform(get("/trips").header(HttpHeaders.AUTHORIZATION, bearer(expired)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("TOKEN_EXPIRED"));
    }

    @Test
    void 다른_비밀_키로_만든_가짜_출입증이면_401_INVALID_TOKEN() throws Exception {
        String otherSecret = Base64.getEncoder().encodeToString("someone-else-secret-key-32-bytes".getBytes());
        String forged = new JwtProvider(new JwtProperties(otherSecret, Duration.ofMinutes(30), Duration.ofDays(30)),
                clock).createAccessToken(7L);

        mockMvc.perform(get("/trips").header(HttpHeaders.AUTHORIZATION, bearer(forged)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    @Test
    void 재발급하면_새_토큰을_주고_옛_refresh_token은_다시_못_쓴다() throws Exception {
        Member member = memberRepository.save(Member.join("설레는고양이284", "color_lavender", LocalDateTime.now(clock)));
        String refreshToken = refreshTokenService.issue(member.getId());
        String body = "{\"refreshToken\":\"" + refreshToken + "\"}";

        mockMvc.perform(post("/auth/refresh").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty());

        mockMvc.perform(post("/auth/refresh").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    @Test
    void 로그아웃은_출입증이_있어야_하고_refresh_token을_지운다() throws Exception {
        Member member = memberRepository.save(Member.join("설레는고양이284", "color_lavender", LocalDateTime.now(clock)));
        String refreshToken = refreshTokenService.issue(member.getId());
        String body = "{\"refreshToken\":\"" + refreshToken + "\"}";

        mockMvc.perform(post("/auth/logout").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/auth/logout").contentType(MediaType.APPLICATION_JSON).content(body)
                        .header(HttpHeaders.AUTHORIZATION, bearer(jwtProvider.createAccessToken(member.getId()))))
                .andExpect(status().isNoContent());

        // 로그아웃한 refresh token으로는 재발급이 안 된다.
        mockMvc.perform(post("/auth/refresh").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void Swagger는_아이디_비밀번호가_있어야_열린다() throws Exception {
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isUnauthorized());

        String wrong = Base64.getEncoder().encodeToString("test-user:wrong".getBytes());
        mockMvc.perform(get("/v3/api-docs").header(HttpHeaders.AUTHORIZATION, "Basic " + wrong))
                .andExpect(status().isUnauthorized());

        String right = Base64.getEncoder().encodeToString("test-user:test-pass".getBytes());
        mockMvc.perform(get("/v3/api-docs").header(HttpHeaders.AUTHORIZATION, "Basic " + right))
                .andExpect(status().isOk());
    }
}
