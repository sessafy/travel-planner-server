package com.sessafy.travelplanner.invitation.presentation;

import com.sessafy.travelplanner.config.OpenApiConfig;
import com.sessafy.travelplanner.invitation.application.InvitationPreview;
import com.sessafy.travelplanner.invitation.application.InvitationService;
import com.sessafy.travelplanner.invitation.presentation.dto.InvitationPreviewResponse;
import com.sessafy.travelplanner.member.presentation.dto.ProfileResponse;
import com.sessafy.travelplanner.region.presentation.dto.RegionResponse;
import com.sessafy.travelplanner.trip.presentation.TripController;
import com.sessafy.travelplanner.trip.presentation.dto.TripDetailResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// 초대 미리보기와 참여는 진짜 DB 값이다. 미리보기의 후보 수(candidateCount)만 후보 기능 전까지 0이다.
@Tag(name = "초대·참여", description = "초대 링크로 여행 미리보기, 참여")
@RestController
@RequestMapping("/invitations/{inviteCode}")
public class InvitationController {

    private static final String CODE_DESCRIPTION =
            "초대 코드. 초대 링크에서 꺼낸 값. 영문 대문자와 숫자 6자리다. 소문자로 보내도 대문자로 처리한다";

    private final InvitationService invitationService;

    public InvitationController(InvitationService invitationService) {
        this.invitationService = invitationService;
    }

    @Operation(
            summary = "초대 링크로 여행 미리보기",
            description = """
                    초대 링크를 눌렀을 때 처음 부른다. 로그인 없이 부를 수 있다. (1차는 링크로만 참여하고, 코드 입력 칸은 없다)
                    확정 여부와 관계없이 참여 화면(7.1)을 보여 준다. 로그인 전에는 확정 일정을 보여 주지 않는다.
                    확정된 여행도 자리가 남아 있으면 참여할 수 있고, 참여한 뒤 여행 화면에서 확정 일정을 본다.
                    '참여하기'를 누르면 로그인 안 한 사람은 로그인 화면으로, 로그인한 사람은 POST /join을 부른 뒤 여행 화면으로 간다.

                    실패 code
                    - 404 INVITE_CODE_NOT_FOUND: 없는 코드이거나 형식이 틀림 → 잘못된 링크(9.3)
                    - 410 TRIP_DELETED: 삭제된 여행 → 삭제된 여행(9.4)
                    """)
    @GetMapping
    public InvitationPreviewResponse preview(
            @Parameter(description = CODE_DESCRIPTION, example = "XF2KQ7") @PathVariable String inviteCode) {
        InvitationPreview trip = invitationService.preview(inviteCode);
        return new InvitationPreviewResponse(trip.tripId(), trip.status(), trip.title(), trip.plannerNickname(),
                new ProfileResponse(trip.plannerProfileIcon()),
                new RegionResponse(trip.regionCode(), trip.regionName(), trip.regionFullName()),
                trip.startDate(), trip.endDate(), trip.memberCount(), trip.maxMemberCount(), trip.candidateCount());
    }

    @Operation(
            summary = "여행 참여",
            description = """
                    로그인한 뒤 '참여하기'를 누르면 부른다.
                    로그인 화면을 거쳐 왔다면, 앱은 로그인 전에 받은 초대 코드를 기억했다가 여기에 넣는다.
                    확정된 여행이어도 자리가 있으면 참여할 수 있다.
                    이미 멤버(계획자 포함)라면 오류 없이 여행 정보를 그대로 돌려준다. 앱은 그 여행으로 들어가면 된다.

                    실패 code
                    - 409 TRIP_FULL: 인원이 가득 참 (최대 4명). 여러 명이 동시에 눌러도 4명을 넘지 않는다
                    - 401 INVALID_TOKEN: 토큰이 없거나 가짜, 또는 탈퇴한 회원의 토큰
                    - 404 INVITE_CODE_NOT_FOUND, 410 TRIP_DELETED: 미리보기와 같음
                    """)
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
    @PostMapping("/join")
    public TripDetailResponse join(
            @AuthenticationPrincipal Long memberId,
            @Parameter(description = CODE_DESCRIPTION, example = "XF2KQ7") @PathVariable String inviteCode) {
        return TripController.toResponse(invitationService.join(memberId, inviteCode));
    }
}
