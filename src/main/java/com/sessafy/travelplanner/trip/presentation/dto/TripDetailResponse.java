package com.sessafy.travelplanner.trip.presentation.dto;

import com.sessafy.travelplanner.region.presentation.dto.RegionResponse;
import com.sessafy.travelplanner.trip.domain.TripRole;
import com.sessafy.travelplanner.trip.domain.TripStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

// 여행 상세 화면 위쪽 정보. 후보·반응·일정은 탭마다 따로 부른다.
public record TripDetailResponse(
        @Schema(description = "여행 ID", example = "3")
        Long tripId,

        @Schema(description = "여행 이름", example = "강릉 바다 여행")
        String title,

        @Schema(description = "지역")
        RegionResponse region,

        @Schema(description = "시작일", example = "2026-12-24")
        LocalDate startDate,

        @Schema(description = "종료일", example = "2026-12-25")
        LocalDate endDate,

        @Schema(description = "COLLECTING: 의견 받는 중, CONFIRMED: 확정", example = "COLLECTING")
        TripStatus status,

        @Schema(description = "이 여행에서 나의 역할. 계획자만 보이는 버튼(수정, 삭제, 확정 등)을 가릴 때 쓴다", example = "PLANNER")
        TripRole myRole,

        @Schema(description = "초대 코드. 앱이 이 코드를 넣어 초대 링크를 만든다 (링크 복사, 카카오톡 공유). 사용자에게 코드 자체를 보여 주지는 않는다. 여행당 하나이고 만료되지 않으며 재발급도 없다. 여행이 삭제될 때만 링크가 꺼진다. 계획자와 동행자 모두 받는다", example = "XF2KQ7")
        String inviteCode,

        @Schema(description = "최대 인원 (계획자 포함)", example = "4")
        int maxMemberCount,

        @Schema(description = "멤버 목록. 계획자가 맨 앞, 나머지는 참여한 순서")
        List<TripMemberResponse> members
) {
}
