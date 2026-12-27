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

// 심사자가 바로 둘러볼 예시 여행 4개. 실제 사용자가 쓰는 것과 같은 서비스로 만든다.
//   강릉: 4명, 반응과 일정이 있고 확정 전 → 심사자가 반응, 일정 편집, 확정까지 혼자 눌러 볼 수 있다
//   제주: 3명, 확정된 여행 → 확정 화면을 바로 볼 수 있다
//   부산: 4명, 심사자가 동행자 → 계획자가 아닌 화면과 나가기를 볼 수 있다
//   경주: 2명, 막 시작한 여행
@Component
public class ReviewSampleTrip {

    static final int COMPANION_COUNT = 3;

    private static final String GANGNEUNG = "51150";
    private static final String JEJU = "50110";
    private static final String BUSAN = "26000";
    private static final String GYEONGJU = "47130";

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

    // 심사자의 여행이 하나도 없거나 모두 끝났으면 새로 만든다.
    public boolean isNeeded(Long reviewerId) {
        return tripService.getMyTrips(reviewerId).stream().allMatch(trip -> trip.ended());
    }

    // companionIds: 예시 여행의 동행자 3명
    public void create(Long reviewerId, List<Long> companionIds) {
        LocalDate today = LocalDate.now(clock);
        Long a = companionIds.get(0);
        Long b = companionIds.get(1);
        Long c = companionIds.get(2);
        createGangneung(today.plusDays(14), reviewerId, a, b, c);
        createJeju(today.plusDays(28), reviewerId, a, b);
        createBusan(today.plusDays(42), reviewerId, a, b, c);
        createGyeongju(today.plusDays(56), reviewerId, a);
    }

    // 심사자(me)는 일부러 몇 곳에 반응하지 않는다. 직접 눌러 볼 후보를 남겨 둔다.
    private void createGangneung(LocalDate start, Long me, Long a, Long b, Long c) {
        Long trip = openTrip(me, "강릉 바다 여행", GANGNEUNG, start, start.plusDays(2), a, b, c);
        Long cafe = suggest(trip, me, "안목해변 카페거리", "강원 강릉시 창해로", "바다 보면서 커피 한잔");
        Long market = suggest(trip, a, "강릉 중앙시장", "강원 강릉시 금성로", "닭강정이랑 아이스크림 호떡 먹기");
        Long beach = suggest(trip, b, "경포해변", "강원 강릉시 창해로", "아침 산책하기 좋대");
        Long tofu = suggest(trip, c, "초당순두부마을", "강원 강릉시 초당동", "점심은 여기로 하자");
        Long house = suggest(trip, a, "오죽헌", "강원 강릉시 율곡로", null);
        Long sunrise = suggest(trip, me, "정동진역", "강원 강릉시 강동면", "일출 보려면 일찍 일어나야 해");
        Long art = suggest(trip, b, "아르떼뮤지엄 강릉", "강원 강릉시 난설헌로", "비 오면 가기 좋은 곳");
        Long fish = suggest(trip, c, "주문진 수산시장", "강원 강릉시 주문진읍", "저녁에 회 먹기");

        like(trip, cafe, me, a, b, c);
        like(trip, market, me, a, b);
        dislike(trip, market, c);
        like(trip, beach, a, b, c);
        like(trip, tofu, me, a, c);
        like(trip, house, a);
        dislike(trip, house, b, c);
        like(trip, sunrise, me, b);
        dislike(trip, sunrise, a);
        like(trip, art, b, c);
        like(trip, fish, a, c);
        dislike(trip, fish, b);

        scheduleService.addItems(me, trip, 1, List.of(tofu, cafe, beach));
        scheduleService.addItems(me, trip, 2, List.of(art, market));
        scheduleService.addItems(me, trip, 3, List.of(sunrise));
    }

    private void createJeju(LocalDate start, Long me, Long a, Long b) {
        Long trip = openTrip(me, "제주 한 바퀴", JEJU, start, start.plusDays(3), a, b);
        Long hamdeok = suggest(trip, me, "함덕해수욕장", "제주 제주시 조천읍", "도착하자마자 바다부터");
        Long market = suggest(trip, a, "동문시장", "제주 제주시 이도일동", "야시장 구경");
        Long sunrise = suggest(trip, b, "성산일출봉", "제주 서귀포시 성산읍", "편한 신발 챙기기");
        Long udo = suggest(trip, a, "우도", "제주 제주시 우도면", "땅콩 아이스크림 먹기");
        Long forest = suggest(trip, me, "비자림", "제주 제주시 구좌읍", "숲길 산책");
        Long camellia = suggest(trip, b, "카멜리아힐", "제주 서귀포시 안덕면", "동백꽃 사진 찍기");
        Long hyeopjae = suggest(trip, me, "협재해수욕장", "제주 제주시 한림읍", "노을 보기");
        Long oreum = suggest(trip, a, "새별오름", "제주 제주시 애월읍", null);

        like(trip, hamdeok, me, a, b);
        like(trip, market, me, a, b);
        like(trip, sunrise, me, b);
        dislike(trip, sunrise, a);
        like(trip, udo, me, a, b);
        like(trip, forest, me, a);
        like(trip, camellia, me, b);
        like(trip, hyeopjae, me, a, b);
        like(trip, oreum, a);
        dislike(trip, oreum, me, b);

        scheduleService.addItems(me, trip, 1, List.of(hamdeok, market));
        scheduleService.addItems(me, trip, 2, List.of(sunrise, udo));
        scheduleService.addItems(me, trip, 3, List.of(forest, camellia));
        scheduleService.addItems(me, trip, 4, List.of(hyeopjae));
        scheduleService.confirm(me, trip);
    }

    private void createBusan(LocalDate start, Long me, Long planner, Long b, Long c) {
        Long trip = openTrip(planner, "부산 먹방 여행", BUSAN, start, start.plusDays(1), me, b, c);
        Long haeundae = suggest(trip, planner, "해운대해수욕장", "부산 해운대구 우동", null);
        Long market = suggest(trip, b, "자갈치시장", "부산 중구 자갈치해안로", "점심은 회덮밥");
        Long village = suggest(trip, c, "감천문화마을", "부산 사하구 감천동", "골목에서 사진 찍기");
        Long bridge = suggest(trip, me, "광안리해수욕장", "부산 수영구 광안동", "밤에 광안대교 야경");
        Long temple = suggest(trip, b, "해동용궁사", "부산 기장군 기장읍", "바다 옆에 있는 절");

        like(trip, haeundae, planner, b, c);
        like(trip, market, planner, b);
        dislike(trip, market, c);
        like(trip, village, planner, c);
        like(trip, bridge, me, planner, b, c);
        like(trip, temple, b);
        dislike(trip, temple, planner);

        scheduleService.addItems(planner, trip, 1, List.of(village, market, bridge));
    }

    private void createGyeongju(LocalDate start, Long me, Long a) {
        Long trip = openTrip(me, "경주 역사 산책", GYEONGJU, start, start.plusDays(1), a);
        Long temple = suggest(trip, me, "불국사", "경북 경주시 진현동", null);
        Long pond = suggest(trip, a, "동궁과 월지", "경북 경주시 인왕동", "야경이 예쁘대");
        suggest(trip, a, "황리단길", "경북 경주시 포석로", "카페랑 소품 가게 구경");
        suggest(trip, me, "대릉원", "경북 경주시 황남동", null);

        like(trip, temple, a);
        like(trip, pond, me, a);

        scheduleService.addItems(me, trip, 1, List.of(temple));
    }

    private Long openTrip(Long plannerId, String title, String regionCode, LocalDate start, LocalDate end,
                          Long... companionIds) {
        TripDetail trip = tripService.create(plannerId, title, regionCode, start, end);
        for (Long companionId : companionIds) {
            invitationService.join(companionId, trip.inviteCode());
        }
        return trip.tripId();
    }

    private Long suggest(Long tripId, Long memberId, String name, String address, String memo) {
        return candidateService.create(memberId, tripId, name, address, memo).candidateId();
    }

    private void like(Long tripId, Long candidateId, Long... memberIds) {
        react(tripId, candidateId, ReactionType.LIKE, memberIds);
    }

    private void dislike(Long tripId, Long candidateId, Long... memberIds) {
        react(tripId, candidateId, ReactionType.DISLIKE, memberIds);
    }

    private void react(Long tripId, Long candidateId, ReactionType type, Long... memberIds) {
        for (Long memberId : memberIds) {
            reactionService.react(memberId, tripId, candidateId, type);
        }
    }
}
