package com.sessafy.travelplanner.member.presentation;

import com.sessafy.travelplanner.config.OpenApiConfig;
import com.sessafy.travelplanner.member.application.MemberInfo;
import com.sessafy.travelplanner.member.application.MemberService;
import com.sessafy.travelplanner.member.application.WithdrawalService;
import com.sessafy.travelplanner.member.presentation.dto.MemberResponse;
import com.sessafy.travelplanner.member.presentation.dto.ProfileResponse;
import com.sessafy.travelplanner.member.presentation.dto.ProfileUpdateRequest;
import com.sessafy.travelplanner.member.presentation.dto.WithdrawalRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

// 내 정보, 프로필 변경, 탈퇴 모두 진짜 DB 값을 쓴다. 탈퇴의 여행·반응 정리는 여행 기능을 만들 때 더한다.
@Tag(name = "회원", description = "내 정보, 프로필(아이콘·닉네임) 수정, 회원 탈퇴")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
@RestController
@RequestMapping("/members/me")
public class MemberController {

    private final MemberService memberService;
    private final WithdrawalService withdrawalService;

    public MemberController(MemberService memberService, WithdrawalService withdrawalService) {
        this.memberService = memberService;
        this.withdrawalService = withdrawalService;
    }

    @Operation(
            summary = "내 정보",
            description = """
                    앱을 실행할 때 로그인 상태 확인과 마이페이지 프로필에 쓴다.

                    실패 code
                    - 401 TOKEN_EXPIRED: access token 만료 → POST /auth/refresh 후 다시 요청
                    - 401 INVALID_TOKEN: 토큰이 없거나 가짜, 또는 탈퇴한 회원의 토큰 → 로그인 화면
                    - 403 TERMS_NOT_AGREED: 약관 동의 전이거나 약관이 바뀜 → 약관 동의 화면
                    """)
    @GetMapping
    public MemberResponse getMe(@AuthenticationPrincipal Long memberId) {
        MemberInfo me = memberService.getMe(memberId);
        return new MemberResponse(me.memberId(), me.nickname(), new ProfileResponse(me.profileIcon()));
    }

    @Operation(
            summary = "프로필 변경 (아이콘·닉네임)",
            description = """
                    프로필 변경 화면(8.6)의 저장 버튼에서 부른다. 닉네임과 아이콘을 한 번에 바꾼다.
                    아이콘은 단색 6가지와 캐릭터 6가지, 모두 12가지 중 하나를 고른다. 이름표는 디자인의 이름 그대로다(icon 칸 설명 참고).
                    바꾸지 않은 값도 지금 값 그대로 보낸다.

                    실패 code
                    - 400 BAD_REQUEST: 닉네임이 2~13자가 아니거나 한글·영문·숫자 말고 다른 글자가 있음, 없는 아이콘
                    - 401 INVALID_TOKEN: 토큰이 없거나 가짜, 또는 탈퇴한 회원의 토큰 → 로그인 화면
                    - 409 DUPLICATE_NICKNAME: 다른 회원이 쓰는 닉네임 (지금 내 닉네임을 그대로 보내는 것은 괜찮다)
                    """)
    @PutMapping("/profile")
    public MemberResponse updateProfile(@AuthenticationPrincipal Long memberId,
                                        @Valid @RequestBody ProfileUpdateRequest request) {
        MemberInfo updated = memberService.updateProfile(memberId, request.nickname(), request.icon());
        return new MemberResponse(updated.memberId(), updated.nickname(), new ProfileResponse(updated.profileIcon()));
    }

    @Operation(
            summary = "회원 탈퇴",
            description = """
                    탈퇴하면 바로 쓸 수 없게 되고, 30일 동안 보관한 뒤 완전히 삭제한다.
                    30일 안에는 고객센터(이메일)로 복구를 요청할 수 있고, 같은 소셜 계정으로 다시 가입할 수 없다.
                    복구하면 닉네임과 프로필 아이콘만 되살아나고, 참여했던 여행과 반응은 돌아오지 않는다.
                    내가 제안한 후보는 남고, 내 반응은 지워진다.
                    내가 계획자인 여행은 동행자가 있으면 가장 먼저 참여한 동행자가 계획자가 되고, 동행자가 없으면 여행이 삭제된다.
                    서버는 소셜 서비스(카카오, 네이버, Apple)와의 연결도 끊는다.
                    약관 동의 전이어도 부를 수 있다. (약관이 바뀌었을 때 "동의 또는 탈퇴"를 고를 수 있어야 하기 때문)
                    성공하면 앱은 저장된 토큰을 지우고 로그인 화면으로 보낸다. (이 회원의 모든 기기의 refresh token도 서버에서 지운다)
                    소셜 연결 끊기가 실패해도(소셜 서버 장애 등) 탈퇴는 성공(204)이다. 서버가 로그를 남기고 따로 처리한다.

                    실패 code
                    - 401 TOKEN_EXPIRED: access token 만료 → POST /auth/refresh 후 다시 요청
                    - 401 INVALID_TOKEN: 토큰이 없거나 가짜, 또는 이미 탈퇴한 회원의 토큰 → 로그인 화면
                    """)
    @PostMapping("/withdrawal")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdraw(@AuthenticationPrincipal Long memberId, @Valid @RequestBody WithdrawalRequest request) {
        withdrawalService.withdraw(memberId, request.naverAccessToken());
    }
}
