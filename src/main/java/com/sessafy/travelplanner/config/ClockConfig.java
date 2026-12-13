package com.sessafy.travelplanner.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// "지금 시각"을 코드 안에서 직접 만들지 않고 이 시계를 주입받아 쓴다.
// 테스트에서는 고정된 시계(Clock.fixed)를 넣어 "30분 뒤" 같은 상황을 바로 만든다.
// 서비스는 한국에서만 쓰므로 한국 시간 기준이다(여행 종료 판단 등).
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.system(ZoneId.of("Asia/Seoul"));
    }
}
