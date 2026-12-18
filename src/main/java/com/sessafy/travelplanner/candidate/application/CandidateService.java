package com.sessafy.travelplanner.candidate.application;

import com.sessafy.travelplanner.candidate.domain.Candidate;
import com.sessafy.travelplanner.candidate.domain.CandidateRepository;
import com.sessafy.travelplanner.candidate.domain.CandidateSort;
import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.common.exception.ErrorCode;
import com.sessafy.travelplanner.member.domain.Member;
import com.sessafy.travelplanner.reaction.application.ReactionTally;
import com.sessafy.travelplanner.reaction.domain.ReactionRepository;
import com.sessafy.travelplanner.schedule.application.ScheduledDays;
import com.sessafy.travelplanner.schedule.domain.ScheduleItemRepository;
import com.sessafy.travelplanner.trip.application.TripService;
import com.sessafy.travelplanner.trip.domain.Trip;
import com.sessafy.travelplanner.trip.domain.TripMember;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// 여행지 후보: 목록(멤버 모두), 추가(멤버 모두), 수정·삭제(계획자만). 확정된 여행은 추가·수정·삭제가 잠긴다(409).
// 확정된 여행이면 일정에 들어간 후보만 보여 주고, 숨긴 수를 함께 준다(숨김은 저장하지 않고 조회할 때 거른다).
// 추가·수정·삭제는 여행 줄을 "같이 읽기"로 잠그고 확정 여부를 다시 본다(확정과 엇갈리지 않게).
@Service
public class CandidateService {

    // 반응 좋은 순: 좋아요 많은 순 → 별로 적은 순 → 추가한 순(목록이 이미 추가한 순이라 안정 정렬이 지켜 준다)
    private static final Comparator<CandidateView> BY_REACTION =
            Comparator.comparingInt(CandidateView::likeCount).reversed()
                    .thenComparingInt(CandidateView::dislikeCount);

    private final CandidateRepository candidateRepository;
    private final ReactionRepository reactionRepository;
    private final ScheduleItemRepository scheduleItemRepository;
    private final TripService tripService;
    private final Clock clock;

    public CandidateService(CandidateRepository candidateRepository, ReactionRepository reactionRepository,
                            ScheduleItemRepository scheduleItemRepository, TripService tripService, Clock clock) {
        this.candidateRepository = candidateRepository;
        this.reactionRepository = reactionRepository;
        this.scheduleItemRepository = scheduleItemRepository;
        this.tripService = tripService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public CandidateList getCandidates(Long memberId, Long tripId, CandidateSort sort) {
        Trip trip = tripService.requireMembership(memberId, tripId).getTrip();
        ReactionTally tally = ReactionTally.of(reactionRepository.findRowsByTripId(tripId));
        ScheduledDays scheduled = scheduledDays(tripId);
        List<Candidate> all = candidateRepository.findAllByTripIdInAddedOrder(tripId);
        List<CandidateView> views = visible(trip, all, scheduled).stream()
                .map(candidate -> toView(candidate, tally, scheduled, memberId))
                .toList();
        if (sort == CandidateSort.REACTION) {
            views = views.stream().sorted(BY_REACTION).toList();
        }
        return new CandidateList(views, all.size() - views.size());
    }

    // 확정된 여행이면 일정에 들어간 후보만. 반응 현황, 초대 미리보기도 같은 기준을 쓴다.
    public static List<Candidate> visible(Trip trip, List<Candidate> all, ScheduledDays scheduled) {
        if (!trip.isConfirmed()) {
            return all;
        }
        return all.stream().filter(candidate -> scheduled.isScheduled(candidate.getId())).toList();
    }

    @Transactional(readOnly = true)
    public ScheduledDays scheduledDays(Long tripId) {
        return ScheduledDays.of(scheduleItemRepository.findCandidateDays(tripId));
    }

    // 반응을 남기거나 취소한 뒤 바뀐 카드 한 장. 권한 검사는 부르는 쪽(ReactionService)이 이미 했다.
    @Transactional(readOnly = true)
    public CandidateView view(Long memberId, Long tripId, Long candidateId) {
        Candidate candidate = findInTrip(candidateId, tripId);
        return toView(candidate, ReactionTally.of(reactionRepository.findRowsByTripId(tripId)),
                scheduledDays(tripId), memberId);
    }

    // 반응·일정 기능이 쓰는 검사: 이 여행의 후보인지(404 CANDIDATE_NOT_FOUND)
    @Transactional(readOnly = true)
    public Candidate requireInTrip(Long candidateId, Long tripId) {
        return findInTrip(candidateId, tripId);
    }

    @Transactional
    public CandidateView create(Long memberId, Long tripId, String name, String address, String memo) {
        TripMember mine = tripService.requireMembership(memberId, tripId);
        Trip trip = tripService.lockForEdit(tripId);
        Candidate candidate = candidateRepository.save(Candidate.suggest(trip, mine.getMember(),
                name.strip(), blankToNull(address), blankToNull(memo), LocalDateTime.now(clock)));
        return toView(candidate, ReactionTally.of(List.of()), ScheduledDays.of(List.of()), memberId);
    }

    @Transactional
    public CandidateView update(Long memberId, Long tripId, Long candidateId, String name, String address,
                                String memo) {
        tripService.requirePlannerMembership(memberId, tripId);
        tripService.lockForEdit(tripId);
        Candidate candidate = findInTrip(candidateId, tripId);
        candidate.change(name.strip(), blankToNull(address), blankToNull(memo), LocalDateTime.now(clock));
        return toView(candidate, ReactionTally.of(reactionRepository.findRowsByTripId(tripId)),
                scheduledDays(tripId), memberId);
    }

    // 반응과 일정 줄은 DB가 함께 지운다(ON DELETE CASCADE). 일정에서 빠진 자리는 뒤 순서를 당긴다.
    // 일정 순서를 바꾸므로 일정 편집과 같은 "혼자 쓰기" 잠금을 쓴다.
    @Transactional
    public void delete(Long memberId, Long tripId, Long candidateId) {
        tripService.requirePlannerMembership(memberId, tripId);
        tripService.lockForScheduleEdit(tripId);
        findInTrip(candidateId, tripId);
        candidateRepository.deleteCandidate(candidateId);
        scheduleItemRepository.compact(tripId);
    }

    private Candidate findInTrip(Long candidateId, Long tripId) {
        return candidateRepository.findInTrip(candidateId, tripId)
                .orElseThrow(() -> new BusinessException(ErrorCode.CANDIDATE_NOT_FOUND));
    }

    // 주소·메모는 선택이다. 공백만 보내면 비운 것(null)으로 저장한다.
    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    // 추가한 사람이 탈퇴했으면 "탈퇴한 회원"으로 보이도록 null을 준다.
    private static CandidateView toView(Candidate candidate, ReactionTally tally, ScheduledDays scheduled,
                                        Long memberId) {
        Member suggester = candidate.getSuggester();
        boolean shown = suggester != null && !suggester.isWithdrawn();
        return new CandidateView(candidate.getId(), candidate.getName(), candidate.getAddress(), candidate.getMemo(),
                shown ? suggester.getId() : null, shown ? suggester.getNickname() : null,
                scheduled.daysOf(candidate.getId()), tally.likes(candidate.getId()), tally.dislikes(candidate.getId()),
                tally.typeOf(candidate.getId(), memberId));
    }
}
