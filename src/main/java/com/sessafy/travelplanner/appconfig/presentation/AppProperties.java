package com.sessafy.travelplanner.appconfig.presentation;

import org.springframework.boot.context.properties.ConfigurationProperties;

// application.yaml의 app.* 값. minimumBuild보다 작은 빌드는 업데이트해야 앱을 쓸 수 있다.
@ConfigurationProperties("app")
public record AppProperties(int minimumBuild) {
}
