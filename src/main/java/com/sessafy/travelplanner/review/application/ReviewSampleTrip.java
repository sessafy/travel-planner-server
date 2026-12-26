package com.sessafy.travelplanner.review.application;

import com.sessafy.travelplanner.candidate.application.CandidateService;
import com.sessafy.travelplanner.invitation.application.InvitationService;
import com.sessafy.travelplanner.reaction.application.ReactionService;
import com.sessafy.travelplanner.reaction.domain.ReactionType;
import com.sessafy.travelplanner.schedule.application.ScheduleService;
import com.sessafy.travelplanner.trip.application.TripDetail;
import com.sessafy.travelplanner.trip.application.TripService;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Component;

// 심사자가 바로 둘러볼 예시 여행. 실제 사용자가 쓰는 것과 같은 서비스로 만든다.
// 동행자와 일정이 있고 아직 확정 전이라, 심사자가 반응, 일정 편집, 확정까지 혼자 눌러 볼 수 있다.
@Component
public class ReviewSampleTrip {

    private static final String REGION_GANGNEUNG = "51150";

    private final TripService tripService;
    private final InvitationService invitationService;
    private final CandidateService candidateService;
    private final ReactionService reactionService;
    private final ScheduleService scheduleService;
    private final Clock clock;

    public ReviewSampleTrip(TripService tripService, InvitationService invitationService,
                            CandidateService candidateService, ReactionService reactionService,
                            ScheduleService scheduleService, Clock clock) {
        this.tripService = tripService;
        this.invitationService = invitationService;
        this.candidateService = candidateService;
        this.reactionService = reactionService;
        this.scheduleService = scheduleService;
        this.clock = clock;
    }

    // 심사자가 여행을 지웠거나 예시 여행 날짜가 지났으면 새로 만든다.
    public boolean isNeeded(Long reviewerId) {
        return tripService.getMyTrips(reviewerId).stream().allMatch(trip -> trip.ended());
    }

    public void create(Long reviewerId, Long companionId) {
        LocalDate start = LocalDate.now(clock).plusDays(14);
        TripDetail trip = tripService.create(reviewerId, null, REGION_GANGNEUNG, start, start.plusDays(2));
        Long tripId = trip.tripId();
        invitationService.join(companionId, trip.inviteCode());

        Long cafe = candidateService.create(reviewerId, tripId, "안목해변 카페거리", "강원 강릉시 창해로", "바다 보면서 커피")
                .candidateId();
        Long market = candidateService.create(companionId, tripId, "강릉 중앙시장", "강원 강릉시 금성로", null)
                .candidateId();
        Long beach = candidateService.create(companionId, tripId, "경포해변", "강원 강릉시 강문동", null)
                .candidateId();

        reactionService.react(companionId, tripId, cafe, ReactionType.LIKE);
        reactionService.react(companionId, tripId, market, ReactionType.LIKE);
        reactionService.react(companionId, tripId, beach, ReactionType.DISLIKE);

        scheduleService.addItems(reviewerId, tripId, 1, List.of(cafe));
        scheduleService.addItems(reviewerId, tripId, 2, List.of(market));
    }
}
