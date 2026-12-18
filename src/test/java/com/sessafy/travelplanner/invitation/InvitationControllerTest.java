package com.sessafy.travelplanner.invitation;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sessafy.travelplanner.auth.infrastructure.jwt.JwtProvider;
import com.sessafy.travelplanner.member.domain.Member;
import com.sessafy.travelplanner.member.domain.MemberRepository;
import com.sessafy.travelplanner.region.domain.RegionRepository;
import com.sessafy.travelplanner.trip.domain.DeletedTripCode;
import com.sessafy.travelplanner.trip.domain.DeletedTripCodeRepository;
import com.sessafy.travelplanner.trip.domain.Trip;
import com.sessafy.travelplanner.trip.domain.TripMember;
import com.sessafy.travelplanner.trip.domain.TripMemberRepository;
import com.sessafy.travelplanner.trip.domain.TripRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = {"swagger.username=test-user", "swagger.password=test-pass"})
@AutoConfigureMockMvc
@Transactional
class InvitationControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtProvider jwtProvider;
    @Autowired private MemberRepository memberRepository;
    @Autowired private RegionRepository regionRepository;
    @Autowired private TripRepository tripRepository;
    @Autowired private TripMemberRepository tripMemberRepository;
    @Autowired private DeletedTripCodeRepository deletedTripCodeRepository;
    @Autowired private Clock clock;

    private LocalDateTime now;
    private Member planner;
    private Member minsu;
    private Trip trip;

    @BeforeEach
    void setUp() {
        now = LocalDateTime.now(clock);
        LocalDate today = LocalDate.now(clock);
        planner = memberRepository.save(Member.join("초대테스트계획자", "char_momo", now));
        minsu = memberRepository.save(Member.join("초대테스트민수", "color_peach", now));
        trip = tripRepository.save(Trip.plan("강릉 바다 여행", regionRepository.findById("51150").orElseThrow(),
                today.plusDays(5), today.plusDays(6), "INVTA2", now));
        tripMemberRepository.save(TripMember.planner(trip, planner, now));
    }

    private String bearer(Member member) {
        return "Bearer " + jwtProvider.createAccessToken(member.getId());
    }

    private ResultActions join(Member member, String code) throws Exception {
        return mockMvc.perform(post("/invitations/" + code + "/join").header(HttpHeaders.AUTHORIZATION, bearer(member)));
    }

    @Test
    void 로그인_없이_미리보기를_본다() throws Exception {
        mockMvc.perform(get("/invitations/INVTA2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tripId").value(trip.getId()))
                .andExpect(jsonPath("$.title").value("강릉 바다 여행"))
                .andExpect(jsonPath("$.status").value("COLLECTING"))
                .andExpect(jsonPath("$.plannerNickname").value("초대테스트계획자"))
                .andExpect(jsonPath("$.plannerProfile.icon").value("char_momo"))
                .andExpect(jsonPath("$.region.fullName").value("강원 강릉"))
                .andExpect(jsonPath("$.memberCount").value(1))
                .andExpect(jsonPath("$.maxMemberCount").value(4))
                .andExpect(jsonPath("$.candidateCount").value(0));
    }

    @Test
    void 소문자나_앞뒤_공백도_같은_코드로_본다() throws Exception {
        mockMvc.perform(get("/invitations/invta2")).andExpect(status().isOk());
    }

    @Test
    void 없는_코드는_404_삭제된_여행은_410() throws Exception {
        deletedTripCodeRepository.save(DeletedTripCode.of("GONE22", now));

        mockMvc.perform(get("/invitations/NOPE22"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("INVITE_CODE_NOT_FOUND"));
        mockMvc.perform(get("/invitations/GONE22"))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.code").value("TRIP_DELETED"));
        join(minsu, "GONE22")
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.code").value("TRIP_DELETED"));
    }

    @Test
    void 참여하면_동행자가_되고_여행_정보를_받는다() throws Exception {
        join(minsu, "INVTA2")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tripId").value(trip.getId()))
                .andExpect(jsonPath("$.myRole").value("COMPANION"))
                .andExpect(jsonPath("$.members.length()").value(2))
                .andExpect(jsonPath("$.members[0].role").value("PLANNER"))
                .andExpect(jsonPath("$.members[1].memberId").value(minsu.getId()));
    }

    @Test
    void 이미_멤버면_오류_없이_그대로_준다() throws Exception {
        join(minsu, "INVTA2").andExpect(status().isOk());

        join(minsu, "INVTA2")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.members.length()").value(2));
        join(planner, "INVTA2")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myRole").value("PLANNER"));
    }

    @Test
    void 네_명이_차면_409_TRIP_FULL() throws Exception {
        for (int i = 1; i <= 3; i++) {
            tripMemberRepository.save(TripMember.companion(trip,
                    memberRepository.save(Member.join("초대테스트동행" + i, "color_sky", now)), now));
        }

        join(minsu, "INVTA2")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TRIP_FULL"));
    }

    @Test
    void 확정된_여행도_자리가_있으면_참여한다() throws Exception {
        tripRepository.flush();
        org.springframework.test.util.ReflectionTestUtils.setField(trip, "status",
                com.sessafy.travelplanner.trip.domain.TripStatus.CONFIRMED);

        join(minsu, "INVTA2")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    void 참여는_로그인이_필요하다() throws Exception {
        mockMvc.perform(post("/invitations/INVTA2/join"))
                .andExpect(status().isUnauthorized());
    }
}
