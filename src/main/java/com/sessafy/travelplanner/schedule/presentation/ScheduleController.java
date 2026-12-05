package com.sessafy.travelplanner.schedule.presentation;

import com.sessafy.travelplanner.config.OpenApiConfig;
import com.sessafy.travelplanner.member.presentation.dto.ProfileResponse;
import com.sessafy.travelplanner.region.presentation.dto.RegionResponse;
import com.sessafy.travelplanner.schedule.presentation.dto.ScheduleDayResponse;
import com.sessafy.travelplanner.schedule.presentation.dto.ScheduleItemResponse;
import com.sessafy.travelplanner.schedule.presentation.dto.ScheduleItemsAddRequest;
import com.sessafy.travelplanner.schedule.presentation.dto.ScheduleOrderRequest;
import com.sessafy.travelplanner.schedule.presentation.dto.ScheduleResponse;
import com.sessafy.travelplanner.trip.domain.TripRole;
import com.sessafy.travelplanner.trip.domain.TripStatus;
import com.sessafy.travelplanner.trip.presentation.dto.TripDetailResponse;
import com.sessafy.travelplanner.trip.presentation.dto.TripMemberResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

// 지금은 iOS와의 API 약속을 보여 주기 위한 가짜 응답이다. 실제 구현은 다음 단계에서 채운다.
@Tag(name = "일정·확정", description = "DAY별 일정 보기, 장소 넣기·빼기, 순서 바꾸기, 확정, 확정 취소")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
@RestController
@RequestMapping("/trips/{tripId}")
public class ScheduleController {

    private static final String DAY_DESCRIPTION = "DAY 번호. 1부터 여행 일수까지";
    private static final LocalDate START = LocalDate.of(2026, 12, 27);

    @Operation(
            summary = "일정 보기",
            description = """
                    일정 탭(05)에서 쓴다. 멤버 모두 볼 수 있다. DAY 1부터 마지막 날까지 빈 날도 포함해서 준다.
                    확정 화면(5.3)의 날짜별 장소 수, 여행 수정 때 지워질 일정 경고도 이 응답으로 앱이 계산한다.

                    실패 code
                    - 404 TRIP_NOT_FOUND, 403 NOT_TRIP_MEMBER
                    """)
    @GetMapping("/schedule")
    public ScheduleResponse getSchedule(@PathVariable Long tripId) {
        return fakeSchedule();
    }

    @Operation(
            summary = "일정에 장소 넣기",
            description = """
                    계획자만 할 수 있다. 일정에 장소 추가(5.1)에서 고른 후보들을 그날 일정 맨 뒤에 보낸 순서대로 붙인다.
                    같은 후보를 다른 DAY에 넣을 수 있다. 같은 DAY에 이미 있는 후보도 막지 않는다.
                    앱이 일정 응답으로 '이 날 일정에 있어요'를 먼저 표시해서 안내한다.
                    응답은 바뀐 그날 일정이다.

                    실패 code
                    - 400 INVALID_SCHEDULE_DAY: 여행 기간에 없는 DAY
                    - 403 NOT_TRIP_PLANNER: 계획자가 아님
                    - 409 TRIP_CONFIRMED: 확정된 여행
                    - 404 CANDIDATE_NOT_FOUND: 없거나 이 여행의 후보가 아닌 것이 섞여 있음
                    - 404 TRIP_NOT_FOUND, 403 NOT_TRIP_MEMBER
                    """)
    @PostMapping("/schedule/days/{day}/items")
    public ScheduleDayResponse addItems(
            @PathVariable Long tripId,
            @Parameter(description = DAY_DESCRIPTION, example = "1") @PathVariable int day,
            @Valid @RequestBody ScheduleItemsAddRequest request) {
        List<ScheduleItemResponse> items = new ArrayList<>(day1Items());
        long nextId = 30L;
        for (Long candidateId : request.candidateIds()) {
            items.add(new ScheduleItemResponse(nextId++, candidateId, "새로 넣은 장소", null));
        }
        return new ScheduleDayResponse(day, START.plusDays(day - 1L), items);
    }

    @Operation(
            summary = "그날 일정 순서 바꾸기",
            description = """
                    계획자만 할 수 있다. 드래그가 끝나면 그날의 일정 항목 ID 전체를 새 순서대로 보낸다.
                    서버가 가진 그날 항목과 하나라도 다르면(빠짐, 추가, 다른 날 것) 거절한다. 앱은 일정을 다시 받아 오면 된다.
                    응답은 바뀐 그날 일정이다.

                    실패 code
                    - 400 INVALID_SCHEDULE_DAY: 여행 기간에 없는 DAY
                    - 400 SCHEDULE_ORDER_MISMATCH: 보낸 목록이 그날 일정과 다름
                    - 403 NOT_TRIP_PLANNER: 계획자가 아님
                    - 409 TRIP_CONFIRMED: 확정된 여행
                    - 404 TRIP_NOT_FOUND, 403 NOT_TRIP_MEMBER
                    """)
    @PutMapping("/schedule/days/{day}/order")
    public ScheduleDayResponse reorder(
            @PathVariable Long tripId,
            @Parameter(description = DAY_DESCRIPTION, example = "1") @PathVariable int day,
            @Valid @RequestBody ScheduleOrderRequest request) {
        List<ScheduleItemResponse> items = request.scheduleItemIds().stream()
                .map(id -> new ScheduleItemResponse(id, 11L, "안목해변 카페거리", "강원 강릉시 창해로"))
                .toList();
        return new ScheduleDayResponse(day, START.plusDays(day - 1L), items);
    }

    @Operation(
            summary = "일정에서 장소 빼기",
            description = """
                    계획자만 할 수 있다. 일정에서만 빠지고 후보는 남는다. 뒤의 순서가 당겨진다.

                    실패 code
                    - 403 NOT_TRIP_PLANNER: 계획자가 아님
                    - 409 TRIP_CONFIRMED: 확정된 여행
                    - 404 SCHEDULE_ITEM_NOT_FOUND: 없거나 이 여행의 일정이 아님
                    - 404 TRIP_NOT_FOUND, 403 NOT_TRIP_MEMBER
                    """)
    @DeleteMapping("/schedule/items/{scheduleItemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeItem(@PathVariable Long tripId, @PathVariable Long scheduleItemId) {
    }

    @Operation(
            summary = "일정 확정",
            description = """
                    계획자만 할 수 있다. 여행 전체를 한 번에 확정한다. 응답을 안 한 멤버가 있어도 확정할 수 있다.
                    확정하면 잠긴다: 후보 추가·수정·삭제, 반응, 일정 편집, 여행 수정이 모두 409 TRIP_CONFIRMED가 된다.
                    확정 후 후보 목록은 일정에 들어간 후보만 보여 준다.
                    앱은 멤버 수와 일정으로 '1명일 때 확정 불가'(30), 빈 일정 안내를 먼저 보여 줄 수 있다. 서버도 다시 검사한다.

                    실패 code
                    - 409 SCHEDULE_EMPTY: 모든 날 일정이 비어 있음
                    - 409 NOT_ENOUGH_MEMBERS: 멤버가 1명
                    - 409 TRIP_CONFIRMED: 이미 확정됨
                    - 403 NOT_TRIP_PLANNER: 계획자가 아님
                    - 404 TRIP_NOT_FOUND, 403 NOT_TRIP_MEMBER
                    """)
    @PostMapping("/confirmation")
    public TripDetailResponse confirm(@PathVariable Long tripId) {
        return fakeTrip(tripId, TripStatus.CONFIRMED);
    }

    @Operation(
            summary = "확정 취소",
            description = """
                    계획자만 할 수 있다. 의견 받는 중으로 돌아가고, 숨겼던 후보와 반응이 다시 보이며 모두 다시 고칠 수 있다.
                    멤버가 1명이어도 취소할 수 있다. (다시 확정하려면 동행자가 필요하다)

                    실패 code
                    - 409 TRIP_NOT_CONFIRMED: 확정된 여행이 아님
                    - 403 NOT_TRIP_PLANNER: 계획자가 아님
                    - 404 TRIP_NOT_FOUND, 403 NOT_TRIP_MEMBER
                    """)
    @DeleteMapping("/confirmation")
    public TripDetailResponse cancelConfirmation(@PathVariable Long tripId) {
        return fakeTrip(tripId, TripStatus.COLLECTING);
    }

    private ScheduleResponse fakeSchedule() {
        return new ScheduleResponse(List.of(
                new ScheduleDayResponse(1, START, day1Items()),
                new ScheduleDayResponse(2, START.plusDays(1), List.of(
                        new ScheduleItemResponse(24L, 13L, "강릉 중앙시장", "강원 강릉시 금성로"))),
                new ScheduleDayResponse(3, START.plusDays(2), List.of())));
    }

    private static List<ScheduleItemResponse> day1Items() {
        return List.of(
                new ScheduleItemResponse(21L, 11L, "안목해변 카페거리", "강원 강릉시 창해로"),
                new ScheduleItemResponse(22L, 13L, "강릉 중앙시장", "강원 강릉시 금성로"),
                new ScheduleItemResponse(23L, 12L, "경포해변", "강원 강릉시 강문동"));
    }

    private TripDetailResponse fakeTrip(Long tripId, TripStatus status) {
        List<TripMemberResponse> members = List.of(
                new TripMemberResponse(7L, "노을구름", new ProfileResponse("CORAL", null), TripRole.PLANNER),
                new TripMemberResponse(8L, "여행가는구름", new ProfileResponse("MINT", "DOG"), TripRole.COMPANION));
        return new TripDetailResponse(tripId, "강릉 바다 보러 가자", new RegionResponse("51150", "강릉", "강원 강릉"),
                START, START.plusDays(2), status, TripRole.PLANNER, "XF2KQ7", 4, members);
    }
}
