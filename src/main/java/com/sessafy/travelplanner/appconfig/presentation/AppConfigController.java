package com.sessafy.travelplanner.appconfig.presentation;

import com.sessafy.travelplanner.appconfig.presentation.dto.AppConfigResponse;
import com.sessafy.travelplanner.review.application.ReviewGate;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "앱 설정", description = "앱을 켤 때 한 번 확인하는 값")
@RestController
@EnableConfigurationProperties(AppProperties.class)
public class AppConfigController {

    private final AppProperties appProperties;
    private final ReviewGate reviewGate;

    public AppConfigController(AppProperties appProperties, ReviewGate reviewGate) {
        this.appProperties = appProperties;
        this.reviewGate = reviewGate;
    }

    @Operation(
            summary = "앱 설정 확인",
            description = """
                    앱을 켤 때 로그인 전에 한 번 부른다. 토큰 없이 보낸다.
                    - 내 빌드 < minimumBuild: 강제 업데이트 화면을 보여 준다.
                    - reviewLoginEnabled = true: 로그인 화면에 심사용 로그인 버튼을 보여 준다.

                    호출이 실패하면 심사용 버튼을 숨기고 앱은 그대로 쓰게 한다.

                    실패 code
                    - 400 BAD_REQUEST: build가 숫자가 아님
                    """)
    @GetMapping("/app/config")
    public AppConfigResponse getConfig(
            @Parameter(description = "앱 빌드 번호(CFBundleVersion). 빠뜨리면 reviewLoginEnabled가 항상 false다", example = "12")
            @RequestParam(defaultValue = "0") int build) {
        return new AppConfigResponse(reviewGate.isUnderReview(build), appProperties.minimumBuild());
    }
}
