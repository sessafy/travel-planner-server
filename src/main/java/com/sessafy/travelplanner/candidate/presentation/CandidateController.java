package com.sessafy.travelplanner.candidate.presentation;

import com.sessafy.travelplanner.candidate.domain.CandidateSort;
import com.sessafy.travelplanner.candidate.presentation.dto.CandidateListResponse;
import com.sessafy.travelplanner.candidate.presentation.dto.CandidateRequest;
import com.sessafy.travelplanner.candidate.presentation.dto.CandidateResponse;
import com.sessafy.travelplanner.candidate.presentation.dto.SuggesterResponse;
import com.sessafy.travelplanner.config.OpenApiConfig;
import com.sessafy.travelplanner.reaction.domain.ReactionType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

// 지금은 iOS와의 API 약속을 보여 주기 위한 가짜 응답이다. 실제 구현은 다음 단계에서 채운다.
@Tag(name = "후보", description = "여행지 후보 목록, 추가, 수정, 삭제")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
@RestController
@RequestMapping("/trips/{tripId}/candidates")
public class CandidateController {

    private static final SuggesterResponse CLOUD = new SuggesterResponse(8L, "여행가는구름");
    private static final SuggesterResponse SUNSET = new SuggesterResponse(7L, "노을구름");

    @Operation(
            summary = "후보 목록",
            description = """
                    후보 탭(04), 반응 카드(7.2), 일정에 장소 추가(5.1)에서 쓴다. 멤버 모두 볼 수 있다.
                    sort=ADDED(기본)는 추가한 순서, sort=REACTION은 반응 좋은 순서(좋아요 많은 순 → 별로 적은 순 → 추가한 순)다.
                    확정된 여행이면 일정에 들어간 후보만 주고, 숨긴 개수를 hiddenCandidateCount로 알려 준다.
                    7.2에서 아직 반응하지 않은 후보는 myReaction이 null인 것이다.

                    실패 code
                    - 404 TRIP_NOT_FOUND, 403 NOT_TRIP_MEMBER
                    """)
    @GetMapping
    public CandidateListResponse getCandidates(
            @PathVariable Long tripId,
            @Parameter(description = "정렬. 안 보내면 ADDED") @RequestParam(defaultValue = "ADDED") CandidateSort sort) {
        return new CandidateListResponse(List.of(
                new CandidateResponse(11L, "안목해변 카페거리", "강원 강릉시 창해로", "일출 보고 커피 한 잔", CLOUD,
                        List.of(1), 3, 0, ReactionType.LIKE),
                new CandidateResponse(12L, "경포해변", "강원 강릉시 강문동", null, SUNSET,
                        List.of(1), 1, 1, ReactionType.DISLIKE),
                new CandidateResponse(13L, "강릉 중앙시장", "강원 강릉시 금성로", null, null,
                        List.of(), 0, 2, null)
        ), 0);
    }

    @Operation(
            summary = "[변경 가능] 후보 추가 (직접 입력)",
            description = """
                    멤버 모두 추가할 수 있다. 추가한 사람이 suggester로 남는다.
                    같은 이름의 후보는 막지 않는다. 앱이 가진 후보 목록과 비교해서 "같은 이름의 후보가 이미 있어요"(9.1)를 먼저 띄우고,
                    사용자가 '추가하기'를 누르면 이 API를 부른다.
                    비교 규칙: 장소명만 본다(주소는 안 봄). 띄어쓰기, 영문 대소문자, 특수문자를 무시한다. 예: "강릉 중앙시장"과 "강릉중앙시장!"은 같다.
                    변경 가능한 부분: 글자 수 제한은 기획에 없어 서버가 임시로 정했다.

                    실패 code
                    - 400 BAD_REQUEST: 장소명이 비었거나 글자 수 초과
                    - 409 TRIP_CONFIRMED: 확정된 여행
                    - 404 TRIP_NOT_FOUND, 403 NOT_TRIP_MEMBER
                    """)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CandidateResponse create(@PathVariable Long tripId, @Valid @RequestBody CandidateRequest request) {
        return new CandidateResponse(14L, request.name(), request.address(), request.memo(), SUNSET,
                List.of(), 0, 0, null);
    }

    @Operation(
            summary = "후보 수정",
            description = """
                    계획자만 할 수 있다. 장소명, 주소, 메모를 모두 보낸다. (비우려면 null)

                    실패 code
                    - 400 BAD_REQUEST: 추가와 같음
                    - 403 NOT_TRIP_PLANNER: 계획자가 아님
                    - 409 TRIP_CONFIRMED: 확정된 여행
                    - 404 CANDIDATE_NOT_FOUND: 없거나 이 여행의 후보가 아님
                    - 404 TRIP_NOT_FOUND, 403 NOT_TRIP_MEMBER
                    """)
    @PutMapping("/{candidateId}")
    public CandidateResponse update(
            @PathVariable Long tripId, @PathVariable Long candidateId, @Valid @RequestBody CandidateRequest request) {
        return new CandidateResponse(candidateId, request.name(), request.address(), request.memo(), CLOUD,
                List.of(1), 3, 0, ReactionType.LIKE);
    }

    @Operation(
            summary = "후보 삭제",
            description = """
                    계획자만 할 수 있다. 이 후보의 반응도 지워지고, 일정에 들어 있었다면 일정에서도 빠지며 뒤의 순서가 당겨진다.
                    삭제 확인 창(3.4)의 '포함된 일정'은 scheduledDays, '받은 반응'은 likeCount + dislikeCount로 앱이 보여 준다.

                    실패 code
                    - 403 NOT_TRIP_PLANNER: 계획자가 아님
                    - 409 TRIP_CONFIRMED: 확정된 여행
                    - 404 CANDIDATE_NOT_FOUND
                    - 404 TRIP_NOT_FOUND, 403 NOT_TRIP_MEMBER
                    """)
    @DeleteMapping("/{candidateId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long tripId, @PathVariable Long candidateId) {
    }
}
