package com.sessafy.travelplanner.candidate.application;

import com.sessafy.travelplanner.candidate.domain.Candidate;
import com.sessafy.travelplanner.candidate.domain.CandidateRepository;
import com.sessafy.travelplanner.candidate.domain.CandidateSort;
import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.common.exception.ErrorCode;
import com.sessafy.travelplanner.member.domain.Member;
import com.sessafy.travelplanner.trip.application.TripService;
import com.sessafy.travelplanner.trip.domain.Trip;
import com.sessafy.travelplanner.trip.domain.TripMember;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// 여행지 후보: 목록(멤버 모두), 추가(멤버 모두), 수정·삭제(계획자만). 확정된 여행은 추가·수정·삭제가 잠긴다(409).
// 반응 수, 내 반응, 일정에 들어간 DAY, 확정 후 숨김은 반응·일정 기능에서 채운다(지금은 0, null, 빈 목록).
@Service
public class CandidateService {

    private final CandidateRepository candidateRepository;
    private final TripService tripService;
    private final Clock clock;

    public CandidateService(CandidateRepository candidateRepository, TripService tripService, Clock clock) {
        this.candidateRepository = candidateRepository;
        this.tripService = tripService;
        this.clock = clock;
    }

    // TODO(반응 덩어리): sort=REACTION(좋아요 많은 순 → 별로 적은 순 → 추가한 순)과 반응 수·내 반응을 채운다.
    // TODO(일정 덩어리): scheduledDays를 채우고, 확정된 여행이면 일정에 없는 후보를 숨기고 hiddenCandidateCount를 센다.
    @Transactional(readOnly = true)
    public CandidateList getCandidates(Long memberId, Long tripId, CandidateSort sort) {
        tripService.requireMembership(memberId, tripId);
        List<CandidateView> views = candidateRepository.findAllByTripIdInAddedOrder(tripId).stream()
                .map(CandidateService::toView)
                .toList();
        return new CandidateList(views, 0);
    }

    @Transactional
    public CandidateView create(Long memberId, Long tripId, String name, String address, String memo) {
        TripMember mine = tripService.requireMembership(memberId, tripId);
        requireNotConfirmed(mine.getTrip());
        Candidate candidate = candidateRepository.save(Candidate.suggest(mine.getTrip(), mine.getMember(),
                name.strip(), blankToNull(address), blankToNull(memo), LocalDateTime.now(clock)));
        return toView(candidate);
    }

    @Transactional
    public CandidateView update(Long memberId, Long tripId, Long candidateId, String name, String address,
                                String memo) {
        TripMember mine = tripService.requirePlannerMembership(memberId, tripId);
        requireNotConfirmed(mine.getTrip());
        Candidate candidate = findInTrip(candidateId, tripId);
        candidate.change(name.strip(), blankToNull(address), blankToNull(memo), LocalDateTime.now(clock));
        return toView(candidate);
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

    private static void requireNotConfirmed(Trip trip) {
        if (trip.isConfirmed()) {
            throw new BusinessException(ErrorCode.TRIP_CONFIRMED);
        }
    }

    // 주소·메모는 선택이다. 공백만 보내면 비운 것(null)으로 저장한다.
    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    // 추가한 사람이 탈퇴했으면 "탈퇴한 회원"으로 보이도록 null을 준다.
    private static CandidateView toView(Candidate candidate) {
        Member suggester = candidate.getSuggester();
        boolean shown = suggester != null && !suggester.isWithdrawn();
        return new CandidateView(candidate.getId(), candidate.getName(), candidate.getAddress(), candidate.getMemo(),
                shown ? suggester.getId() : null, shown ? suggester.getNickname() : null,
                List.of(), 0, 0, null);
    }
}
