package com.sessafy.travelplanner.trip.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sessafy.travelplanner.auth.infrastructure.jwt.JwtProvider;
import com.sessafy.travelplanner.member.domain.Member;
import com.sessafy.travelplanner.member.domain.MemberRepository;
import com.sessafy.travelplanner.region.domain.RegionRepository;
import com.sessafy.travelplanner.trip.domain.DeletedTripCodeRepository;
import com.sessafy.travelplanner.trip.domain.Trip;
import com.sessafy.travelplanner.trip.domain.TripMember;
import com.sessafy.travelplanner.trip.domain.TripMemberRepository;
import com.sessafy.travelplanner.trip.domain.TripRepository;
import com.sessafy.travelplanner.trip.domain.TripRole;
import jakarta.persistence.EntityManager;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

// 출입증 검사부터 DB까지 모두 거친다. 끝나면 되돌린다(탈퇴의 소셜 끊기도 확정 뒤에만 불려서 여기서는 안 불린다).
@SpringBootTest(properties = {"swagger.username=test-user", "swagger.password=test-pass"})
@AutoConfigureMockMvc
@Transactional
class TripControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtProvider jwtProvider;
    @Autowired private MemberRepository memberRepository;
    @Autowired private RegionRepository regionRepository;
    @Autowired private TripRepository tripRepository;
    @Autowired private TripMemberRepository tripMemberRepository;
    @Autowired private DeletedTripCodeRepository deletedTripCodeRepository;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EntityManager entityManager;
    @Autowired private Clock clock;

    private LocalDate today;
    private LocalDateTime now;
    private Member minsu;
    private Member jiyoung;
    private Member stranger;

    @BeforeEach
    void setUp() {
        today = LocalDate.now(clock);
        now = LocalDateTime.now(clock);
        minsu = memberRepository.save(Member.join("여행테스트민수", "color_peach", now));
        jiyoung = memberRepository.save(Member.join("여행테스트지영", "char_momo", now));
        stranger = memberRepository.save(Member.join("여행테스트남", "color_sky", now));
    }

    // ---- 도우미 ----

    private String bearer(Member member) {
        return "Bearer " + jwtProvider.createAccessToken(member.getId());
    }

    private ResultActions createTrip(Member member, String body) throws Exception {
        return mockMvc.perform(post("/trips").header(HttpHeaders.AUTHORIZATION, bearer(member))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static String tripBody(String title, String regionCode, LocalDate start, LocalDate end) {
        String titleJson = title == null ? "null" : "\"" + title + "\"";
        return """
                {"title": %s, "regionCode": "%s", "startDate": "%s", "endDate": "%s"}
                """.formatted(titleJson, regionCode, start, end);
    }

    // API를 거치지 않고 바로 저장한다(지난 날짜의 여행처럼 API로는 못 만드는 경우에 쓴다).
    private Trip savedTrip(Member planner, String title, LocalDate start, LocalDate end, String code) {
        Trip trip = tripRepository.save(Trip.plan(title, regionRepository.findById("51150").orElseThrow(),
                start, end, code, now));
        tripMemberRepository.save(TripMember.planner(trip, planner, now));
        return trip;
    }

    private void join(Trip trip, Member member, LocalDateTime joinedAt) {
        tripMemberRepository.save(TripMember.companion(trip, member, joinedAt));
    }

    // ---- 만들기 ----

    @Test
    void 이름을_비우면_자동_이름으로_만들고_만든_사람이_계획자() throws Exception {
        createTrip(minsu, tripBody(null, "51150", today.plusDays(10), today.plusDays(12)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("강원 강릉 2박 3일"))
                .andExpect(jsonPath("$.region.code").value("51150"))
                .andExpect(jsonPath("$.region.fullName").value("강원 강릉"))
                .andExpect(jsonPath("$.status").value("COLLECTING"))
                .andExpect(jsonPath("$.myRole").value("PLANNER"))
                .andExpect(jsonPath("$.inviteCode").value(matchesPattern("[A-Z2-9]{6}")))
                .andExpect(jsonPath("$.maxMemberCount").value(4))
                .andExpect(jsonPath("$.members.length()").value(1))
                .andExpect(jsonPath("$.members[0].memberId").value(minsu.getId()))
                .andExpect(jsonPath("$.members[0].role").value("PLANNER"));
    }

    @Test
    void 이름을_넣으면_앞뒤_공백만_지우고_그대로() throws Exception {
        createTrip(minsu, tripBody("  강릉 바다 여행 ", "51150", today, today))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("강릉 바다 여행"));
    }

    @Test
    void 없는_지역이면_400_REGION_NOT_FOUND() throws Exception {
        createTrip(minsu, tripBody(null, "99999", today, today))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("REGION_NOT_FOUND"));
    }

    @Test
    void 지난_날짜나_99일_넘는_기간이면_400_INVALID_TRIP_PERIOD() throws Exception {
        createTrip(minsu, tripBody(null, "51150", today.minusDays(1), today))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TRIP_PERIOD"));
        createTrip(minsu, tripBody(null, "51150", today, today.plusDays(99)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TRIP_PERIOD"));
    }

    @Test
    void 이름이_15자를_넘으면_400_BAD_REQUEST() throws Exception {
        createTrip(minsu, tripBody("열여섯글자가넘는아주긴여행이름이에요", "51150", today, today))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void 탈퇴한_회원은_여행을_만들_수_없다() throws Exception {
        minsu.withdraw(now);

        createTrip(minsu, tripBody(null, "51150", today, today))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    // ---- 홈 목록 ----

    @Test
    void 내_여행은_끝나지_않은_여행이_출발일_순으로_먼저_끝난_여행은_맨_뒤() throws Exception {
        Trip later = savedTrip(minsu, "나중 여행", today.plusDays(30), today.plusDays(31), "TSTAA2");
        Trip ended = savedTrip(minsu, "끝난 여행", today.minusDays(10), today.minusDays(9), "TSTAA3");
        Trip sooner = savedTrip(jiyoung, "지영이 여행", today.plusDays(5), today.plusDays(6), "TSTAA4");
        join(sooner, minsu, now);
        savedTrip(stranger, "남의 여행", today.plusDays(1), today.plusDays(2), "TSTAA5");

        mockMvc.perform(get("/trips").header(HttpHeaders.AUTHORIZATION, bearer(minsu)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trips.length()").value(3))
                .andExpect(jsonPath("$.trips[0].tripId").value(sooner.getId()))
                .andExpect(jsonPath("$.trips[0].memberCount").value(2))
                .andExpect(jsonPath("$.trips[0].maxMemberCount").value(4))
                .andExpect(jsonPath("$.trips[0].ended").value(false))
                .andExpect(jsonPath("$.trips[1].tripId").value(later.getId()))
                .andExpect(jsonPath("$.trips[1].memberCount").value(1))
                .andExpect(jsonPath("$.trips[2].tripId").value(ended.getId()))
                .andExpect(jsonPath("$.trips[2].ended").value(true));
    }

    @Test
    void 여행이_없으면_빈_목록() throws Exception {
        mockMvc.perform(get("/trips").header(HttpHeaders.AUTHORIZATION, bearer(minsu)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trips.length()").value(0));
    }

    // ---- 상세 ----

    @Test
    void 상세는_계획자가_맨_앞이고_나머지는_참여한_순서() throws Exception {
        Trip trip = savedTrip(jiyoung, "강릉", today.plusDays(5), today.plusDays(6), "TSTAB2");
        join(trip, stranger, now.plusMinutes(2));
        join(trip, minsu, now.plusMinutes(1));

        mockMvc.perform(get("/trips/" + trip.getId()).header(HttpHeaders.AUTHORIZATION, bearer(minsu)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myRole").value("COMPANION"))
                .andExpect(jsonPath("$.members[0].memberId").value(jiyoung.getId()))
                .andExpect(jsonPath("$.members[1].memberId").value(minsu.getId()))
                .andExpect(jsonPath("$.members[2].memberId").value(stranger.getId()))
                .andExpect(jsonPath("$.members[1].profile.icon").value("color_peach"));
    }

    @Test
    void 멤버가_아니면_403_없으면_404() throws Exception {
        Trip trip = savedTrip(jiyoung, "강릉", today.plusDays(5), today.plusDays(6), "TSTAB3");

        mockMvc.perform(get("/trips/" + trip.getId()).header(HttpHeaders.AUTHORIZATION, bearer(minsu)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_TRIP_MEMBER"));
        mockMvc.perform(get("/trips/987654321").header(HttpHeaders.AUTHORIZATION, bearer(minsu)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TRIP_NOT_FOUND"));
    }

    // ---- 수정 ----

    private ResultActions updateTrip(Member member, Trip trip, String body) throws Exception {
        return mockMvc.perform(put("/trips/" + trip.getId()).header(HttpHeaders.AUTHORIZATION, bearer(member))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void 계획자는_이름과_날짜를_바꾸고_이름을_비우면_새_날짜로_자동_이름() throws Exception {
        Trip trip = savedTrip(minsu, "옛 이름", today.plusDays(5), today.plusDays(6), "TSTAC2");

        updateTrip(minsu, trip, tripBody(null, "51150", today.plusDays(7), today.plusDays(10)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("강원 강릉 3박 4일"))
                .andExpect(jsonPath("$.startDate").value(today.plusDays(7).toString()))
                .andExpect(jsonPath("$.endDate").value(today.plusDays(10).toString()));
    }

    @Test
    void 이미_출발한_여행도_시작일을_그대로_두면_이름을_바꿀_수_있다() throws Exception {
        Trip started = savedTrip(minsu, "옛 이름", today.minusDays(1), today.plusDays(1), "TSTAC5");

        updateTrip(minsu, started, tripBody("새 이름", "51150", today.minusDays(1), today.plusDays(1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("새 이름"));
        updateTrip(minsu, started, tripBody("새 이름", "51150", today.minusDays(2), today.plusDays(1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TRIP_PERIOD"));
    }

    @Test
    void 동행자는_수정할_수_없다() throws Exception {
        Trip trip = savedTrip(jiyoung, "강릉", today.plusDays(5), today.plusDays(6), "TSTAC3");
        join(trip, minsu, now);

        updateTrip(minsu, trip, tripBody("바꿈", "51150", today.plusDays(5), today.plusDays(6)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_TRIP_PLANNER"));
    }

    @Test
    void 확정된_여행은_수정할_수_없다() throws Exception {
        Trip trip = savedTrip(minsu, "강릉", today.plusDays(5), today.plusDays(6), "TSTAC4");
        // 확정 API는 다음 덩어리라 DB 값을 직접 바꾼다. JPA가 들고 있는 옛 값을 비워야 새 값을 읽는다.
        entityManager.flush();
        jdbc.update("update trips set status = 'CONFIRMED' where id = ?", trip.getId());
        entityManager.clear();

        updateTrip(minsu, trip, tripBody("바꿈", "51150", today.plusDays(5), today.plusDays(6)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TRIP_CONFIRMED"));
    }

    // ---- 삭제 ----

    @Test
    void 계획자가_지우면_여행이_사라지고_초대_코드는_표지로_남는다() throws Exception {
        Trip trip = savedTrip(minsu, "강릉", today.plusDays(5), today.plusDays(6), "TSTAD2");
        join(trip, jiyoung, now);

        mockMvc.perform(delete("/trips/" + trip.getId()).header(HttpHeaders.AUTHORIZATION, bearer(minsu)))
                .andExpect(status().isNoContent());

        assertThat(tripRepository.findById(trip.getId())).isEmpty();
        assertThat(tripMemberRepository.findByTripIdAndMemberId(trip.getId(), jiyoung.getId())).isEmpty();
        assertThat(deletedTripCodeRepository.existsById("TSTAD2")).isTrue();
        mockMvc.perform(get("/trips/" + trip.getId()).header(HttpHeaders.AUTHORIZATION, bearer(jiyoung)))
                .andExpect(status().isNotFound());
    }

    @Test
    void 동행자는_지울_수_없다() throws Exception {
        Trip trip = savedTrip(jiyoung, "강릉", today.plusDays(5), today.plusDays(6), "TSTAD3");
        join(trip, minsu, now);

        mockMvc.perform(delete("/trips/" + trip.getId()).header(HttpHeaders.AUTHORIZATION, bearer(minsu)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_TRIP_PLANNER"));
    }

    // ---- 나가기 ----

    @Test
    void 동행자는_나갈_수_있고_계획자는_못_나간다() throws Exception {
        Trip trip = savedTrip(jiyoung, "강릉", today.plusDays(5), today.plusDays(6), "TSTAE2");
        join(trip, minsu, now);

        mockMvc.perform(delete("/trips/" + trip.getId() + "/members/me").header(HttpHeaders.AUTHORIZATION, bearer(jiyoung)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PLANNER_CANNOT_LEAVE"));
        mockMvc.perform(delete("/trips/" + trip.getId() + "/members/me").header(HttpHeaders.AUTHORIZATION, bearer(minsu)))
                .andExpect(status().isNoContent());

        assertThat(tripMemberRepository.findByTripIdAndMemberId(trip.getId(), minsu.getId())).isEmpty();
    }

    // ---- 탈퇴할 때 ----

    private void withdraw(Member member) throws Exception {
        mockMvc.perform(post("/members/me/withdrawal").header(HttpHeaders.AUTHORIZATION, bearer(member))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"naverAccessToken\": null}"))
                .andExpect(status().isNoContent());
    }

    @Test
    void 계획자가_탈퇴하면_가장_먼저_참여한_동행자가_계획자가_된다() throws Exception {
        Trip trip = savedTrip(minsu, "강릉", today.plusDays(5), today.plusDays(6), "TSTAF2");
        join(trip, stranger, now.plusMinutes(2));
        join(trip, jiyoung, now.plusMinutes(1));

        withdraw(minsu);

        assertThat(tripMemberRepository.findByTripIdAndMemberId(trip.getId(), minsu.getId())).isEmpty();
        assertThat(tripMemberRepository.findByTripIdAndMemberId(trip.getId(), jiyoung.getId()).orElseThrow().getRole())
                .isEqualTo(TripRole.PLANNER);
        assertThat(tripMemberRepository.findByTripIdAndMemberId(trip.getId(), stranger.getId()).orElseThrow().getRole())
                .isEqualTo(TripRole.COMPANION);
    }

    @Test
    void 혼자인_여행의_계획자가_탈퇴하면_여행이_삭제된다() throws Exception {
        Trip alone = savedTrip(minsu, "혼자", today.plusDays(5), today.plusDays(6), "TSTAF3");

        withdraw(minsu);

        assertThat(tripRepository.findById(alone.getId())).isEmpty();
        assertThat(deletedTripCodeRepository.existsById("TSTAF3")).isTrue();
    }

    @Test
    void 동행자가_탈퇴하면_그_여행에서만_빠진다() throws Exception {
        Trip trip = savedTrip(jiyoung, "강릉", today.plusDays(5), today.plusDays(6), "TSTAF4");
        join(trip, minsu, now);

        withdraw(minsu);

        assertThat(tripRepository.findById(trip.getId())).isPresent();
        assertThat(tripMemberRepository.findByTripIdAndMemberId(trip.getId(), minsu.getId())).isEmpty();
        assertThat(tripMemberRepository.findByTripIdAndMemberId(trip.getId(), jiyoung.getId()).orElseThrow().getRole())
                .isEqualTo(TripRole.PLANNER);
    }
}
