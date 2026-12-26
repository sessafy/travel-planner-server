package com.sessafy.travelplanner.config;

import com.sessafy.travelplanner.auth.infrastructure.jwt.JwtProvider;
import com.sessafy.travelplanner.auth.infrastructure.security.JwtAuthenticationFilter;
import com.sessafy.travelplanner.auth.infrastructure.security.SecurityErrorResponder;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

// 검문소 규칙. 요청은 주소에 따라 두 줄 중 하나로 간다.
//   1번 줄(Swagger 화면·문서): 아이디·비밀번호(HTTP Basic). 브라우저가 입력 창을 띄운다.
//   2번 줄(나머지 API): 우리 출입증(JWT). 출입증 없이 쓰는 주소만 따로 열어 둔다.
// 세션(서버가 로그인 상태를 기억하는 것)은 쓰지 않는다. 요청마다 출입증만 보고 판단한다.
@Configuration
@EnableConfigurationProperties(SwaggerProperties.class)
public class SecurityConfig {

    private static final String[] SWAGGER_PATHS = {"/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**"};

    @Bean
    @Order(1)
    public SecurityFilterChain swaggerFilterChain(HttpSecurity http) throws Exception {
        return http
                .securityMatcher(SWAGGER_PATHS)
                .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                .httpBasic(Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .build();
    }

    @Bean
    @Order(2)
    public SecurityFilterChain apiFilterChain(HttpSecurity http, JwtProvider jwtProvider,
                                              SecurityErrorResponder errorResponder) throws Exception {
        return http
                // 앱은 쿠키를 쓰지 않고 헤더로 출입증을 보내서 CSRF 공격 대상이 아니다. 로그인 화면·세션도 쓰지 않는다.
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // 출입증 없이 쓰는 주소 (API 약속에서 자물쇠가 없는 것)
                        .requestMatchers(HttpMethod.POST, "/auth/login", "/auth/signup", "/auth/refresh",
                                "/auth/review-login").permitAll()
                        .requestMatchers(HttpMethod.GET, "/terms", "/regions", "/invitations/*", "/app/config").permitAll()
                        .requestMatchers("/error").permitAll()
                        // 나머지는 전부 출입증이 있어야 한다. 아직 가짜 응답인 API도 같다(2026-12-13 결정).
                        .anyRequest().authenticated())
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(errorResponder)
                        .accessDeniedHandler(errorResponder))
                .addFilterBefore(new JwtAuthenticationFilter(jwtProvider), UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    // Swagger 아이디·비밀번호. 서버가 켜질 때 비밀번호를 해시로 바꿔서 메모리에만 둔다.
    @Bean
    public UserDetailsService swaggerUsers(SwaggerProperties properties, PasswordEncoder passwordEncoder) {
        return new InMemoryUserDetailsManager(User.withUsername(properties.username())
                .password(passwordEncoder.encode(properties.password()))
                .roles("SWAGGER")
                .build());
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
