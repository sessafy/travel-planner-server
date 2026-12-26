package com.sessafy.travelplanner.appconfig.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record AppConfigResponse(
        @Schema(description = "true면 로그인 화면에 심사용 로그인 버튼을 보여 준다. 보낸 빌드가 지금 심사 중인 빌드일 때만 true다", example = "false")
        boolean reviewLoginEnabled,

        @Schema(description = "앱을 쓸 수 있는 가장 낮은 빌드 번호. 내 빌드가 이보다 작으면 강제 업데이트 화면을 보여 준다", example = "1")
        int minimumBuild
) {
}
