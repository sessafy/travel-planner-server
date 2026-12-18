package com.sessafy.travelplanner.schedule;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sessafy.travelplanner.auth.infrastructure.jwt.JwtProvider;
import com.sessafy.travelplanner.candidate.domain.Candidate;
import com.sessafy.travelplanner.candidate.domain.CandidateRepository;
import com.sessafy.travelplanner.member.domain.Member;
import com.sessafy.travelplanner.member.domain.MemberRepository;
import com.sessafy.travelplanner.region.domain.RegionRepository;
import com.sessafy.travelplanner.trip.domain.Trip;
import com.sessafy.travelplanner.trip.domain.TripMember;
import com.sessafy.travelplanner.trip.domain.TripMemberRepository;
import com.sessafy.travelplanner.trip.domain.TripRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = {"swagger.username=test-user", "swagger.password=test-pass"})
@AutoConfigureMockMvc
@Transactional
class ScheduleControllerTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtProvider jwtProvider;
    @Autowired private MemberRepository memberRepository;
    @Autowired private RegionRepository regionRepository;
    @Autowired private TripRepository tripRepository;
    @Autowired private TripMemberRepository tripMemberRepository;
    @Autowired private CandidateRepository candidateRepository;
    @Autowired private Clock clock;

    private LocalDateTime now;
    private LocalDate start;
    private Member planner;
    private Member companion;
    private Trip trip;
    private Candidate cafe;
    private Candidate beach;
    private Candidate market;

    @BeforeEach
    void setUp() {
        now = LocalDateTime.now(clock);
        start = LocalDate.now(clock).plusDays(5);
        planner = memberRepository.save(Member.join("일정테스트계획자", "char_momo", now));
        companion = memberRepository.save(Member.join("일정테스트동행", "color_peach", now));
        trip = tripRepository.save(Trip.plan("강릉", regionRepository.findById("51150").orElseThrow(),
                start, start.plusDays(2), "SCHDT2", now));
        tripMemberRepository.save(TripMember.planner(trip, planner, now));
        tripMemberRepository.save(TripMember.companion(trip, companion, now));
        cafe = candidateRepository.save(Candidate.suggest(trip, companion, "안목 카페거리", "강원 강릉시 창해로", null, now));
        beach = candidateRepository.save(Candidate.suggest(trip, planner, "경포해변", null, null, now.plusMinutes(1)));
        market = candidateRepository.save(Candidate.suggest(trip, planner, "중앙시장", null, null, now.plusMinutes(2)));
    }

    // ---- 도우미 ----

    private String bearer(Member member) {
        return "Bearer " + jwtProvider.createAccessToken(member.getId());
    }

    private String base() {
        return "/trips/" + trip.getId();
    }

    private ResultActions add(Member member, int day, Candidate... candidates) throws Exception {
        String ids = String.join(", ", java.util.Arrays.stream(candidates).map(c -> c.getId().toString()).toList());
        return mockMvc.perform(post(base() + "/schedule/days/" + day + "/items")
                .header(HttpHeaders.AUTHORIZATION, bearer(member))
                .contentType(MediaType.APPLICATION_JSON).content("{\"candidateIds\": [" + ids + "]}"));
    }

    private List<Long> itemIds(ResultActions result) throws Exception {
        JsonNode items = objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).get("items");
        return java.util.stream.StreamSupport.stream(items.spliterator(), false)
                .map(item -> item.get("scheduleItemId").asLong())
                .toList();
    }

    private ResultActions reorder(int day, List<Long> ids) throws Exception {
        return mockMvc.perform(put(base() + "/schedule/days/" + day + "/order")
                .header(HttpHeaders.AUTHORIZATION, bearer(planner))
                .contentType(MediaType.APPLICATION_JSON).content("{\"scheduleItemIds\": " + ids + "}"));
    }

    private ResultActions confirm(Member member) throws Exception {
        return mockMvc.perform(post(base() + "/confirmation").header(HttpHeaders.AUTHORIZATION, bearer(member)));
    }

    // ---- 보기 ----

    @Test
    void 일정은_DAY_1부터_마지막_날까지_빈_날도_준다() throws Exception {
        add(planner, 2, market);

        mockMvc.perform(get(base() + "/schedule").header(HttpHeaders.AUTHORIZATION, bearer(companion)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days.length()").value(3))
                .andExpect(jsonPath("$.days[0].day").value(1))
                .andExpect(jsonPath("$.days[0].date").value(start.toString()))
                .andExpect(jsonPath("$.days[0].items.length()").value(0))
                .andExpect(jsonPath("$.days[1].items[0].candidateId").value(market.getId()))
                .andExpect(jsonPath("$.days[1].items[0].name").value("중앙시장"));
    }

    // ---- 넣기 ----

    @Test
    void 넣으면_그날_맨_뒤에_보낸_순서대로_붙고_같은_후보도_막지_않는다() throws Exception {
        add(planner, 1, cafe);
        add(planner, 1, beach, cafe)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.day").value(1))
                .andExpect(jsonPath("$.items.length()").value(3))
                .andExpect(jsonPath("$.items[0].candidateId").value(cafe.getId()))
                .andExpect(jsonPath("$.items[1].candidateId").value(beach.getId()))
                .andExpect(jsonPath("$.items[2].candidateId").value(cafe.getId()))
                .andExpect(jsonPath("$.items[2].address").value("강원 강릉시 창해로"));
    }

    @Test
    void 기간_밖_DAY는_400_남의_후보는_404_동행자는_403() throws Exception {
        add(planner, 4, cafe)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_SCHEDULE_DAY"));
        add(planner, 0, cafe).andExpect(status().isBadRequest());
        mockMvc.perform(post(base() + "/schedule/days/1/items").header(HttpHeaders.AUTHORIZATION, bearer(planner))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"candidateIds\": [987654321]}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CANDIDATE_NOT_FOUND"));
        add(companion, 1, cafe)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_TRIP_PLANNER"));
    }

    // ---- 순서 바꾸기 ----

    @Test
    void 순서를_통째로_보내면_그대로_바뀐다() throws Exception {
        List<Long> ids = itemIds(add(planner, 1, cafe, beach, market));

        reorder(1, List.of(ids.get(2), ids.get(0), ids.get(1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].candidateId").value(market.getId()))
                .andExpect(jsonPath("$.items[1].candidateId").value(cafe.getId()))
                .andExpect(jsonPath("$.items[2].candidateId").value(beach.getId()));
    }

    @Test
    void 보낸_목록이_그날_일정과_다르면_400() throws Exception {
        List<Long> ids = itemIds(add(planner, 1, cafe, beach));
        Long otherDay = itemIds(add(planner, 2, market)).getFirst();

        reorder(1, List.of(ids.get(0))).andExpect(jsonPath("$.code").value("SCHEDULE_ORDER_MISMATCH"));
        reorder(1, List.of(ids.get(0), ids.get(0))).andExpect(status().isBadRequest());
        reorder(1, List.of(ids.get(0), otherDay)).andExpect(status().isBadRequest());
    }

    // ---- 빼기 ----

    @Test
    void 빼면_후보는_남고_뒤_순서가_당겨진다() throws Exception {
        List<Long> ids = itemIds(add(planner, 1, cafe, beach, market));

        mockMvc.perform(delete(base() + "/schedule/items/" + ids.get(0)).header(HttpHeaders.AUTHORIZATION, bearer(planner)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get(base() + "/schedule").header(HttpHeaders.AUTHORIZATION, bearer(planner)))
                .andExpect(jsonPath("$.days[0].items.length()").value(2))
                .andExpect(jsonPath("$.days[0].items[0].candidateId").value(beach.getId()));
        // 당겨진 순서가 1, 2인지는 다음 넣기가 3번째로 붙는지로 확인한다
        add(planner, 1, cafe).andExpect(jsonPath("$.items[2].candidateId").value(cafe.getId()));
        mockMvc.perform(get(base() + "/candidates").header(HttpHeaders.AUTHORIZATION, bearer(planner)))
                .andExpect(jsonPath("$.candidates.length()").value(3));
        mockMvc.perform(delete(base() + "/schedule/items/987654321").header(HttpHeaders.AUTHORIZATION, bearer(planner)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SCHEDULE_ITEM_NOT_FOUND"));
    }

    @Test
    void 후보를_지우면_일정에서도_빠지고_순서가_당겨진다() throws Exception {
        add(planner, 1, cafe, beach, market);

        mockMvc.perform(delete(base() + "/candidates/" + beach.getId()).header(HttpHeaders.AUTHORIZATION, bearer(planner)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get(base() + "/schedule").header(HttpHeaders.AUTHORIZATION, bearer(planner)))
                .andExpect(jsonPath("$.days[0].items.length()").value(2))
                .andExpect(jsonPath("$.days[0].items[1].candidateId").value(market.getId()));
        reorder(1, List.of()).andExpect(status().isBadRequest()); // 빈 목록은 입력 검사에서 막힌다
    }

    // ---- 후보 카드의 scheduledDays ----

    @Test
    void 후보_카드에_들어_있는_DAY가_작은_순으로_보인다() throws Exception {
        add(planner, 3, cafe);
        add(planner, 1, cafe, cafe);

        mockMvc.perform(get(base() + "/candidates").header(HttpHeaders.AUTHORIZATION, bearer(companion)))
                .andExpect(jsonPath("$.candidates[0].scheduledDays.length()").value(2))
                .andExpect(jsonPath("$.candidates[0].scheduledDays[0]").value(1))
                .andExpect(jsonPath("$.candidates[0].scheduledDays[1]").value(3))
                .andExpect(jsonPath("$.candidates[1].scheduledDays.length()").value(0));
    }

    // ---- 확정 ----

    @Test
    void 확정하면_잠기고_일정에_없는_후보는_숨긴다() throws Exception {
        add(planner, 1, cafe);

        confirm(planner)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        mockMvc.perform(get(base() + "/candidates").header(HttpHeaders.AUTHORIZATION, bearer(companion)))
                .andExpect(jsonPath("$.candidates.length()").value(1))
                .andExpect(jsonPath("$.candidates[0].candidateId").value(cafe.getId()))
                .andExpect(jsonPath("$.hiddenCandidateCount").value(2));
        mockMvc.perform(get(base() + "/reactions").header(HttpHeaders.AUTHORIZATION, bearer(companion)))
                .andExpect(jsonPath("$.candidates.length()").value(1))
                .andExpect(jsonPath("$.candidates[0].scheduledDays[0]").value(1));
        mockMvc.perform(get("/invitations/SCHDT2")).andExpect(jsonPath("$.candidateCount").value(1));

        // 잠김: 후보 추가, 반응, 일정 넣기, 여행 수정이 모두 409
        mockMvc.perform(post(base() + "/candidates").header(HttpHeaders.AUTHORIZATION, bearer(companion))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\": \"새 후보\"}"))
                .andExpect(jsonPath("$.code").value("TRIP_CONFIRMED"));
        mockMvc.perform(put(base() + "/candidates/" + cafe.getId() + "/reaction")
                        .header(HttpHeaders.AUTHORIZATION, bearer(companion))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"type\": \"LIKE\"}"))
                .andExpect(jsonPath("$.code").value("TRIP_CONFIRMED"));
        add(planner, 1, beach).andExpect(jsonPath("$.code").value("TRIP_CONFIRMED"));
        mockMvc.perform(put(base()).header(HttpHeaders.AUTHORIZATION, bearer(planner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"바꿈\", \"startDate\": \"" + start + "\", \"endDate\": \"" + start + "\"}"))
                .andExpect(jsonPath("$.code").value("TRIP_CONFIRMED"));
        confirm(planner).andExpect(jsonPath("$.code").value("TRIP_CONFIRMED"));
    }

    @Test
    void 확정을_취소하면_숨긴_후보가_다시_보이고_고칠_수_있다() throws Exception {
        add(planner, 1, cafe);
        confirm(planner);

        mockMvc.perform(delete(base() + "/confirmation").header(HttpHeaders.AUTHORIZATION, bearer(planner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COLLECTING"));

        mockMvc.perform(get(base() + "/candidates").header(HttpHeaders.AUTHORIZATION, bearer(companion)))
                .andExpect(jsonPath("$.candidates.length()").value(3))
                .andExpect(jsonPath("$.hiddenCandidateCount").value(0));
        add(planner, 1, beach).andExpect(status().isOk());
        mockMvc.perform(delete(base() + "/confirmation").header(HttpHeaders.AUTHORIZATION, bearer(planner)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TRIP_NOT_CONFIRMED"));
    }

    @Test
    void 일정이_비었거나_혼자면_확정할_수_없고_동행자는_확정할_수_없다() throws Exception {
        confirm(planner)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SCHEDULE_EMPTY"));
        add(planner, 1, cafe);
        confirm(companion)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_TRIP_PLANNER"));

        mockMvc.perform(delete(base() + "/members/me").header(HttpHeaders.AUTHORIZATION, bearer(companion)))
                .andExpect(status().isNoContent());
        confirm(planner)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("NOT_ENOUGH_MEMBERS"));
    }

    // ---- 여행 기간 줄이기 ----

    @Test
    void 기간을_줄이면_범위_밖_DAY의_일정이_지워지고_후보는_남는다() throws Exception {
        add(planner, 1, cafe);
        add(planner, 3, beach);

        mockMvc.perform(put(base()).header(HttpHeaders.AUTHORIZATION, bearer(planner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": null, \"startDate\": \"" + start + "\", \"endDate\": \""
                                + start.plusDays(1) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("강원 강릉 1박 2일"));

        mockMvc.perform(get(base() + "/schedule").header(HttpHeaders.AUTHORIZATION, bearer(planner)))
                .andExpect(jsonPath("$.days.length()").value(2))
                .andExpect(jsonPath("$.days[0].items.length()").value(1))
                .andExpect(jsonPath("$.days[1].items.length()").value(0));
        mockMvc.perform(get(base() + "/candidates").header(HttpHeaders.AUTHORIZATION, bearer(planner)))
                .andExpect(jsonPath("$.candidates.length()").value(3));
    }
}
