package com.sessafy.travelplanner.candidate.application;

import com.sessafy.travelplanner.candidate.domain.Candidate;
import com.sessafy.travelplanner.candidate.domain.CandidateRepository;
import com.sessafy.travelplanner.candidate.domain.CandidateSort;
import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.common.exception.ErrorCode;
import com.sessafy.travelplanner.member.domain.Member;
import com.sessafy.travelplanner.reaction.application.ReactionTally;
import com.sessafy.travelplanner.reaction.domain.ReactionRepository;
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
// 일정에 들어간 DAY와 확정 후 숨김은 일정 기능에서 채운다(지금은 빈 목록, 0).
@Service
public class CandidateService {

    // 반응 좋은 순: 좋아요 많은 순 → 별로 적은 순 → 추가한 순(목록이 이미 추가한 순이라 안정 정렬이 지켜 준다)
    private static final Comparator<CandidateView> BY_REACTION =
            Comparator.comparingInt(CandidateView::likeCount).reversed()
                    .thenComparingInt(CandidateView::dislikeCount);

    private final CandidateRepository candidateRepository;
    private final ReactionRepository reactionRepository;
    private final TripService tripService;
    private final Clock clock;

    public CandidateService(CandidateRepository candidateRepository, ReactionRepository reactionRepository,
                            TripService tripService, Clock clock) {
        this.candidateRepository = candidateRepository;
        this.reactionRepository = reactionRepository;
        this.tripService = tripService;
        this.clock = clock;
    }

    // TODO(일정 덩어리): scheduledDays를 채우고, 확정된 여행이면 일정에 없는 후보를 숨기고 hiddenCandidateCount를 센다.
    @Transactional(readOnly = true)
    public CandidateList getCandidates(Long memberId, Long tripId, CandidateSort sort) {
        tripService.requireMembership(memberId, tripId);
        ReactionTally tally = ReactionTally.of(reactionRepository.findRowsByTripId(tripId));
        List<CandidateView> views = candidateRepository.findAllByTripIdInAddedOrder(tripId).stream()
                .map(candidate -> toView(candidate, tally, memberId))
                .toList();
        if (sort == CandidateSort.REACTION) {
            views = views.stream().sorted(BY_REACTION).toList();
        }
        return new CandidateList(views, 0);
    }

    // 반응을 남기거나 취소한 뒤 바뀐 카드 한 장. 권한 검사는 부르는 쪽(ReactionService)이 이미 했다.
    @Transactional(readOnly = true)
    public CandidateView view(Long memberId, Long tripId, Long candidateId) {
        Candidate candidate = findInTrip(candidateId, tripId);
        return toView(candidate, ReactionTally.of(reactionRepository.findRowsByTripId(tripId)), memberId);
    }

    // 반응·일정 기능이 쓰는 검사: 이 여행의 후보인지(404 CANDIDATE_NOT_FOUND)
    @Transactional(readOnly = true)
    public Candidate requireInTrip(Long candidateId, Long tripId) {
        return findInTrip(candidateId, tripId);
    }

    @Transactional
    public CandidateView create(Long memberId, Long tripId, String name, String address, String memo) {
        TripMember mine = tripService.requireMembership(memberId, tripId);
        requireNotConfirmed(mine.getTrip());
        Candidate candidate = candidateRepository.save(Candidate.suggest(mine.getTrip(), mine.getMember(),
                name.strip(), blankToNull(address), blankToNull(memo), LocalDateTime.now(clock)));
        return toView(candidate, ReactionTally.of(List.of()), memberId);
    }

    @Transactional
    public CandidateView update(Long memberId, Long tripId, Long candidateId, String name, String address,
                                String memo) {
        TripMember mine = tripService.requirePlannerMembership(memberId, tripId);
        requireNotConfirmed(mine.getTrip());
        Candidate candidate = findInTrip(candidateId, tripId);
        candidate.change(name.strip(), blankToNull(address), blankToNull(memo), LocalDateTime.now(clock));
        return toView(candidate, ReactionTally.of(reactionRepository.findRowsByTripId(tripId)), memberId);
    }

    // 반응과 일정 줄은 DB가 함께 지운다(ON DELETE CASCADE).
    // TODO(일정 덩어리): 일정에서 빠진 뒤 같은 DAY의 뒤 순서를 당긴다.
    @Transactional
    public void delete(Long memberId, Long tripId, Long candidateId) {
        TripMember mine = tripService.requirePlannerMembership(memberId, tripId);
        requireNotConfirmed(mine.getTrip());
        findInTrip(candidateId, tripId);
        candidateRepository.deleteCandidate(candidateId);
    }

    private Candidate findInTrip(Long candidateId, Long tripId) {
        return candidateRepository.findInTrip(candidateId, tripId)
                .orElseThrow(() -> new BusinessException(ErrorCode.CANDIDATE_NOT_FOUND));
    }

    public static void requireNotConfirmed(Trip trip) {
        if (trip.isConfirmed()) {
            throw new BusinessException(ErrorCode.TRIP_CONFIRMED);
        }
    }

    // 주소·메모는 선택이다. 공백만 보내면 비운 것(null)으로 저장한다.
    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    // 추가한 사람이 탈퇴했으면 "탈퇴한 회원"으로 보이도록 null을 준다.
    private static CandidateView toView(Candidate candidate, ReactionTally tally, Long memberId) {
        Member suggester = candidate.getSuggester();
        boolean shown = suggester != null && !suggester.isWithdrawn();
        return new CandidateView(candidate.getId(), candidate.getName(), candidate.getAddress(), candidate.getMemo(),
                shown ? suggester.getId() : null, shown ? suggester.getNickname() : null,
                List.of(), tally.likes(candidate.getId()), tally.dislikes(candidate.getId()),
                tally.typeOf(candidate.getId(), memberId));
    }
}
