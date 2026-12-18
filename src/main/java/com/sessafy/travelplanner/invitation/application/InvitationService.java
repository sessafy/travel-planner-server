package com.sessafy.travelplanner.invitation.application;

import com.sessafy.travelplanner.candidate.application.CandidateService;
import com.sessafy.travelplanner.candidate.domain.CandidateRepository;
import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.common.exception.ErrorCode;
import com.sessafy.travelplanner.member.domain.Member;
import com.sessafy.travelplanner.member.domain.MemberRepository;
import com.sessafy.travelplanner.region.domain.Region;
import com.sessafy.travelplanner.trip.application.TripDetail;
import com.sessafy.travelplanner.trip.application.TripService;
import com.sessafy.travelplanner.trip.domain.DeletedTripCodeRepository;
import com.sessafy.travelplanner.trip.domain.Trip;
import com.sessafy.travelplanner.trip.domain.TripMember;
import com.sessafy.travelplanner.trip.domain.TripMemberRepository;
import com.sessafy.travelplanner.trip.domain.TripRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// 초대 링크로 여행 미리보기(로그인 없이), 참여(로그인 필요).
// 코드 찾기 순서: 여행이 있으면 그 여행 → 없고 삭제 표지가 있으면 410 → 둘 다 없으면 404
@Service
public class InvitationService {

    private final TripRepository tripRepository;
    private final TripMemberRepository tripMemberRepository;
    private final DeletedTripCodeRepository deletedTripCodeRepository;
    private final MemberRepository memberRepository;
    private final TripService tripService;
    private final CandidateRepository candidateRepository;
    private final CandidateService candidateService;
    private final Clock clock;

    public InvitationService(TripRepository tripRepository, TripMemberRepository tripMemberRepository,
                             DeletedTripCodeRepository deletedTripCodeRepository, MemberRepository memberRepository,
                             TripService tripService, CandidateRepository candidateRepository,
                             CandidateService candidateService, Clock clock) {
        this.tripRepository = tripRepository;
        this.tripMemberRepository = tripMemberRepository;
        this.deletedTripCodeRepository = deletedTripCodeRepository;
        this.memberRepository = memberRepository;
        this.tripService = tripService;
        this.candidateRepository = candidateRepository;
        this.candidateService = candidateService;
        this.clock = clock;
    }

    // 후보 수(candidateCount)는 참여한 뒤 보게 될 후보 수다. 확정된 여행이면 일정에 들어간 후보만 센다.
    @Transactional(readOnly = true)
    public InvitationPreview preview(String rawCode) {
        String code = normalize(rawCode);
        Trip trip = tripRepository.findByInviteCodeWithRegion(code).orElseThrow(() -> notFoundOrDeleted(code));
        TripMember planner = tripMemberRepository.findPlanner(trip.getId())
                .orElseThrow(() -> new IllegalStateException("계획자가 없는 여행입니다: " + trip.getId()));
        Region region = trip.getRegion();
        return new InvitationPreview(trip.getId(), trip.getStatus(), trip.getTitle(),
                planner.getMember().getNickname(), planner.getMember().getProfileIcon(),
                region.getCode(), region.getName(), region.fullName(), trip.getStartDate(), trip.getEndDate(),
                (int) tripMemberRepository.countByTripId(trip.getId()), Trip.MAX_MEMBER_COUNT,
                CandidateService.visible(trip, candidateRepository.findAllByTripIdInAddedOrder(trip.getId()),
                        candidateService.scheduledDays(trip.getId())).size());
    }

    // 최대 4명(계획자 포함). 확정된 여행도 자리가 있으면 참여할 수 있다.
    // 이미 멤버면(계획자 포함) 오류 없이 여행 정보를 그대로 준다.
    @Transactional
    public TripDetail join(Long memberId, String rawCode) {
        Member me = memberRepository.findById(memberId)
                .filter(member -> !member.isWithdrawn())
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_TOKEN));
        String code = normalize(rawCode);

        // 여기서 잠금을 건다. 같은 여행에 동시에 온 참여 요청은 이 줄에서 차례를 기다린다.
        Trip trip = tripRepository.findByInviteCodeForUpdate(code).orElseThrow(() -> notFoundOrDeleted(code));

        if (!tripMemberRepository.existsByTripIdAndMemberId(trip.getId(), memberId)) {
            if (tripMemberRepository.countByTripId(trip.getId()) >= Trip.MAX_MEMBER_COUNT) {
                throw new BusinessException(ErrorCode.TRIP_FULL);
            }
            tripMemberRepository.save(TripMember.companion(trip, me, LocalDateTime.now(clock)));
        }
        return tripService.getTrip(memberId, trip.getId());
    }

    // 링크에서 꺼낸 값은 앞뒤 공백을 지우고 대문자로 바꾼다(약속: 소문자로 보내도 대문자로 처리).
    // 형식이 틀린 값은 DB에 없으므로 그대로 404가 된다.
    private static String normalize(String rawCode) {
        return rawCode.strip().toUpperCase(Locale.ROOT);
    }

    private BusinessException notFoundOrDeleted(String code) {
        return deletedTripCodeRepository.existsById(code)
                ? new BusinessException(ErrorCode.TRIP_DELETED)
                : new BusinessException(ErrorCode.INVITE_CODE_NOT_FOUND);
    }
}
