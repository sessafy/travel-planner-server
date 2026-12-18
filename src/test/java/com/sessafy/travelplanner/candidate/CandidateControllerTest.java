package com.sessafy.travelplanner.candidate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import com.sessafy.travelplanner.trip.domain.TripStatus;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = {"swagger.username=test-user", "swagger.password=test-pass"})
@AutoConfigureMockMvc
@Transactional
class CandidateControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtProvider jwtProvider;
    @Autowired private MemberRepository memberRepository;
    @Autowired private RegionRepository regionRepository;
    @Autowired private TripRepository tripRepository;
    @Autowired private TripMemberRepository tripMemberRepository;
    @Autowired private CandidateRepository candidateRepository;
    @Autowired private Clock clock;

    private LocalDateTime now;
    private Member planner;
    private Member companion;
    private Member stranger;
    private Trip trip;

    @BeforeEach
    void setUp() {
        now = LocalDateTime.now(clock);
        LocalDate today = LocalDate.now(clock);
        planner = memberRepository.save(Member.join("후보테스트계획자", "char_momo", now));
        companion = memberRepository.save(Member.join("후보테스트동행", "color_peach", now));
        stranger = memberRepository.save(Member.join("후보테스트남", "color_sky", now));
        trip = tripRepository.save(Trip.plan("강릉", regionRepository.findById("51150").orElseThrow(),
                today.plusDays(5), today.plusDays(6), "CANDT2", now));
        tripMemberRepository.save(TripMember.planner(trip, planner, now));
        tripMemberRepository.save(TripMember.companion(trip, companion, now));
    }

    private String bearer(Member member) {
        return "Bearer " + jwtProvider.createAccessToken(member.getId());
    }

    private String url() {
        return "/trips/" + trip.getId() + "/candidates";
    }

    private static String body(String name, String address, String memo) {
        return """
                {"name": %s, "address": %s, "memo": %s}
                """.formatted(json(name), json(address), json(memo));
    }

    private static String json(String value) {
        return value == null ? "null" : "\"" + value + "\"";
    }

    private ResultActions create(Member member, String body) throws Exception {
        return mockMvc.perform(post(url()).header(HttpHeaders.AUTHORIZATION, bearer(member))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private Candidate saved(Member suggester, String name, LocalDateTime at) {
        return candidateRepository.save(Candidate.suggest(trip, suggester, name, null, null, at));
    }

    // ---- 추가 ----

    @Test
    void 동행자도_추가할_수_있고_추가한_사람이_남는다() throws Exception {
        create(companion, body(" 강릉 중앙시장 ", "강원 강릉시 금성로", "  "))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("강릉 중앙시장"))
                .andExpect(jsonPath("$.address").value("강원 강릉시 금성로"))
                .andExpect(jsonPath("$.memo").doesNotExist())
                .andExpect(jsonPath("$.suggester.memberId").value(companion.getId()))
                .andExpect(jsonPath("$.suggester.nickname").value("후보테스트동행"))
                .andExpect(jsonPath("$.scheduledDays.length()").value(0))
                .andExpect(jsonPath("$.likeCount").value(0));
    }

    @Test
    void 장소명이_없거나_글자_수를_넘으면_400() throws Exception {
        create(planner, body("  ", null, null)).andExpect(status().isBadRequest());
        create(planner, body("가".repeat(31), null, null)).andExpect(status().isBadRequest());
        create(planner, body("경포", "가".repeat(61), null)).andExpect(status().isBadRequest());
        create(planner, body("경포", null, "가".repeat(101)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void 같은_이름도_막지_않는다() throws Exception {
        create(planner, body("경포해변", null, null)).andExpect(status().isCreated());
        create(planner, body("경포 해변!", null, null)).andExpect(status().isCreated());
    }

    @Test
    void 확정된_여행에는_추가할_수_없다() throws Exception {
        ReflectionTestUtils.setField(trip, "status", TripStatus.CONFIRMED);

        create(planner, body("경포", null, null))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TRIP_CONFIRMED"));
    }

    @Test
    void 멤버가_아니면_403() throws Exception {
        create(stranger, body("경포", null, null))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_TRIP_MEMBER"));
        mockMvc.perform(get(url()).header(HttpHeaders.AUTHORIZATION, bearer(stranger)))
                .andExpect(status().isForbidden());
    }

    // ---- 목록 ----

    @Test
    void 목록은_추가한_순서() throws Exception {
        Candidate second = saved(planner, "두 번째", now.plusMinutes(2));
        Candidate first = saved(companion, "첫 번째", now.plusMinutes(1));

        mockMvc.perform(get(url()).header(HttpHeaders.AUTHORIZATION, bearer(companion)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.candidates.length()").value(2))
                .andExpect(jsonPath("$.candidates[0].candidateId").value(first.getId()))
                .andExpect(jsonPath("$.candidates[1].candidateId").value(second.getId()))
                .andExpect(jsonPath("$.hiddenCandidateCount").value(0));
        mockMvc.perform(get(url()).param("sort", "REACTION").header(HttpHeaders.AUTHORIZATION, bearer(companion)))
                .andExpect(status().isOk());
    }

    @Test
    void 추가한_사람이_탈퇴했으면_suggester는_null() throws Exception {
        saved(companion, "경포", now);
        companion.withdraw(now);

        mockMvc.perform(get(url()).header(HttpHeaders.AUTHORIZATION, bearer(planner)))
                .andExpect(jsonPath("$.candidates[0].name").value("경포"))
                .andExpect(jsonPath("$.candidates[0].suggester").doesNotExist());
    }

    // ---- 수정·삭제 ----

    @Test
    void 계획자는_수정할_수_있고_추가한_사람은_그대로() throws Exception {
        Candidate candidate = saved(companion, "경포", now);

        mockMvc.perform(put(url() + "/" + candidate.getId()).header(HttpHeaders.AUTHORIZATION, bearer(planner))
                        .contentType(MediaType.APPLICATION_JSON).content(body("경포해변", "강원 강릉시 강문동", "일출")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("경포해변"))
                .andExpect(jsonPath("$.memo").value("일출"))
                .andExpect(jsonPath("$.suggester.memberId").value(companion.getId()));
    }

    @Test
    void 동행자는_수정_삭제할_수_없다() throws Exception {
        Candidate candidate = saved(companion, "경포", now);

        mockMvc.perform(put(url() + "/" + candidate.getId()).header(HttpHeaders.AUTHORIZATION, bearer(companion))
                        .contentType(MediaType.APPLICATION_JSON).content(body("바꿈", null, null)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_TRIP_PLANNER"));
        mockMvc.perform(delete(url() + "/" + candidate.getId()).header(HttpHeaders.AUTHORIZATION, bearer(companion)))
                .andExpect(status().isForbidden());
    }

    @Test
    void 계획자는_삭제할_수_있다() throws Exception {
        Candidate candidate = saved(companion, "경포", now);

        mockMvc.perform(delete(url() + "/" + candidate.getId()).header(HttpHeaders.AUTHORIZATION, bearer(planner)))
                .andExpect(status().isNoContent());

        assertThat(candidateRepository.findById(candidate.getId())).isEmpty();
    }

    @Test
    void 다른_여행의_후보나_없는_후보는_404() throws Exception {
        Trip other = tripRepository.save(Trip.plan("다른", regionRepository.findById("11000").orElseThrow(),
                trip.getStartDate(), trip.getEndDate(), "CANDT3", now));
        Candidate elsewhere = candidateRepository.save(Candidate.suggest(other, stranger, "남의 후보", null, null, now));

        mockMvc.perform(delete(url() + "/" + elsewhere.getId()).header(HttpHeaders.AUTHORIZATION, bearer(planner)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CANDIDATE_NOT_FOUND"));
        mockMvc.perform(delete(url() + "/987654321").header(HttpHeaders.AUTHORIZATION, bearer(planner)))
                .andExpect(status().isNotFound());
    }

    // ---- 다른 기능과 이어지는 곳 ----

    @Test
    void 초대_미리보기의_후보_수가_진짜_값() throws Exception {
        saved(planner, "경포", now);
        saved(companion, "중앙시장", now);

        mockMvc.perform(get("/invitations/CANDT2")).andExpect(jsonPath("$.candidateCount").value(2));
    }

    @Test
    void 동행자가_탈퇴하면_후보는_남고_추가한_사람만_비운다() throws Exception {
        Candidate candidate = saved(companion, "경포", now);

        mockMvc.perform(post("/members/me/withdrawal").header(HttpHeaders.AUTHORIZATION, bearer(companion))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"naverAccessToken\": null}"))
                .andExpect(status().isNoContent());

        Candidate after = candidateRepository.findById(candidate.getId()).orElseThrow();
        assertThat(after.getSuggester()).isNull();
    }

    @Test
    void 여행을_지우면_후보도_지워진다() throws Exception {
        Candidate candidate = saved(companion, "경포", now);

        mockMvc.perform(delete("/trips/" + trip.getId()).header(HttpHeaders.AUTHORIZATION, bearer(planner)))
                .andExpect(status().isNoContent());

        assertThat(candidateRepository.findById(candidate.getId())).isEmpty();
    }
}
