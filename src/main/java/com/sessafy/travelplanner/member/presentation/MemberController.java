package com.sessafy.travelplanner.member.presentation;

import com.sessafy.travelplanner.config.OpenApiConfig;
import com.sessafy.travelplanner.member.domain.SocialProvider;
import com.sessafy.travelplanner.member.presentation.dto.MemberResponse;
import com.sessafy.travelplanner.member.presentation.dto.NicknameUpdateRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

// 지금은 iOS와의 API 약속을 보여 주기 위한 가짜 응답이다. 실제 구현은 다음 단계에서 채운다.
@Tag(name = "회원", description = "내 정보 조회, 닉네임 수정, 회원 탈퇴")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
@RestController
@RequestMapping("/members/me")
public class MemberController {

    @Operation(
            summary = "내 정보",
            description = """
                    앱을 실행할 때 로그인 상태 확인과 마이페이지 프로필에 쓴다.

                    실패 code
                    - 401 TOKEN_EXPIRED: access token 만료 → POST /auth/refresh 후 다시 요청
                    - 401 INVALID_TOKEN: 토큰이 없거나 가짜 → 로그인 화면
                    - 403 TERMS_NOT_AGREED: 약관 동의 전 → 약관 동의 화면
                    """)
    @GetMapping
    public MemberResponse getMe() {
        return new MemberResponse(7L, "여행자1234", SocialProvider.KAKAO);
    }

    @Operation(
            summary = "닉네임 수정",
            description = """
                    실패 code
                    - 400 BAD_REQUEST: 닉네임이 비어 있음
                    - 409 DUPLICATE_NICKNAME: 다른 회원이 쓰는 닉네임
                    """)
    @PatchMapping
    public MemberResponse updateNickname(@Valid @RequestBody NicknameUpdateRequest request) {
        return new MemberResponse(7L, request.nickname(), SocialProvider.KAKAO);
    }

    @Operation(
            summary = "회원 탈퇴",
            description = """
                    회원 정보, 내가 만든 여행, 내가 남긴 반응을 삭제한다. 약관 동의 기록만 법적 보관을 위해 남긴다.
                    Apple로 가입한 회원은 서버가 Apple 연결 해제도 함께 처리한다.
                    성공하면 앱은 저장된 토큰을 지우고 로그인 화면으로 보낸다.
                    """)
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdraw() {
    }
}
