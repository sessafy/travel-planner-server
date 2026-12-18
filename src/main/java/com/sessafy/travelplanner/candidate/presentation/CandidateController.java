package com.sessafy.travelplanner.candidate.presentation;

import com.sessafy.travelplanner.candidate.application.CandidateList;
import com.sessafy.travelplanner.candidate.application.CandidateService;
import com.sessafy.travelplanner.candidate.application.CandidateView;
import com.sessafy.travelplanner.candidate.domain.CandidateSort;
import com.sessafy.travelplanner.candidate.presentation.dto.CandidateListResponse;
import com.sessafy.travelplanner.candidate.presentation.dto.CandidateRequest;
import com.sessafy.travelplanner.candidate.presentation.dto.CandidateResponse;
import com.sessafy.travelplanner.candidate.presentation.dto.SuggesterResponse;
import com.sessafy.travelplanner.config.OpenApiConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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

// 후보는 진짜 DB 값이다. 반응 수·내 반응(반응 기능), 일정에 들어간 DAY와 확정 후 숨김(일정 기능)은 그 기능을 만들 때 채운다.
// 모든 API에서 탈퇴했거나 없는 회원의 토큰은 401 INVALID_TOKEN.
@Tag(name = "후보", description = "여행지 후보 목록, 추가, 수정, 삭제")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
@RestController
@RequestMapping("/trips/{tripId}/candidates")
public class CandidateController {

    private final CandidateService candidateService;

    public CandidateController(CandidateService candidateService) {
        this.candidateService = candidateService;
    }

    @Operation(
            summary = "후보 목록",
            description = """
                    후보 탭(04), 반응 카드(7.2), 일정에 장소 추가(5.1)에서 쓴다. 멤버 모두 볼 수 있다.
                    sort=ADDED(기본)는 추가한 순서, sort=REACTION은 반응 좋은 순서(좋아요 많은 순 → 별로 적은 순 → 추가한 순)다.
                    확정된 여행이면 일정에 들어간 후보만 주고, 숨긴 개수를 hiddenCandidateCount로 알려 준다.
                    7.2에서 아직 반응하지 않은 후보는 myReaction이 null인 것이다.
                    [지금 배포본] 반응·일정 기능 전이라 likeCount·dislikeCount는 0, myReaction은 null, scheduledDays는 빈 배열이고,
                    sort=REACTION도 추가한 순서로 준다. 확정 후 숨김도 아직 없다(hiddenCandidateCount 0). 응답 모양은 그대로다.

                    실패 code
                    - 404 TRIP_NOT_FOUND, 403 NOT_TRIP_MEMBER
                    """)
    @GetMapping
    public CandidateListResponse getCandidates(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long tripId,
            @Parameter(description = "정렬. 안 보내면 ADDED") @RequestParam(defaultValue = "ADDED") CandidateSort sort) {
        CandidateList list = candidateService.getCandidates(memberId, tripId, sort);
        return new CandidateListResponse(list.candidates().stream().map(CandidateController::toResponse).toList(),
                list.hiddenCandidateCount());
    }

    @Operation(
            summary = "후보 추가 (직접 입력)",
            description = """
                    멤버 모두 추가할 수 있다. 추가한 사람이 suggester로 남는다.
                    같은 이름의 후보는 막지 않는다. 앱이 가진 후보 목록과 비교해서 "같은 이름의 후보가 이미 있어요"(9.1)를 먼저 띄우고,
                    사용자가 '추가하기'를 누르면 이 API를 부른다.
                    비교 규칙: 장소명만 본다(주소는 안 봄). 띄어쓰기, 영문 대소문자, 특수문자를 무시한다. 예: "강릉 중앙시장"과 "강릉중앙시장!"은 같다.
                    글자 수: 장소명 30자, 주소 60자, 메모 100자. 앞뒤 공백은 지운다. 주소·메모를 공백만 보내면 null로 저장한다.

                    실패 code
                    - 400 BAD_REQUEST: 장소명이 비었거나 글자 수 초과
                    - 409 TRIP_CONFIRMED: 확정된 여행
                    - 404 TRIP_NOT_FOUND, 403 NOT_TRIP_MEMBER
                    - 401 INVALID_TOKEN: 토큰이 없거나 가짜, 또는 탈퇴한 회원의 토큰
                    """)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CandidateResponse create(@AuthenticationPrincipal Long memberId, @PathVariable Long tripId,
                                    @Valid @RequestBody CandidateRequest request) {
        return toResponse(candidateService.create(memberId, tripId, request.name(), request.address(),
                request.memo()));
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
    public CandidateResponse update(@AuthenticationPrincipal Long memberId, @PathVariable Long tripId,
                                    @PathVariable Long candidateId, @Valid @RequestBody CandidateRequest request) {
        return toResponse(candidateService.update(memberId, tripId, candidateId, request.name(), request.address(),
                request.memo()));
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
    public void delete(@AuthenticationPrincipal Long memberId, @PathVariable Long tripId,
                       @PathVariable Long candidateId) {
        candidateService.delete(memberId, tripId, candidateId);
    }

    private static CandidateResponse toResponse(CandidateView candidate) {
        SuggesterResponse suggester = candidate.suggesterId() == null
                ? null
                : new SuggesterResponse(candidate.suggesterId(), candidate.suggesterNickname());
        return new CandidateResponse(candidate.candidateId(), candidate.name(), candidate.address(), candidate.memo(),
                suggester, candidate.scheduledDays(), candidate.likeCount(), candidate.dislikeCount(),
                candidate.myReaction());
    }
}
