package com.sessafy.travelplanner.trip.application;

import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.common.exception.ErrorCode;
import com.sessafy.travelplanner.member.domain.Member;
import com.sessafy.travelplanner.member.domain.MemberRepository;
import com.sessafy.travelplanner.reaction.domain.ReactionRepository;
import com.sessafy.travelplanner.region.domain.Region;
import com.sessafy.travelplanner.schedule.domain.ScheduleItemRepository;
import com.sessafy.travelplanner.region.domain.RegionRepository;
import com.sessafy.travelplanner.trip.domain.DeletedTripCode;
import com.sessafy.travelplanner.trip.domain.DeletedTripCodeRepository;
import com.sessafy.travelplanner.trip.domain.Trip;
import com.sessafy.travelplanner.trip.domain.TripMember;
import com.sessafy.travelplanner.trip.domain.TripMemberRepository;
import com.sessafy.travelplanner.trip.domain.TripRepository;
import com.sessafy.travelplanner.trip.domain.TripRole;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// 여행 만들기, 홈 목록, 상세, 수정, 삭제, 나가기, 그리고 탈퇴할 때의 여행 정리.
// 검사 순서는 모든 API가 같다: 회원 확인(401) → 여행이 있나(404) → 멤버인가(403) → 역할(403) → 상태(409)
@Service
public class TripService {

    // 초대 코드가 이미 쓰이는 값이면 다시 뽑는 최대 횟수. 8억 가지라 실제로 두 번 뽑을 일도 거의 없다.
    private static final int INVITE_CODE_ATTEMPTS = 10;

    private final TripRepository tripRepository;
    private final TripMemberRepository tripMemberRepository;
    private final DeletedTripCodeRepository deletedTripCodeRepository;
    private final RegionRepository regionRepository;
    private final ReactionRepository reactionRepository;
    private final ScheduleItemRepository scheduleItemRepository;
    private final EntityManager entityManager;
    private final MemberRepository memberRepository;
    private final InviteCodeGenerator inviteCodeGenerator;
    private final Clock clock;

    public TripService(TripRepository tripRepository, TripMemberRepository tripMemberRepository,
                       DeletedTripCodeRepository deletedTripCodeRepository, RegionRepository regionRepository,
                       ReactionRepository reactionRepository, ScheduleItemRepository scheduleItemRepository,
                       MemberRepository memberRepository, InviteCodeGenerator inviteCodeGenerator,
                       EntityManager entityManager, Clock clock) {
        this.tripRepository = tripRepository;
        this.tripMemberRepository = tripMemberRepository;
        this.deletedTripCodeRepository = deletedTripCodeRepository;
        this.regionRepository = regionRepository;
        this.reactionRepository = reactionRepository;
        this.scheduleItemRepository = scheduleItemRepository;
        this.entityManager = entityManager;
        this.memberRepository = memberRepository;
        this.inviteCodeGenerator = inviteCodeGenerator;
        this.clock = clock;
    }

    // ---- 만들기 ----

    // 만든 사람이 계획자가 되고, 처음에는 혼자다.
    @Transactional
    public TripDetail create(Long memberId, String title, String regionCode, LocalDate startDate, LocalDate endDate) {
        Member me = findActiveMember(memberId);
        Region region = regionRepository.findWithGroup(regionCode)
                .orElseThrow(() -> new BusinessException(ErrorCode.REGION_NOT_FOUND));
        TripPeriod period = TripPeriod.validate(startDate, endDate, today());
        LocalDateTime now = LocalDateTime.now(clock);

        Trip trip = tripRepository.save(Trip.plan(titleOrAuto(title, period, region), region,
                startDate, endDate, newInviteCode(), now));
        TripMember planner = tripMemberRepository.save(TripMember.planner(trip, me, now));
        return toDetail(trip, TripRole.PLANNER, List.of(planner));
    }

    // trips에도, 삭제된 여행 표지에도 없는 코드를 뽑는다.
    // 두 요청이 같은 순간 같은 코드를 뽑으면 DB의 UNIQUE가 하나를 거절한다(500). 8억 분의 1이라 감수한다.
    private String newInviteCode() {
        for (int i = 0; i < INVITE_CODE_ATTEMPTS; i++) {
            String code = inviteCodeGenerator.generate();
            if (!tripRepository.existsByInviteCode(code) && !deletedTripCodeRepository.existsById(code)) {
                return code;
            }
        }
        throw new IllegalStateException("초대 코드를 " + INVITE_CODE_ATTEMPTS + "번 뽑았지만 모두 이미 쓰이고 있습니다");
    }

    // ---- 홈 목록 ----

    // 순서: 끝나지 않은 여행이 출발일 빠른 순으로 먼저, 끝난 여행은 맨 뒤에 출발일 빠른 순. (같으면 먼저 만든 여행)
    @Transactional(readOnly = true)
    public List<TripSummary> getMyTrips(Long memberId) {
        findActiveMember(memberId);
        LocalDate today = today();
        List<Trip> trips = tripMemberRepository.findMyTrips(memberId).stream().map(TripMember::getTrip).toList();
        if (trips.isEmpty()) {
            return List.of();
        }
        Map<Long, Integer> counts = memberCounts(trips);
        return trips.stream()
                .sorted(Comparator.comparing((Trip trip) -> trip.isEndedOn(today))
                        .thenComparing(Trip::getStartDate)
                        .thenComparing(Trip::getId))
                .map(trip -> new TripSummary(trip.getId(), trip.getTitle(), trip.getRegion().getCode(),
                        trip.getRegion().getName(), trip.getRegion().fullName(), trip.getStartDate(),
                        trip.getEndDate(), trip.getStatus(), counts.getOrDefault(trip.getId(), 0),
                        Trip.MAX_MEMBER_COUNT, trip.isEndedOn(today)))
                .toList();
    }

    // 여행마다 따로 세지 않고 한 번의 질의로 센다(여행이 10개여도 질의 1번).
    private Map<Long, Integer> memberCounts(List<Trip> trips) {
        Map<Long, Integer> counts = new HashMap<>();
        for (Object[] row : tripMemberRepository.countByTripIds(trips.stream().map(Trip::getId).toList())) {
            counts.put((Long) row[0], ((Long) row[1]).intValue());
        }
        return counts;
    }

    // ---- 상세 ----

    @Transactional(readOnly = true)
    public TripDetail getTrip(Long memberId, Long tripId) {
        findActiveMember(memberId);
        Trip trip = findTrip(tripId);
        List<TripMember> members = tripMemberRepository.findWithMemberByTripId(tripId);
        TripMember mine = members.stream()
                .filter(member -> member.getMember().getId().equals(memberId))
                .findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_TRIP_MEMBER));
        return toDetail(trip, mine.getRole(), members);
    }

    // ---- 수정 ----

    // 계획자만, 확정 전에만. 이름과 날짜만 바꾼다(지역은 못 바꾼다).
    // 이미 출발한 여행도 시작일을 그대로 두면 이름·종료일을 고칠 수 있다.
    // 기간을 줄이면 범위 밖 DAY의 일정을 지운다(예: 3일 → 2일이면 DAY 3 일정 삭제). 후보는 남는다.
    @Transactional
    public TripDetail update(Long memberId, Long tripId, String title, LocalDate startDate, LocalDate endDate) {
        findActiveMember(memberId);
        Trip trip = findTrip(tripId);
        requirePlanner(findMembership(tripId, memberId));
        lockForEdit(trip, LockModeType.PESSIMISTIC_WRITE);
        TripPeriod period = TripPeriod.validateChange(startDate, endDate, today(), trip.getStartDate());
        trip.changeTitleAndPeriod(titleOrAuto(title, period, trip.getRegion()), startDate, endDate,
                LocalDateTime.now(clock));
        scheduleItemRepository.deleteAfterDay(tripId, (int) period.days());
        return getTrip(memberId, tripId);
    }

    // ---- 삭제 ----

    // 계획자만. 여행과 딸린 줄은 진짜로 지우고, 초대 코드만 "삭제된 여행" 표지로 남긴다.
    @Transactional
    public void delete(Long memberId, Long tripId) {
        findActiveMember(memberId);
        Trip trip = findTrip(tripId);
        requirePlanner(findMembership(tripId, memberId));
        removeTrip(trip);
    }

    private void removeTrip(Trip trip) {
        deletedTripCodeRepository.save(DeletedTripCode.of(trip.getInviteCode(), LocalDateTime.now(clock)));
        tripRepository.deleteTrip(trip.getId());
    }

    // ---- 나가기 ----

    // 동행자만. 확정된 여행에서도 나갈 수 있다.
    // 나간 사람의 반응은 지우고, 내가 추가한 후보는 남긴다(정책).
    @Transactional
    public void leave(Long memberId, Long tripId) {
        findActiveMember(memberId);
        lockTripForMembers(tripId);
        TripMember mine = findMembership(tripId, memberId); // 잠근 뒤에 읽는다(그사이 계획자가 됐을 수 있다)
        if (mine.isPlanner()) {
            throw new BusinessException(ErrorCode.PLANNER_CANNOT_LEAVE);
        }
        reactionRepository.deleteMineInTrip(memberId, tripId);
        tripMemberRepository.deleteMembership(mine.getId());
    }

    // ---- 탈퇴할 때 ----

    // 회원 탈퇴 거래 안에서 부른다. 동행자였던 여행에서는 빠지고,
    // 계획자였던 여행은 가장 먼저 참여한 동행자에게 넘기거나, 동행자가 없으면 삭제한다(정책).
    // 내 반응 지우기와 내가 추가한 후보의 추가한 사람 비우기는 WithdrawalService가 한다.
    // 여행마다 줄을 잠근 뒤 내 역할과 동행자를 읽는다. 예: 계획자 A와 동행자 B 둘만 있는 여행에서 둘이 동시에 탈퇴하면
    // 잠금이 없을 때 A는 B에게 권한을 넘기고 B는 (넘겨받기 전 모습만 보고) 그냥 빠져서 "계획자 없는 여행"이 남을 수 있다.
    // 잠그면 뒤에 온 쪽이 바뀐 역할을 보고 처리한다(B가 계획자가 됐고 동행자가 없으니 여행 삭제).
    @Transactional
    public void leaveAllOnWithdrawal(Long memberId) {
        for (Long tripId : tripMemberRepository.findTripIdsByMemberId(memberId)) {
            Optional<Trip> locked = tripRepository.findByIdForUpdate(tripId);
            Optional<TripMember> found = locked.flatMap(trip -> tripMemberRepository.findByTripIdAndMemberId(tripId, memberId));
            if (found.isEmpty()) {
                continue; // 기다리는 동안 여행이 지워졌거나 이미 빠졌다
            }
            TripMember mine = found.get();
            if (mine.isPlanner()) {
                List<TripMember> companions = tripMemberRepository.findCompanionsByJoinOrder(tripId);
                if (companions.isEmpty()) {
                    removeTrip(locked.get());
                    continue;
                }
                companions.getFirst().promoteToPlanner();
            }
            tripMemberRepository.deleteMembership(mine.getId());
        }
    }

    private void lockTripForMembers(Long tripId) {
        tripRepository.findByIdForUpdate(tripId)
                .orElseThrow(() -> new BusinessException(ErrorCode.TRIP_NOT_FOUND));
    }

    // ---- 다른 기능(후보, 반응, 일정)이 쓰는 검사 ----

    // 여행 안의 기능을 쓰기 전 공통 검사: 회원(401) → 여행(404) → 멤버(403). 내 멤버 줄을 준다(역할 확인용).
    // 여행도 함께 읽어 두므로 getTrip()으로 상태(확정 여부)를 볼 수 있다.
    @Transactional(readOnly = true)
    public TripMember requireMembership(Long memberId, Long tripId) {
        findActiveMember(memberId);
        findTrip(tripId);
        return findMembership(tripId, memberId);
    }

    // 위 검사 + 계획자만(403 NOT_TRIP_PLANNER)
    @Transactional(readOnly = true)
    public TripMember requirePlannerMembership(Long memberId, Long tripId) {
        TripMember mine = requireMembership(memberId, tripId);
        requirePlanner(mine);
        return mine;
    }

    // ---- 확정과 편집이 엇갈리지 않게 하는 잠금 ----
    // 확정(일정 확정 API)은 여행 줄을 "혼자 쓰기"로 잠근다. 후보 추가, 반응 같은 편집은 "같이 읽기"로 잠근다.
    // 그래서 지영이가 좋아요를 누르는 순간 계획자가 확정을 누르면, 둘 중 먼저 온 쪽이 끝날 때까지 다른 쪽이 기다린다.
    // 기다린 뒤에는 DB의 최신 상태를 다시 읽어서 확정 여부를 본다. 확정된 뒤에 편집이 끼어들 수 없다.

    // 편집 전에 부른다: 같이 읽기 잠금 + 확정이면 409 TRIP_CONFIRMED
    @Transactional
    public Trip lockForEdit(Long tripId) {
        Trip trip = findTrip(tripId);
        lockForEdit(trip, LockModeType.PESSIMISTIC_READ);
        return trip;
    }

    // 일정 편집처럼 같은 여행의 순서를 바꾸는 일: 혼자 쓰기 잠금 + 확정이면 409
    @Transactional
    public Trip lockForScheduleEdit(Long tripId) {
        Trip trip = findTrip(tripId);
        lockForEdit(trip, LockModeType.PESSIMISTIC_WRITE);
        return trip;
    }

    // 확정·확정 취소: 혼자 쓰기 잠금만 하고 상태 검사는 부르는 쪽이 한다.
    @Transactional
    public Trip lockExclusive(Long tripId) {
        Trip trip = findTrip(tripId);
        entityManager.refresh(trip, LockModeType.PESSIMISTIC_WRITE);
        return trip;
    }

    private void lockForEdit(Trip trip, LockModeType mode) {
        entityManager.refresh(trip, mode); // 잠그면서 최신 상태를 다시 읽는다
        if (trip.isConfirmed()) {
            throw new BusinessException(ErrorCode.TRIP_CONFIRMED);
        }
    }

    // ---- 공통 ----

    // 탈퇴했거나 없는 회원의 출입증은 401 (내 정보와 같은 규칙)
    private Member findActiveMember(Long memberId) {
        return memberRepository.findById(memberId)
                .filter(member -> !member.isWithdrawn())
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_TOKEN));
    }

    private Trip findTrip(Long tripId) {
        return tripRepository.findWithRegion(tripId)
                .orElseThrow(() -> new BusinessException(ErrorCode.TRIP_NOT_FOUND));
    }

    private TripMember findMembership(Long tripId, Long memberId) {
        return tripMemberRepository.findByTripIdAndMemberId(tripId, memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_TRIP_MEMBER));
    }

    private static void requirePlanner(TripMember membership) {
        if (!membership.isPlanner()) {
            throw new BusinessException(ErrorCode.NOT_TRIP_PLANNER);
        }
    }

    // 비우거나 공백만 있으면 자동 이름. 앞뒤 공백은 지운다.
    private static String titleOrAuto(String title, TripPeriod period, Region region) {
        return title == null || title.isBlank() ? period.autoTitle(region.fullName()) : title.strip();
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    // 멤버 순서: 계획자가 맨 앞, 나머지는 참여한 순서(같으면 먼저 들어간 줄 번호 순)
    private static TripDetail toDetail(Trip trip, TripRole myRole, List<TripMember> members) {
        List<TripMemberInfo> ordered = members.stream()
                .sorted(Comparator.comparing((TripMember member) -> !member.isPlanner())
                        .thenComparing(TripMember::getJoinedAt)
                        .thenComparing(TripMember::getId))
                .map(member -> new TripMemberInfo(member.getMember().getId(), member.getMember().getNickname(),
                        member.getMember().getProfileIcon(), member.getRole()))
                .toList();
        Region region = trip.getRegion();
        return new TripDetail(trip.getId(), trip.getTitle(), region.getCode(), region.getName(), region.fullName(),
                trip.getStartDate(), trip.getEndDate(), trip.getStatus(), myRole, trip.getInviteCode(),
                Trip.MAX_MEMBER_COUNT, ordered);
    }
}
