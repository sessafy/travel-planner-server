package com.sessafy.travelplanner.reaction.presentation;

import com.sessafy.travelplanner.candidate.presentation.dto.CandidateResponse;
import com.sessafy.travelplanner.candidate.presentation.CandidateController;
import com.sessafy.travelplanner.config.OpenApiConfig;
import com.sessafy.travelplanner.member.presentation.dto.ProfileResponse;
import com.sessafy.travelplanner.reaction.application.ReactionService;
import com.sessafy.travelplanner.reaction.application.ReactionStatus;
import com.sessafy.travelplanner.reaction.presentation.dto.CandidateReactionResponse;
import com.sessafy.travelplanner.reaction.presentation.dto.MemberProgressResponse;
import com.sessafy.travelplanner.reaction.presentation.dto.MemberReactionResponse;
import com.sessafy.travelplanner.reaction.presentation.dto.ReactionRequest;
import com.sessafy.travelplanner.reaction.presentation.dto.ReactionStatusResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// 반응은 진짜 DB 값이다. 일정에 들어간 DAY(scheduledDays)와 확정 후 "일정에 들어간 후보만 세기"는 일정 기능에서 채운다.
// 모든 API에서 탈퇴했거나 없는 회원의 토큰은 401 INVALID_TOKEN.
@Tag(name = "반응", description = "좋아요/별로 남기기, 바꾸기, 취소, 반응 현황")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
@RestController
@RequestMapping("/trips/{tripId}")
public class ReactionController {

    private final ReactionService reactionService;

    public ReactionController(ReactionService reactionService) {
        this.reactionService = reactionService;
    }

    @Operation(
            summary = "반응 남기기·바꾸기",
            description = """
                    후보 하나에 좋아요 또는 별로를 남긴다. 계획자, 제안자 포함 멤버 모두 할 수 있다.
                    이미 반응이 있으면 새 값으로 바꾼다. 같은 값을 다시 보내도 오류 없이 그대로다.
                    응답은 바뀐 후보 카드다. 앱은 이 값으로 카드의 좋아요·별로 수를 바꾸면 된다.

                    실패 code
                    - 409 TRIP_CONFIRMED: 확정된 여행
                    - 404 CANDIDATE_NOT_FOUND
                    - 404 TRIP_NOT_FOUND, 403 NOT_TRIP_MEMBER
                    - 400 BAD_REQUEST: type이 없거나 LIKE·DISLIKE가 아님
                    """)
    @PutMapping("/candidates/{candidateId}/reaction")
    public CandidateResponse react(@AuthenticationPrincipal Long memberId, @PathVariable Long tripId,
                                   @PathVariable Long candidateId, @Valid @RequestBody ReactionRequest request) {
        return CandidateController.toResponse(reactionService.react(memberId, tripId, candidateId, request.type()));
    }

    @Operation(
            summary = "반응 취소",
            description = """
                    내 반응을 지워서 아무것도 안 누른 상태로 돌린다. 이 후보는 다시 '응답 안 함'이 된다.
                    반응이 없는데 불러도 오류 없이 그대로다.

                    실패 code
                    - 409 TRIP_CONFIRMED: 확정된 여행
                    - 404 CANDIDATE_NOT_FOUND
                    - 404 TRIP_NOT_FOUND, 403 NOT_TRIP_MEMBER
                    """)
    @DeleteMapping("/candidates/{candidateId}/reaction")
    public CandidateResponse cancel(@AuthenticationPrincipal Long memberId, @PathVariable Long tripId,
                                    @PathVariable Long candidateId) {
        return CandidateController.toResponse(reactionService.cancel(memberId, tripId, candidateId));
    }

    @Operation(
            summary = "반응 현황",
            description = """
                    반응 현황 탭(4.1~4.3)에서 쓴다.
                    계획자와 동행자 모두 같은 값을 받는다. 멤버별 응답 진행과 후보별 반응을 모두 준다.
                    '다시 보내기' 버튼은 계획자에게만 보여 준다. 여행 상세의 myRole이 PLANNER인지로 가린다.
                    확정된 여행이면 일정에 들어간 후보만 놓고 센다. [지금 배포본] 일정 기능 전이라 모든 후보를 세고 scheduledDays는 빈 배열이다.
                    응답 완료(responded): 후보가 1개 이상이고 그 후보 모두에 반응한 멤버. 후보가 하나도 없으면 아무도 응답 완료가 아니다.
                    members는 여행 상세와 같은 순서(계획자 맨 앞, 나머지는 참여한 순서), candidates는 추가한 순서다.

                    묶음(group) 기준은 반응한 사람만 놓고 센다.
                    - ALL_LIKE: 모두 좋아요, MAJORITY_LIKE: 좋아요가 절반보다 많음, SPLIT: 좋아요와 별로가 같음
                    - DISLIKE: 별로가 절반보다 많음, NONE: 반응 없음 (보여 주지 않음)
                    - 2명 여행에서 '같음/다름'은 ALL_LIKE·DISLIKE(같음), SPLIT(다름)으로 보여 준다

                    실패 code
                    - 404 TRIP_NOT_FOUND, 403 NOT_TRIP_MEMBER
                    """)
    @GetMapping("/reactions")
    public ReactionStatusResponse getStatus(@AuthenticationPrincipal Long memberId, @PathVariable Long tripId) {
        ReactionStatus status = reactionService.getStatus(memberId, tripId);
        List<MemberProgressResponse> members = status.members().stream()
                .map(member -> new MemberProgressResponse(member.memberId(), member.nickname(),
                        new ProfileResponse(member.profileIcon()), member.reactedCount(), member.responded()))
                .toList();
        List<CandidateReactionResponse> candidates = status.candidates().stream()
                .map(candidate -> new CandidateReactionResponse(candidate.candidateId(), candidate.name(),
                        candidate.scheduledDays(), candidate.likeCount(), candidate.dislikeCount(), candidate.group(),
                        candidate.reactions().stream()
                                .map(reaction -> new MemberReactionResponse(reaction.memberId(), reaction.type()))
                                .toList()))
                .toList();
        return new ReactionStatusResponse(status.memberCount(), status.respondedMemberCount(), members, candidates);
    }
}
