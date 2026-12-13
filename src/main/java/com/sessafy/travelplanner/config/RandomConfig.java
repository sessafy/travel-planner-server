package com.sessafy.travelplanner.config;

import java.security.SecureRandom;
import java.util.random.RandomGenerator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// 닉네임, 프로필 아이콘처럼 "무작위로 고르는 것"이 쓰는 생성기.
// 여러 요청이 하나를 같이 쓰므로 동시에 써도 안전한 SecureRandom을 쓴다.
// (RandomGenerator.getDefault()가 주는 생성기는 동시에 쓰면 안전하지 않다.)
@Configuration
public class RandomConfig {

    @Bean
    public RandomGenerator randomGenerator() {
        return new SecureRandom();
    }
}
