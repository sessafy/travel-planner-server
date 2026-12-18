package com.sessafy.travelplanner.schedule.application;

import com.sessafy.travelplanner.candidate.application.CandidateService;
import com.sessafy.travelplanner.candidate.domain.Candidate;
import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.common.exception.ErrorCode;
import com.sessafy.travelplanner.schedule.domain.ScheduleItem;
import com.sessafy.travelplanner.schedule.domain.ScheduleItemRepository;
import com.sessafy.travelplanner.trip.application.TripDetail;
import com.sessafy.travelplanner.trip.application.TripService;
import com.sessafy.travelplanner.trip.domain.Trip;
import com.sessafy.travelplanner.trip.domain.TripMemberRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// 일정: 보기(멤버 모두), 넣기·순서 바꾸기·빼기(계획자, 확정 전), 확정·확정 취소(계획자).
// 일정 편집과 확정은 여행 줄을 "혼자 쓰기"로 잠가서 한 번에 하나씩 처리한다(TripService.lockForScheduleEdit).
@Service
public class ScheduleService {

    private final ScheduleItemRepository scheduleItemRepository;
    private final TripMemberRepository tripMemberRepository;
    private final CandidateService candidateService;
    private final TripService tripService;
    private final Clock clock;

    public ScheduleService(ScheduleItemRepository scheduleItemRepository, TripMemberRepository tripMemberRepository,
                           CandidateService candidateService, TripService tripService, Clock clock) {
        this.scheduleItemRepository = scheduleItemRepository;
        this.tripMemberRepository = tripMemberRepository;
        this.candidateService = candidateService;
        this.tripService = tripService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ScheduleView getSchedule(Long memberId, Long tripId) {
        Trip trip = tripService.requireMembership(memberId, tripId).getTrip();
        Map<Integer, List<ScheduleView.Item>> byDay = scheduleItemRepository.findAllInOrder(tripId).stream()
                .collect(Collectors.groupingBy(ScheduleItem::getDay,
                        Collectors.mapping(ScheduleService::toItem, Collectors.toList())));
        List<ScheduleView.Day> days = new ArrayList<>();
        for (int day = 1; day <= trip.days(); day++) {
            days.add(new ScheduleView.Day(day, trip.getStartDate().plusDays(day - 1L), byDay.getOrDefault(day, List.of())));
        }
        return new ScheduleView(days);
    }

    // 고른 후보들을 그날 맨 뒤에 보낸 순서대로 붙인다. 같은 후보를 같은 날 또 넣어도 막지 않는다(앱이 안내).
    @Transactional
    public ScheduleView.Day addItems(Long memberId, Long tripId, int day, List<Long> candidateIds) {
        tripService.requirePlannerMembership(memberId, tripId);
        Trip trip = tripService.lockForScheduleEdit(tripId);
        requireDayInTrip(trip, day);
        List<Candidate> candidates = candidateIds.stream()
                .map(candidateId -> candidateService.requireInTrip(candidateId, tripId))
                .toList();
        int position = scheduleItemRepository.lastPosition(tripId, day);
        LocalDateTime now = LocalDateTime.now(clock);
        for (Candidate candidate : candidates) {
            scheduleItemRepository.save(ScheduleItem.place(trip, candidate, day, ++position, now));
        }
        return dayView(trip, day);
    }

    // 드래그가 끝나면 그날 항목 ID 전체를 새 순서로 받는다. 서버가 가진 그날 항목과 정확히 같아야 한다.
    @Transactional
    public ScheduleView.Day reorder(Long memberId, Long tripId, int day, List<Long> scheduleItemIds) {
        tripService.requirePlannerMembership(memberId, tripId);
        Trip trip = tripService.lockForScheduleEdit(tripId);
        requireDayInTrip(trip, day);
        Map<Long, ScheduleItem> current = scheduleItemRepository.findDayInOrder(tripId, day).stream()
                .collect(Collectors.toMap(ScheduleItem::getId, Function.identity()));
        boolean sameItems = scheduleItemIds.size() == current.size()
                && new HashSet<>(scheduleItemIds).size() == scheduleItemIds.size()
                && current.keySet().containsAll(scheduleItemIds);
        if (!sameItems) {
            throw new BusinessException(ErrorCode.SCHEDULE_ORDER_MISMATCH);
        }
        for (int i = 0; i < scheduleItemIds.size(); i++) {
            current.get(scheduleItemIds.get(i)).moveTo(i + 1);
        }
        return dayView(trip, day);
    }

    // 일정에서만 빠지고 후보는 남는다. 뒤의 순서를 당긴다.
    @Transactional
    public void removeItem(Long memberId, Long tripId, Long scheduleItemId) {
        tripService.requirePlannerMembership(memberId, tripId);
        tripService.lockForScheduleEdit(tripId);
        scheduleItemRepository.findInTrip(scheduleItemId, tripId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SCHEDULE_ITEM_NOT_FOUND));
        scheduleItemRepository.deleteItem(scheduleItemId);
        scheduleItemRepository.compact(tripId);
    }

    // 검사 순서: 이미 확정(409) → 멤버 1명(409 NOT_ENOUGH_MEMBERS) → 일정이 비었음(409 SCHEDULE_EMPTY)
    // 응답을 안 한 멤버가 있어도 확정할 수 있다(정책).
    @Transactional
    public TripDetail confirm(Long memberId, Long tripId) {
        tripService.requirePlannerMembership(memberId, tripId);
        Trip trip = tripService.lockExclusive(tripId);
        if (trip.isConfirmed()) {
            throw new BusinessException(ErrorCode.TRIP_CONFIRMED);
        }
        if (tripMemberRepository.countByTripId(tripId) < 2) {
            throw new BusinessException(ErrorCode.NOT_ENOUGH_MEMBERS);
        }
        if (!scheduleItemRepository.existsByTripId(tripId)) {
            throw new BusinessException(ErrorCode.SCHEDULE_EMPTY);
        }
        trip.confirm(LocalDateTime.now(clock));
        return tripService.getTrip(memberId, tripId);
    }

    // 멤버가 1명이어도 취소할 수 있다(정책). 숨겼던 후보와 반응이 다시 보인다(지운 적이 없어서).
    @Transactional
    public TripDetail cancelConfirmation(Long memberId, Long tripId) {
        tripService.requirePlannerMembership(memberId, tripId);
        Trip trip = tripService.lockExclusive(tripId);
        if (!trip.isConfirmed()) {
            throw new BusinessException(ErrorCode.TRIP_NOT_CONFIRMED);
        }
        trip.cancelConfirmation(LocalDateTime.now(clock));
        return tripService.getTrip(memberId, tripId);
    }

    private static void requireDayInTrip(Trip trip, int day) {
        if (day < 1 || day > trip.days()) {
            throw new BusinessException(ErrorCode.INVALID_SCHEDULE_DAY);
        }
    }

    private ScheduleView.Day dayView(Trip trip, int day) {
        List<ScheduleView.Item> items = scheduleItemRepository.findDayInOrder(trip.getId(), day).stream()
                .map(ScheduleService::toItem)
                .toList();
        return new ScheduleView.Day(day, trip.getStartDate().plusDays(day - 1L), items);
    }

    private static ScheduleView.Item toItem(ScheduleItem item) {
        Candidate candidate = item.getCandidate();
        return new ScheduleView.Item(item.getId(), candidate.getId(), candidate.getName(), candidate.getAddress());
    }
}
