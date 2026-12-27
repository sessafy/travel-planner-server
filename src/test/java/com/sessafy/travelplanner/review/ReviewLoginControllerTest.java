package com.sessafy.travelplanner.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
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
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EntityManager entityManager;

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
    private List<Long> tripIds(String bearer) throws Exception {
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

        assertThat(tripIds(bearer)).hasSize(4); // 두 번 로그인해도 예시 여행은 한 벌
        Long tripId = tripIds(bearer).getFirst(); // 출발이 가장 빠른 강릉
        assertThat(getJson("/trips/" + tripId, bearer).get("members")).hasSize(4);
        assertThat(getJson("/trips/" + tripId + "/candidates", bearer).get("candidates")).hasSize(8);
        mockMvc.perform(post("/trips/" + tripId + "/confirmation").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    void 예시_여행마다_확정_상태와_내_역할이_다르다() throws Exception {
        String bearer = loginAndGetBearer();

        List<String> summaries = new ArrayList<>();
        for (Long tripId : tripIds(bearer)) {
            JsonNode trip = getJson("/trips/" + tripId, bearer);
            summaries.add(trip.get("title").asText() + " " + trip.get("status").asText() + " "
                    + trip.get("myRole").asText() + " " + trip.get("members").size());
        }

        assertThat(summaries).containsExactly("강릉 바다 여행 COLLECTING PLANNER 4", "제주 한 바퀴 CONFIRMED PLANNER 3",
                "부산 먹방 여행 COLLECTING COMPANION 4", "경주 역사 산책 COLLECTING PLANNER 2");
    }

    @Test
    void 탈퇴한_뒤에도_새_계정으로_다시_들어오고_예시_여행이_새로_생긴다() throws Exception {
        String before = loginAndGetBearer();
        Long oldMemberId = getJson("/members/me", before).findValue("memberId").asLong();
        List<Long> oldTripIds = tripIds(before);

        mockMvc.perform(post("/members/me/withdrawal").header(HttpHeaders.AUTHORIZATION, before)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isNoContent());
        String after = loginAndGetBearer();

        assertThat(getJson("/members/me", after).findValue("memberId").asLong()).isNotEqualTo(oldMemberId);
        assertThat(tripIds(after)).hasSize(4).doesNotContainAnyElementsOf(oldTripIds);
        // 옛 예시 여행은 정리돼서 남지 않는다
        for (Long oldTripId : oldTripIds) {
            mockMvc.perform(get("/trips/" + oldTripId).header(HttpHeaders.AUTHORIZATION, after))
                    .andExpect(status().isNotFound());
        }
    }

    // 개발 서버에 이미 있는 심사용 계정이 이 경우다: 동행자가 1명뿐이고 옛 예시 여행 하나만 있다.
    @Test
    void 남은_여행을_모두_없애면_다음_로그인_때_동행자를_채워_다시_만든다() throws Exception {
        String bearer = loginAndGetBearer();
        List<Long> oldTripIds = tripIds(bearer);
        for (Long tripId : oldTripIds) {
            boolean planner = getJson("/trips/" + tripId, bearer).get("myRole").asText().equals("PLANNER");
            mockMvc.perform(delete(planner ? "/trips/" + tripId : "/trips/" + tripId + "/members/me")
                    .header(HttpHeaders.AUTHORIZATION, bearer)).andExpect(status().isNoContent());
        }
        jdbc.update("update review_accounts set second_companion_id = null, third_companion_id = null where id = 1");
        entityManager.clear(); // JPA가 기억하던 옛 값을 비우고 방금 고친 값을 다시 읽게 한다

        assertThat(tripIds(loginAndGetBearer())).hasSize(4).doesNotContainAnyElementsOf(oldTripIds);
    }
}
