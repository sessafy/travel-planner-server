package com.sessafy.travelplanner.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = {"swagger.username=test-user", "swagger.password=test-pass", "review.build=12",
        "review.login-id=test-reviewer", "review.login-password=test-review-password"})
@AutoConfigureMockMvc
@Transactional
class ReviewLoginControllerTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired private MockMvc mockMvc;

    private ResultActions login(String password) throws Exception {
        return mockMvc.perform(post("/auth/review-login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"loginId\": \"test-reviewer\", \"password\": \"" + password + "\"}"));
    }

    private String loginAndGetBearer() throws Exception {
        return "Bearer " + json(login("test-review-password").andExpect(status().isOk())).get("accessToken").asText();
    }

    private JsonNode json(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private JsonNode getJson(String url, String bearer) throws Exception {
        return json(mockMvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, bearer)).andExpect(status().isOk()));
    }

    // 홈 응답이 배열이든 trips 칸이든 상관없이 여행 번호를 꺼낸다
    private java.util.List<Long> tripIds(String bearer) throws Exception {
        return getJson("/trips", bearer).findValues("tripId").stream().map(JsonNode::asLong).toList();
    }

    @Test
    void 비밀번호가_틀리면_401() throws Exception {
        login("wrong-password-123")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("REVIEW_LOGIN_FAILED"));
        login("").andExpect(status().isBadRequest());
    }

    @Test
    void 로그인하면_예시_여행을_보고_확정까지_할_수_있다() throws Exception {
        login("test-review-password")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.signupRequired").value(false))
                .andExpect(jsonPath("$.termsAgreementRequired").value(false))
                .andExpect(jsonPath("$.refreshToken").isNotEmpty());
        String bearer = loginAndGetBearer();

        assertThat(tripIds(bearer)).hasSize(1); // 두 번 로그인해도 예시 여행은 하나
        Long tripId = tripIds(bearer).getFirst();
        assertThat(getJson("/trips/" + tripId, bearer).get("members")).hasSize(2);
        assertThat(getJson("/trips/" + tripId + "/candidates", bearer).get("candidates")).hasSize(3);
        mockMvc.perform(post("/trips/" + tripId + "/confirmation").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    void 탈퇴한_뒤에도_새_계정으로_다시_들어오고_예시_여행이_새로_생긴다() throws Exception {
        String before = loginAndGetBearer();
        Long oldMemberId = getJson("/members/me", before).findValue("memberId").asLong();
        Long oldTripId = tripIds(before).getFirst();

        mockMvc.perform(post("/members/me/withdrawal").header(HttpHeaders.AUTHORIZATION, before)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isNoContent());
        String after = loginAndGetBearer();

        assertThat(getJson("/members/me", after).findValue("memberId").asLong()).isNotEqualTo(oldMemberId);
        assertThat(tripIds(after)).hasSize(1).doesNotContain(oldTripId);
        // 옛 예시 여행은 정리돼서 남지 않는다
        mockMvc.perform(get("/trips/" + oldTripId).header(HttpHeaders.AUTHORIZATION, after))
                .andExpect(status().isNotFound());
    }

    @Test
    void 예시_여행을_지우면_다음_로그인_때_다시_생긴다() throws Exception {
        String bearer = loginAndGetBearer();
        Long tripId = tripIds(bearer).getFirst();
        mockMvc.perform(delete("/trips/" + tripId).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isNoContent());

        assertThat(tripIds(loginAndGetBearer())).hasSize(1).doesNotContain(tripId);
    }
}
