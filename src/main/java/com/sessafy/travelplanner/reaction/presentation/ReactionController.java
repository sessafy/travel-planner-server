package com.sessafy.travelplanner.reaction.presentation;

import com.sessafy.travelplanner.candidate.presentation.dto.CandidateResponse;
import com.sessafy.travelplanner.candidate.presentation.dto.SuggesterResponse;
import com.sessafy.travelplanner.config.OpenApiConfig;
import com.sessafy.travelplanner.member.presentation.dto.ProfileResponse;
import com.sessafy.travelplanner.reaction.domain.ReactionGroup;
import com.sessafy.travelplanner.reaction.domain.ReactionType;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// 지금은 iOS와의 API 약속을 보여 주기 위한 가짜 응답이다. 실제 구현은 다음 단계에서 채운다.
@Tag(name = "반응", description = "좋아요/별로 남기기, 바꾸기, 취소, 반응 현황")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
@RestController
@RequestMapping("/trips/{tripId}")
public class ReactionController {

    private static final SuggesterResponse CLOUD = new SuggesterResponse(8L, "여행가는구름");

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
                    """)
    @PutMapping("/candidates/{candidateId}/reaction")
    public CandidateResponse react(
            @PathVariable Long tripId, @PathVariable Long candidateId, @Valid @RequestBody ReactionRequest request) {
        int like = request.type() == ReactionType.LIKE ? 3 : 2;
        int dislike = request.type() == ReactionType.DISLIKE ? 1 : 0;
        return new CandidateResponse(candidateId, "안목해변 카페거리", "강원 강릉시 창해로", "일출 보고 커피 한 잔", CLOUD,
                List.of(1), like, dislike, request.type());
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
    public CandidateResponse cancel(@PathVariable Long tripId, @PathVariable Long candidateId) {
        return new CandidateResponse(candidateId, "안목해변 카페거리", "강원 강릉시 창해로", "일출 보고 커피 한 잔", CLOUD,
                List.of(1), 2, 0, null);
    }

    @Operation(
            summary = "[변경 가능] 반응 현황",
            description = """
                    반응 현황 탭(4.1)에서 쓴다.
                    계획자가 부르면 멤버별 응답 진행과 후보별 반응을 모두 준다.
                    동행자가 부르면 응답 진행(n/m명)만 주고 members, candidates는 null이다. (권한 정책: 동행자는 응답 진행만 본다)
                    확정된 여행이면 일정에 들어간 후보만 놓고 센다.

                    묶음(group) 기준은 반응한 사람만 놓고 센다.
                    - ALL_LIKE: 모두 좋아요, MAJORITY_LIKE: 좋아요가 절반보다 많음, SPLIT: 좋아요와 별로가 같음
                    - DISLIKE: 별로가 절반보다 많음, NONE: 반응 없음 (보여 주지 않음)
                    - 2명 여행에서 '같음/다름'은 ALL_LIKE·DISLIKE(같음), SPLIT(다름)으로 보여 준다

                    변경 가능한 부분: 묶음 기준은 기획에서 아직 '제안' 상태다. 기준이 바뀌어도 서버만 고친다.
                    동행자 화면이 어떻게 생겼는지 확인되면 동행자에게 주는 값이 바뀔 수 있다.

                    실패 code
                    - 404 TRIP_NOT_FOUND, 403 NOT_TRIP_MEMBER
                    """)
    @GetMapping("/reactions")
    public ReactionStatusResponse getStatus(@PathVariable Long tripId) {
        List<MemberProgressResponse> members = List.of(
                new MemberProgressResponse(7L, "노을구름", new ProfileResponse("CORAL", null), 3, true),
                new MemberProgressResponse(8L, "여행가는구름", new ProfileResponse("MINT", "DOG"), 3, true),
                new MemberProgressResponse(9L, "바다구름", new ProfileResponse("SKY", null), 1, false));
        List<CandidateReactionResponse> candidates = List.of(
                new CandidateReactionResponse(11L, "안목해변 카페거리", List.of(1), 3, 0, ReactionGroup.ALL_LIKE,
                        List.of(new MemberReactionResponse(7L, ReactionType.LIKE),
                                new MemberReactionResponse(8L, ReactionType.LIKE),
                                new MemberReactionResponse(9L, ReactionType.LIKE))),
                new CandidateReactionResponse(12L, "경포해변", List.of(1), 1, 1, ReactionGroup.SPLIT,
                        List.of(new MemberReactionResponse(7L, ReactionType.DISLIKE),
                                new MemberReactionResponse(8L, ReactionType.LIKE))),
                new CandidateReactionResponse(13L, "강릉 중앙시장", List.of(), 0, 2, ReactionGroup.DISLIKE,
                        List.of(new MemberReactionResponse(7L, ReactionType.DISLIKE),
                                new MemberReactionResponse(8L, ReactionType.DISLIKE))));
        return new ReactionStatusResponse(3, 2, members, candidates);
    }
}
