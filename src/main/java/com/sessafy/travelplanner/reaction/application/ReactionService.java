package com.sessafy.travelplanner.reaction.application;

import com.sessafy.travelplanner.candidate.application.CandidateService;
import com.sessafy.travelplanner.candidate.application.CandidateView;
import com.sessafy.travelplanner.candidate.domain.Candidate;
import com.sessafy.travelplanner.candidate.domain.CandidateRepository;
import com.sessafy.travelplanner.reaction.application.ReactionStatus.CandidateReactions;
import com.sessafy.travelplanner.reaction.application.ReactionStatus.MemberProgress;
import com.sessafy.travelplanner.reaction.domain.ReactionRepository;
import com.sessafy.travelplanner.reaction.domain.ReactionType;
import com.sessafy.travelplanner.schedule.application.ScheduledDays;
import com.sessafy.travelplanner.trip.application.TripDetail;
import com.sessafy.travelplanner.trip.application.TripService;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// 반응: 좋아요/별로 남기기·바꾸기·취소(멤버 모두, 확정 전에만), 반응 현황(멤버 모두 같은 내용).
@Service
public class ReactionService {

    private final ReactionRepository reactionRepository;
    private final CandidateRepository candidateRepository;
    private final CandidateService candidateService;
    private final TripService tripService;
    private final Clock clock;

    public ReactionService(ReactionRepository reactionRepository, CandidateRepository candidateRepository,
                           CandidateService candidateService, TripService tripService, Clock clock) {
        this.reactionRepository = reactionRepository;
        this.candidateRepository = candidateRepository;
        this.candidateService = candidateService;
        this.tripService = tripService;
        this.clock = clock;
    }

    // 없으면 남기고, 있으면 바꾼다. 같은 값을 다시 보내도 오류 없이 그대로다.
    @Transactional
    public CandidateView react(Long memberId, Long tripId, Long candidateId, ReactionType type) {
        requireReactable(memberId, tripId, candidateId);
        reactionRepository.upsert(candidateId, memberId, type.name(), LocalDateTime.now(clock));
        return candidateService.view(memberId, tripId, candidateId);
    }

    // 반응이 없는데 불러도 오류 없이 그대로다.
    @Transactional
    public CandidateView cancel(Long memberId, Long tripId, Long candidateId) {
        requireReactable(memberId, tripId, candidateId);
        reactionRepository.deleteMine(candidateId, memberId);
        return candidateService.view(memberId, tripId, candidateId);
    }

    // 멤버 순서는 여행 상세와 같다(계획자 맨 앞, 나머지는 참여한 순서). 후보는 추가한 순서.
    // 응답 완료: 후보가 1개 이상이고 그 후보 모두에 반응한 멤버. 후보가 없으면 아무도 응답 완료가 아니다.
    // 확정된 여행이면 일정에 들어간 후보만 놓고 센다(정책). 응답률도 그 후보 기준이다.
    @Transactional(readOnly = true)
    public ReactionStatus getStatus(Long memberId, Long tripId) {
        TripDetail trip = tripService.getTrip(memberId, tripId);
        ScheduledDays scheduled = candidateService.scheduledDays(tripId);
        List<Candidate> candidates = CandidateService.visible(tripService.requireMembership(memberId, tripId).getTrip(),
                candidateRepository.findAllByTripIdInAddedOrder(tripId), scheduled);
        List<Long> candidateIds = candidates.stream().map(Candidate::getId).toList();
        ReactionTally tally = ReactionTally.of(reactionRepository.findRowsByTripId(tripId));

        List<MemberProgress> members = trip.members().stream()
                .map(member -> {
                    int reacted = tally.reactedCount(member.memberId(), candidateIds);
                    boolean responded = !candidateIds.isEmpty() && reacted == candidateIds.size();
                    return new MemberProgress(member.memberId(), member.nickname(), member.profileIcon(), reacted,
                            responded);
                })
                .toList();
        List<CandidateReactions> candidateReactions = candidates.stream()
                .map(candidate -> {
                    int likes = tally.likes(candidate.getId());
                    int dislikes = tally.dislikes(candidate.getId());
                    return new CandidateReactions(candidate.getId(), candidate.getName(),
                            scheduled.daysOf(candidate.getId()), likes, dislikes,
                            ReactionTally.groupOf(likes, dislikes), tally.reactionsOf(candidate.getId()));
                })
                .toList();
        int responded = (int) members.stream().filter(MemberProgress::responded).count();
        return new ReactionStatus(members.size(), responded, members, candidateReactions);
    }

    // 회원(401) → 여행(404) → 멤버(403) → 확정(409, 같이 읽기 잠금) → 이 여행의 후보(404)
    private void requireReactable(Long memberId, Long tripId, Long candidateId) {
        tripService.requireMembership(memberId, tripId);
        tripService.lockForEdit(tripId);
        candidateService.requireInTrip(candidateId, tripId);
    }
}
