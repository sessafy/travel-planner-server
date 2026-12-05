package com.sessafy.travelplanner.invitation.presentation;

import com.sessafy.travelplanner.config.OpenApiConfig;
import com.sessafy.travelplanner.invitation.presentation.dto.InvitationPreviewResponse;
import com.sessafy.travelplanner.member.presentation.dto.ProfileResponse;
import com.sessafy.travelplanner.region.presentation.dto.RegionResponse;
import com.sessafy.travelplanner.schedule.presentation.dto.ScheduleDayResponse;
import com.sessafy.travelplanner.schedule.presentation.dto.ScheduleItemResponse;
import com.sessafy.travelplanner.schedule.presentation.dto.ScheduleResponse;
import com.sessafy.travelplanner.trip.domain.TripRole;
import com.sessafy.travelplanner.trip.domain.TripStatus;
import com.sessafy.travelplanner.trip.presentation.dto.TripDetailResponse;
import com.sessafy.travelplanner.trip.presentation.dto.TripMemberResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// 지금은 iOS와의 API 약속을 보여 주기 위한 가짜 응답이다. 실제 구현은 다음 단계에서 채운다.
@Tag(name = "초대·참여", description = "초대 코드로 여행 미리보기, 참여")
@RestController
@RequestMapping("/invitations/{inviteCode}")
public class InvitationController {

    private static final String CODE_DESCRIPTION =
            "초대 코드. 링크에서 꺼낸 값이나 사용자가 입력한 값. 영문 대문자와 숫자 6자리이고, 헷갈리는 글자(0, O, 1, I)는 쓰지 않는다. 소문자로 보내도 대문자로 처리한다";

    private static final RegionResponse FAKE_REGION = new RegionResponse("51150", "강릉", "강원 강릉");
    private static final ProfileResponse FAKE_PLANNER_PROFILE = new ProfileResponse("CORAL", null);

    @Operation(
            summary = "[변경 가능] 초대 코드로 여행 미리보기",
            description = """
                    카톡 링크를 눌렀을 때와 코드를 입력했을 때 처음 부른다. 로그인 없이 부를 수 있다.
                    status가 COLLECTING이면 참여 화면(7.1), CONFIRMED이면 확정 일정(7.5)으로 간다.
                    확정 일정은 로그인 없이 볼 수 있고, 의견을 남기려면 로그인한 뒤 참여해야 한다.

                    변경 가능한 부분: 이 화면들이 로그인 전에 보이는지 기획 답변을 기다리는 중이다.
                    로그인 뒤로 바뀌면 인증이 필요해지고, 확정 일정을 보여 주는 방법이 달라질 수 있다.

                    실패 code
                    - 404 INVITE_CODE_NOT_FOUND: 없는 코드이거나 형식이 틀림 → 잘못된 링크(9.3)
                    - 410 TRIP_DELETED: 삭제된 여행 → 삭제된 여행(9.4)
                    """)
    @GetMapping
    public InvitationPreviewResponse preview(
            @Parameter(description = CODE_DESCRIPTION, example = "XF2KQ7") @PathVariable String inviteCode) {
        return new InvitationPreviewResponse(3L, TripStatus.COLLECTING, "강릉 바다 여행", "설레는고양이284",
                FAKE_PLANNER_PROFILE, FAKE_REGION, LocalDate.of(2026, 12, 24), LocalDate.of(2026, 12, 25), 2, 4, 5);
    }

    @Operation(
            summary = "[변경 가능] 초대 코드로 확정 일정 보기",
            description = """
                    미리보기의 status가 CONFIRMED일 때 확정 일정 화면(7.5)에서 부른다. 로그인 없이 부를 수 있다.
                    응답 모양은 GET /trips/{tripId}/schedule과 같다. 후보·반응·멤버는 주지 않는다.

                    변경 가능한 부분: 이 화면이 로그인 전에 보이는지 기획 답변을 기다리는 중이다.
                    로그인 뒤로 바뀌면 이 API는 없어지고, 참여한 뒤 GET /trips/{tripId}/schedule을 쓴다.

                    실패 code
                    - 409 TRIP_NOT_CONFIRMED: 확정된 여행이 아님 → 참여 화면(7.1)
                    - 404 INVITE_CODE_NOT_FOUND, 410 TRIP_DELETED: 미리보기와 같음
                    """)
    @GetMapping("/schedule")
    public ScheduleResponse confirmedSchedule(
            @Parameter(description = CODE_DESCRIPTION, example = "XF2KQ7") @PathVariable String inviteCode) {
        LocalDate start = LocalDate.of(2026, 12, 24);
        return new ScheduleResponse(List.of(
                new ScheduleDayResponse(1, start, List.of(
                        new ScheduleItemResponse(21L, 11L, "안목해변 카페거리", "강원 강릉시 창해로"),
                        new ScheduleItemResponse(22L, 12L, "경포해변", "강원 강릉시 강문동"))),
                new ScheduleDayResponse(2, start.plusDays(1), List.of(
                        new ScheduleItemResponse(23L, 13L, "강릉 중앙시장", "강원 강릉시 금성로")))));
    }

    @Operation(
            summary = "여행 참여",
            description = """
                    로그인한 뒤 '참여하기'를 누르면 부른다. 링크로 들어왔든 코드를 입력했든 같은 API다.
                    로그인 화면을 거쳐 왔다면, 앱은 로그인 전에 받은 초대 코드를 기억했다가 여기에 넣는다.
                    확정된 여행이어도 자리가 있으면 참여할 수 있다.
                    이미 멤버(계획자 포함)라면 오류 없이 여행 정보를 그대로 돌려준다. 앱은 그 여행으로 들어가면 된다.

                    실패 code
                    - 409 TRIP_FULL: 인원이 가득 참 (최대 4명)
                    - 404 INVITE_CODE_NOT_FOUND, 410 TRIP_DELETED: 미리보기와 같음
                    """)
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
    @PostMapping("/join")
    public TripDetailResponse join(
            @Parameter(description = CODE_DESCRIPTION, example = "XF2KQ7") @PathVariable String inviteCode) {
        TripMemberResponse planner = new TripMemberResponse(7L, "설레는고양이284", FAKE_PLANNER_PROFILE, TripRole.PLANNER);
        TripMemberResponse me = new TripMemberResponse(
                8L, "배고픈푸딩731", new ProfileResponse("MINT", "DOG"), TripRole.COMPANION);
        return new TripDetailResponse(3L, "강릉 바다 여행", FAKE_REGION, LocalDate.of(2026, 12, 24),
                LocalDate.of(2026, 12, 25), TripStatus.COLLECTING, TripRole.COMPANION, "XF2KQ7", 4,
                List.of(planner, me));
    }
}
