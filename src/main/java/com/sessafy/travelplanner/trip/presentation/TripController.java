package com.sessafy.travelplanner.trip.presentation;

import com.sessafy.travelplanner.config.OpenApiConfig;
import com.sessafy.travelplanner.member.presentation.dto.ProfileResponse;
import com.sessafy.travelplanner.region.presentation.dto.RegionResponse;
import com.sessafy.travelplanner.trip.domain.TripRole;
import com.sessafy.travelplanner.trip.domain.TripStatus;
import com.sessafy.travelplanner.trip.presentation.dto.MyTripsResponse;
import com.sessafy.travelplanner.trip.presentation.dto.TripCreateRequest;
import com.sessafy.travelplanner.trip.presentation.dto.TripDetailResponse;
import com.sessafy.travelplanner.trip.presentation.dto.TripMemberResponse;
import com.sessafy.travelplanner.trip.presentation.dto.TripSummaryResponse;
import com.sessafy.travelplanner.trip.presentation.dto.TripUpdateRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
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
@Tag(name = "여행", description = "여행 만들기, 목록, 상세, 수정, 삭제, 나가기")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
@RestController
@RequestMapping("/trips")
public class TripController {

    private static final RegionResponse FAKE_REGION = new RegionResponse("51150", "강릉", "강원 강릉");

    @Operation(
            summary = "여행 만들기",
            description = """
                    만든 사람이 계획자가 되고, 초대 코드가 함께 만들어진다.
                    처음에는 계획자 혼자다. 혼자서도 후보 추가, 반응, 일정 짜기를 모두 할 수 있다. (확정만 2명 이상)

                    실패 code
                    - 400 BAD_REQUEST: 필수 값 누락, 이름이 15자 초과
                    - 400 REGION_NOT_FOUND: 없는 지역 코드
                    - 400 INVALID_TRIP_PERIOD: 시작일이 오늘(한국 시간)보다 앞, 종료일이 시작일보다 앞, 또는 99일 초과 (최대 98박 99일)
                    """)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TripDetailResponse create(@Valid @RequestBody TripCreateRequest request) {
        String title = request.title() == null || request.title().isBlank() ? "강원 강릉 2박 3일" : request.title();
        return new TripDetailResponse(3L, title, FAKE_REGION, request.startDate(), request.endDate(),
                TripStatus.COLLECTING, TripRole.PLANNER, "XF2KQ7", 4, List.of(fakePlanner()));
    }

    @Operation(
            summary = "내 여행 목록 (홈)",
            description = """
                    내가 만든 여행과 참여한 여행을 "내 여행" 한 목록으로 준다. 순서는 서버가 정한 그대로 보여 준다.
                    배지: ended가 true면 '끝남', 아니면 status대로 '의견 받는 중' / '확정'.
                    인원: 배지 옆의 'n/4명'은 memberCount / maxMemberCount다.
                    목록이 비어 있으면 빈 홈(1.4)을 보여 준다.
                    """)
    @GetMapping
    public MyTripsResponse getMyTrips() {
        TripSummaryResponse collecting = new TripSummaryResponse(3L, "강릉 바다 보러 가자", FAKE_REGION,
                LocalDate.of(2026, 12, 27), LocalDate.of(2026, 12, 29), TripStatus.COLLECTING, 3, 4, false);
        TripSummaryResponse confirmed = new TripSummaryResponse(5L, "부산 1박 2일", new RegionResponse("26000", "부산", "부산"),
                LocalDate.of(2027, 1, 10), LocalDate.of(2027, 1, 11), TripStatus.CONFIRMED, 4, 4, false);
        TripSummaryResponse ended = new TripSummaryResponse(2L, "속초 당일치기", new RegionResponse("51210", "속초", "강원 속초"),
                LocalDate.of(2026, 11, 15), LocalDate.of(2026, 11, 15), TripStatus.CONFIRMED, 2, 4, true);
        return new MyTripsResponse(List.of(collecting, confirmed, ended));
    }

    @Operation(
            summary = "여행 상세",
            description = """
                    여행 상세 화면 위쪽 정보와 멤버 목록. 후보, 반응 현황, 일정은 탭마다 따로 부른다.

                    실패 code
                    - 404 TRIP_NOT_FOUND: 없거나 삭제된 여행
                    - 403 NOT_TRIP_MEMBER: 이 여행의 멤버가 아님
                    """)
    @GetMapping("/{tripId}")
    public TripDetailResponse getTrip(@PathVariable Long tripId) {
        return fakeDetail(tripId, "강릉 바다 여행", LocalDate.of(2026, 12, 24), LocalDate.of(2026, 12, 25));
    }

    @Operation(
            summary = "여행 수정",
            description = """
                    계획자만 할 수 있다. 이름과 날짜만 바꿀 수 있고, 지역은 바꿀 수 없다. (바꾸려면 여행을 새로 만든다)
                    기간을 줄이면 범위 밖 DAY의 일정이 지워진다. 앱은 GET /trips/{tripId}/schedule로 지워질 일정이 있는지 보고 먼저 경고한다.
                    확정된 여행은 수정할 수 없다. 확정을 취소한 뒤 수정한다.

                    실패 code
                    - 400 BAD_REQUEST, 400 INVALID_TRIP_PERIOD: 만들기와 같음
                    - 403 NOT_TRIP_PLANNER: 계획자가 아님
                    - 409 TRIP_CONFIRMED: 확정된 여행
                    - 404 TRIP_NOT_FOUND, 403 NOT_TRIP_MEMBER
                    """)
    @PutMapping("/{tripId}")
    public TripDetailResponse update(@PathVariable Long tripId, @Valid @RequestBody TripUpdateRequest request) {
        String title = request.title() == null || request.title().isBlank() ? "강원 강릉 3박 4일" : request.title();
        return fakeDetail(tripId, title, request.startDate(), request.endDate());
    }

    @Operation(
            summary = "여행 삭제",
            description = """
                    계획자만 할 수 있다. 후보, 반응, 일정이 함께 지워지고, 초대 링크로 들어오면 '삭제된 여행' 안내가 나온다.

                    실패 code
                    - 403 NOT_TRIP_PLANNER: 계획자가 아님
                    - 404 TRIP_NOT_FOUND, 403 NOT_TRIP_MEMBER
                    """)
    @DeleteMapping("/{tripId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long tripId) {
    }

    @Operation(
            summary = "여행 나가기",
            description = """
                    동행자만 할 수 있다. 확정된 여행에서도 나갈 수 있고, 확정 상태는 그대로다.
                    내가 제안한 후보는 남고, 내 반응은 지워진다. 자리가 남아 있으면 초대 링크로 다시 참여할 수 있다.

                    실패 code
                    - 403 PLANNER_CANNOT_LEAVE: 계획자는 나갈 수 없음 (여행 삭제만 가능)
                    - 404 TRIP_NOT_FOUND, 403 NOT_TRIP_MEMBER
                    """)
    @DeleteMapping("/{tripId}/members/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void leave(@PathVariable Long tripId) {
    }

    private TripDetailResponse fakeDetail(Long tripId, String title, LocalDate startDate, LocalDate endDate) {
        TripMemberResponse companion = new TripMemberResponse(
                8L, "배고픈푸딩731", new ProfileResponse("char_momo"), TripRole.COMPANION);
        return new TripDetailResponse(tripId, title, FAKE_REGION, startDate, endDate,
                TripStatus.COLLECTING, TripRole.PLANNER, "XF2KQ7", 4, List.of(fakePlanner(), companion));
    }

    private TripMemberResponse fakePlanner() {
        return new TripMemberResponse(7L, "설레는고양이284", new ProfileResponse("color_peach"), TripRole.PLANNER);
    }
}
