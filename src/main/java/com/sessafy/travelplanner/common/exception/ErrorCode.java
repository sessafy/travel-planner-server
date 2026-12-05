package com.sessafy.travelplanner.common.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    INVALID_INPUT(HttpStatus.BAD_REQUEST, "입력값이 올바르지 않습니다."),
    INTERNAL_SERVER_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 오류가 발생했습니다."),

    // 인증
    SOCIAL_AUTH_FAILED(HttpStatus.UNAUTHORIZED, "소셜 로그인 확인에 실패했습니다."),
    TOKEN_EXPIRED(HttpStatus.UNAUTHORIZED, "로그인이 만료되었습니다."),
    INVALID_TOKEN(HttpStatus.UNAUTHORIZED, "유효하지 않은 토큰입니다."),
    WITHDRAWN_MEMBER(HttpStatus.FORBIDDEN, "탈퇴 처리된 계정이에요. 복구는 고객센터로 문의해주세요."),

    // 약관
    TERMS_NOT_AGREED(HttpStatus.FORBIDDEN, "약관 동의가 필요합니다."),
    REQUIRED_TERMS_NOT_AGREED(HttpStatus.BAD_REQUEST, "필수 약관에 모두 동의해야 합니다."),

    // 회원
    DUPLICATE_NICKNAME(HttpStatus.CONFLICT, "이미 사용 중인 닉네임입니다."),

    // 지역
    REGION_NOT_FOUND(HttpStatus.BAD_REQUEST, "없는 지역입니다."),

    // 여행
    INVALID_TRIP_PERIOD(HttpStatus.BAD_REQUEST, "여행 기간이 올바르지 않습니다."),
    TRIP_NOT_FOUND(HttpStatus.NOT_FOUND, "여행을 찾을 수 없습니다."),
    NOT_TRIP_MEMBER(HttpStatus.FORBIDDEN, "이 여행의 멤버가 아닙니다."),
    NOT_TRIP_PLANNER(HttpStatus.FORBIDDEN, "계획자만 할 수 있습니다."),
    TRIP_CONFIRMED(HttpStatus.CONFLICT, "확정된 여행은 바꿀 수 없습니다. 확정을 취소한 뒤 다시 시도해 주세요."),
    PLANNER_CANNOT_LEAVE(HttpStatus.FORBIDDEN, "계획자는 여행에서 나갈 수 없습니다. 여행 삭제만 할 수 있습니다."),

    // 초대·참여
    INVITE_CODE_NOT_FOUND(HttpStatus.NOT_FOUND, "잘못된 초대 링크입니다."),
    TRIP_DELETED(HttpStatus.GONE, "삭제된 여행입니다."),
    TRIP_FULL(HttpStatus.CONFLICT, "참여 인원이 가득 찼어요. (최대 4명)"),

    // 후보·반응
    CANDIDATE_NOT_FOUND(HttpStatus.NOT_FOUND, "후보를 찾을 수 없습니다.");

    private final HttpStatus status;
    private final String message;
}
