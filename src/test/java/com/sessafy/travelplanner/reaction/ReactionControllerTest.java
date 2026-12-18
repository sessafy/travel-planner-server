package com.sessafy.travelplanner.reaction;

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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = {"swagger.username=test-user", "swagger.password=test-pass"})
@AutoConfigureMockMvc
@Transactional
class ReactionControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtProvider jwtProvider;
    @Autowired private MemberRepository memberRepository;
    @Autowired private RegionRepository regionRepository;
    @Autowired private TripRepository tripRepository;
    @Autowired private TripMemberRepository tripMemberRepository;
    @Autowired private CandidateRepository candidateRepository;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private Clock clock;

    private LocalDateTime now;
    private Member planner;
    private Member jiyoung;
    private Member chulsoo;
    private Trip trip;
    private Candidate cafe;
    private Candidate beach;

    @BeforeEach
    void setUp() {
        now = LocalDateTime.now(clock);
        LocalDate today = LocalDate.now(clock);
        planner = memberRepository.save(Member.join("반응테스트계획자", "char_momo", now));
        jiyoung = memberRepository.save(Member.join("반응테스트지영", "color_peach", now));
        chulsoo = memberRepository.save(Member.join("반응테스트철수", "color_sky", now));
        trip = tripRepository.save(Trip.plan("강릉", regionRepository.findById("51150").orElseThrow(),
                today.plusDays(5), today.plusDays(6), "REACT2", now));
        tripMemberRepository.save(TripMember.planner(trip, planner, now));
        tripMemberRepository.save(TripMember.companion(trip, jiyoung, now.plusMinutes(1)));
        tripMemberRepository.save(TripMember.companion(trip, chulsoo, now.plusMinutes(2)));
        cafe = candidateRepository.save(Candidate.suggest(trip, jiyoung, "안목 카페거리", null, null, now));
        beach = candidateRepository.save(Candidate.suggest(trip, planner, "경포해변", null, null, now.plusMinutes(1)));
    }

    private String bearer(Member member) {
        return "Bearer " + jwtProvider.createAccessToken(member.getId());
    }

    private String reactionUrl(Candidate candidate) {
        return "/trips/" + trip.getId() + "/candidates/" + candidate.getId() + "/reaction";
    }

    private ResultActions react(Member member, Candidate candidate, String type) throws Exception {
        return mockMvc.perform(put(reactionUrl(candidate)).header(HttpHeaders.AUTHORIZATION, bearer(member))
                .contentType(MediaType.APPLICATION_JSON).content("{\"type\": \"" + type + "\"}"));
    }

    private ResultActions getStatus(Member member) throws Exception {
        return mockMvc.perform(get("/trips/" + trip.getId() + "/reactions")
                .header(HttpHeaders.AUTHORIZATION, bearer(member)));
    }

    private int reactionRows() {
        return jdbc.queryForObject("select count(*) from reactions r join candidates c on c.id = r.candidate_id "
                + "where c.trip_id = ?", Integer.class, trip.getId());
    }

    // ---- 남기기·바꾸기·취소 ----

    @Test
    void 반응을_남기면_바뀐_후보_카드를_준다() throws Exception {
        react(jiyoung, cafe, "LIKE")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.candidateId").value(cafe.getId()))
                .andExpect(jsonPath("$.likeCount").value(1))
                .andExpect(jsonPath("$.dislikeCount").value(0))
                .andExpect(jsonPath("$.myReaction").value("LIKE"));
    }

    @Test
    void 다시_보내면_바꾸고_같은_값이면_그대로() throws Exception {
        react(jiyoung, cafe, "LIKE");
        react(jiyoung, cafe, "DISLIKE")
                .andExpect(jsonPath("$.likeCount").value(0))
                .andExpect(jsonPath("$.dislikeCount").value(1))
                .andExpect(jsonPath("$.myReaction").value("DISLIKE"));
        react(jiyoung, cafe, "DISLIKE")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dislikeCount").value(1));

        assertThat(reactionRows()).isEqualTo(1);
    }

    @Test
    void 취소하면_안_누른_상태로_돌아가고_없을_때_취소해도_된다() throws Exception {
        react(jiyoung, cafe, "LIKE");

        mockMvc.perform(delete(reactionUrl(cafe)).header(HttpHeaders.AUTHORIZATION, bearer(jiyoung)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.likeCount").value(0))
                .andExpect(jsonPath("$.myReaction").doesNotExist());
        mockMvc.perform(delete(reactionUrl(cafe)).header(HttpHeaders.AUTHORIZATION, bearer(jiyoung)))
                .andExpect(status().isOk());
    }

    @Test
    void 확정된_여행은_409_없는_후보는_404_멤버가_아니면_403() throws Exception {
        Member stranger = memberRepository.save(Member.join("반응테스트남", "color_sky", now));
        react(stranger, cafe, "LIKE")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_TRIP_MEMBER"));

        mockMvc.perform(put("/trips/" + trip.getId() + "/candidates/987654321/reaction")
                        .header(HttpHeaders.AUTHORIZATION, bearer(jiyoung))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"type\": \"LIKE\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CANDIDATE_NOT_FOUND"));

        ReflectionTestUtils.setField(trip, "status", TripStatus.CONFIRMED);
        react(jiyoung, cafe, "LIKE")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TRIP_CONFIRMED"));
    }

    @Test
    void 종류가_없거나_틀리면_400() throws Exception {
        react(jiyoung, cafe, "LOVE").andExpect(status().isBadRequest());
        mockMvc.perform(put(reactionUrl(cafe)).header(HttpHeaders.AUTHORIZATION, bearer(jiyoung))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    // ---- 후보 목록에 반영 ----

    @Test
    void 후보_목록에_반응_수와_내_반응이_보이고_반응_좋은_순으로_정렬된다() throws Exception {
        react(planner, beach, "LIKE");
        react(jiyoung, beach, "LIKE");
        react(chulsoo, cafe, "DISLIKE");

        mockMvc.perform(get("/trips/" + trip.getId() + "/candidates").param("sort", "REACTION")
                        .header(HttpHeaders.AUTHORIZATION, bearer(jiyoung)))
                .andExpect(jsonPath("$.candidates[0].candidateId").value(beach.getId()))
                .andExpect(jsonPath("$.candidates[0].likeCount").value(2))
                .andExpect(jsonPath("$.candidates[0].myReaction").value("LIKE"))
                .andExpect(jsonPath("$.candidates[1].candidateId").value(cafe.getId()))
                .andExpect(jsonPath("$.candidates[1].dislikeCount").value(1))
                .andExpect(jsonPath("$.candidates[1].myReaction").doesNotExist());
        mockMvc.perform(get("/trips/" + trip.getId() + "/candidates")
                        .header(HttpHeaders.AUTHORIZATION, bearer(jiyoung)))
                .andExpect(jsonPath("$.candidates[0].candidateId").value(cafe.getId()));
    }

    // ---- 반응 현황 ----

    @Test
    void 반응_현황은_멤버별_진행과_후보별_묶음을_준다() throws Exception {
        react(planner, cafe, "LIKE");
        react(planner, beach, "LIKE");
        react(jiyoung, cafe, "LIKE");
        react(jiyoung, beach, "DISLIKE");
        react(chulsoo, cafe, "LIKE");

        getStatus(chulsoo)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberCount").value(3))
                .andExpect(jsonPath("$.respondedMemberCount").value(2))
                .andExpect(jsonPath("$.members[0].memberId").value(planner.getId()))
                .andExpect(jsonPath("$.members[0].responded").value(true))
                .andExpect(jsonPath("$.members[2].memberId").value(chulsoo.getId()))
                .andExpect(jsonPath("$.members[2].reactedCount").value(1))
                .andExpect(jsonPath("$.members[2].responded").value(false))
                .andExpect(jsonPath("$.candidates[0].candidateId").value(cafe.getId()))
                .andExpect(jsonPath("$.candidates[0].group").value("ALL_LIKE"))
                .andExpect(jsonPath("$.candidates[0].reactions.length()").value(3))
                .andExpect(jsonPath("$.candidates[1].group").value("SPLIT"))
                .andExpect(jsonPath("$.candidates[1].likeCount").value(1))
                .andExpect(jsonPath("$.candidates[1].dislikeCount").value(1));
    }

    @Test
    void 후보가_새로_늘면_응답_완료가_풀린다() throws Exception {
        react(jiyoung, cafe, "LIKE");
        react(jiyoung, beach, "LIKE");
        getStatus(jiyoung).andExpect(jsonPath("$.members[1].responded").value(true));

        candidateRepository.save(Candidate.suggest(trip, planner, "중앙시장", null, null, now.plusMinutes(5)));

        getStatus(jiyoung).andExpect(jsonPath("$.members[1].responded").value(false));
    }

    @Test
    void 후보가_없으면_아무도_응답_완료가_아니다() throws Exception {
        jdbc.update("delete from candidates where trip_id = ?", trip.getId());

        getStatus(planner)
                .andExpect(jsonPath("$.respondedMemberCount").value(0))
                .andExpect(jsonPath("$.candidates.length()").value(0));
    }

    // ---- 나가기·탈퇴·후보 삭제 ----

    @Test
    void 나가면_그_여행의_내_반응만_지우고_내가_추가한_후보는_남는다() throws Exception {
        react(jiyoung, cafe, "LIKE");
        react(planner, cafe, "LIKE");

        mockMvc.perform(delete("/trips/" + trip.getId() + "/members/me").header(HttpHeaders.AUTHORIZATION, bearer(jiyoung)))
                .andExpect(status().isNoContent());

        assertThat(reactionRows()).isEqualTo(1);
        assertThat(candidateRepository.findById(cafe.getId())).isPresent();
    }

    @Test
    void 탈퇴하면_내_반응을_모두_지운다() throws Exception {
        react(chulsoo, cafe, "LIKE");
        react(chulsoo, beach, "DISLIKE");
        react(planner, cafe, "LIKE");

        mockMvc.perform(post("/members/me/withdrawal").header(HttpHeaders.AUTHORIZATION, bearer(chulsoo))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"naverAccessToken\": null}"))
                .andExpect(status().isNoContent());

        assertThat(reactionRows()).isEqualTo(1);
    }

    @Test
    void 후보를_지우면_그_후보의_반응도_지워진다() throws Exception {
        react(jiyoung, cafe, "LIKE");
        react(chulsoo, beach, "LIKE");

        mockMvc.perform(delete("/trips/" + trip.getId() + "/candidates/" + cafe.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(planner)))
                .andExpect(status().isNoContent());

        assertThat(reactionRows()).isEqualTo(1);
    }
}
