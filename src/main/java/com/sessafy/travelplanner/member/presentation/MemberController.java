package com.sessafy.travelplanner.member.presentation;

import com.sessafy.travelplanner.config.OpenApiConfig;
import com.sessafy.travelplanner.member.domain.SocialProvider;
import com.sessafy.travelplanner.member.presentation.dto.MarketingAgreementRequest;
import com.sessafy.travelplanner.member.presentation.dto.MemberResponse;
import com.sessafy.travelplanner.member.presentation.dto.NicknameUpdateRequest;
import com.sessafy.travelplanner.member.presentation.dto.ProfileResponse;
import com.sessafy.travelplanner.member.presentation.dto.ProfileUpdateRequest;
import com.sessafy.travelplanner.member.presentation.dto.WithdrawalRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

// 지금은 iOS와의 API 약속을 보여 주기 위한 가짜 응답이다. 실제 구현은 다음 단계에서 채운다.
@Tag(name = "회원", description = "내 정보, 닉네임·프로필·마케팅 동의 수정, 회원 탈퇴")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
@RestController
@RequestMapping("/members/me")
public class MemberController {

    private static final MemberResponse FAKE_ME = new MemberResponse(
            7L, "설레는고양이284", new ProfileResponse("CORAL", null), SocialProvider.KAKAO, false);

    @Operation(
            summary = "내 정보",
            description = """
                    앱을 실행할 때 로그인 상태 확인과 마이페이지 프로필에 쓴다.

                    실패 code
                    - 401 TOKEN_EXPIRED: access token 만료 → POST /auth/refresh 후 다시 요청
                    - 401 INVALID_TOKEN: 토큰이 없거나 가짜 → 로그인 화면
                    - 403 TERMS_NOT_AGREED: 약관 동의 전이거나 약관이 바뀜 → 약관 동의 화면
                    """)
    @GetMapping
    public MemberResponse getMe() {
        return FAKE_ME;
    }

    @Operation(
            summary = "닉네임 수정",
            description = """
                    실패 code
                    - 400 BAD_REQUEST: 2~13자가 아니거나, 한글·영문·숫자 말고 다른 글자가 있음
                    - 409 DUPLICATE_NICKNAME: 다른 회원이 쓰는 닉네임
                    """)
    @PutMapping("/nickname")
    public MemberResponse updateNickname(@Valid @RequestBody NicknameUpdateRequest request) {
        return new MemberResponse(FAKE_ME.memberId(), request.nickname(), FAKE_ME.profile(), FAKE_ME.provider(), FAKE_ME.marketingAgreed());
    }

    @Operation(
            summary = "[변경 가능] 프로필 캐릭터 바꾸기",
            description = "캐릭터를 고르거나, null을 보내 단색으로 돌아간다. 색은 그대로다. 캐릭터 목록은 디자인이 정하면 확정한다.")
    @PutMapping("/profile")
    public MemberResponse updateProfile(@Valid @RequestBody ProfileUpdateRequest request) {
        ProfileResponse profile = new ProfileResponse(FAKE_ME.profile().color(), request.character());
        return new MemberResponse(FAKE_ME.memberId(), FAKE_ME.nickname(), profile, FAKE_ME.provider(), FAKE_ME.marketingAgreed());
    }

    @Operation(
            summary = "마케팅 정보 수신 동의 바꾸기",
            description = "마이페이지 토글에서 쓴다. 언제든 바꿀 수 있고, 서버는 바꾼 기록(언제, 무엇으로)을 남긴다.")
    @PutMapping("/marketing-agreement")
    public MemberResponse updateMarketingAgreement(@Valid @RequestBody MarketingAgreementRequest request) {
        return new MemberResponse(FAKE_ME.memberId(), FAKE_ME.nickname(), FAKE_ME.profile(), FAKE_ME.provider(), request.agreed());
    }

    @Operation(
            summary = "[변경 가능] 회원 탈퇴",
            description = """
                    탈퇴하면 바로 쓸 수 없게 되고, 30일 동안 보관한 뒤 완전히 삭제한다.
                    30일 안에는 고객센터로 복구를 요청할 수 있고, 같은 소셜 계정으로 다시 가입할 수 없다.
                    서버는 소셜 서비스(카카오, 네이버, Apple)와의 연결도 끊는다.
                    약관 동의 전이어도 부를 수 있다. (약관이 바뀌었을 때 "동의 또는 탈퇴"를 고를 수 있어야 하기 때문)
                    성공하면 앱은 저장된 토큰을 지우고 로그인 화면으로 보낸다.

                    변경 가능한 부분: 탈퇴한 사람의 여행·반응 처리는 기획 답변을 기다리는 중이다. 요청·응답 모양은 바뀌지 않을 예정이다.
                    """)
    @PostMapping("/withdrawal")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdraw(@Valid @RequestBody WithdrawalRequest request) {
    }
}
