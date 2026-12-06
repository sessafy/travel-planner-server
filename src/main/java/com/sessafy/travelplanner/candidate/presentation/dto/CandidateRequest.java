package com.sessafy.travelplanner.candidate.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// 여행지 추가(직접 입력)와 수정에 같은 모양을 쓴다. 1차는 장소 검색 없이 직접 입력만 받는다.
public record CandidateRequest(
        @Schema(description = "[변경 가능] 장소명. 필수, 최대 30자 (기획에 길이 제한이 없어 서버가 임시로 정함)", example = "강릉 중앙시장")
        @NotBlank
        @Size(max = 30)
        String name,

        @Schema(description = "[변경 가능] 주소. 선택, 최대 100자", example = "강원 강릉시 금성로", nullable = true)
        @Size(max = 100)
        String address,

        @Schema(description = "[변경 가능] 메모. 선택, 최대 100자", example = "같이 보고 싶은 이유", nullable = true)
        @Size(max = 100)
        String memo
) {
}
