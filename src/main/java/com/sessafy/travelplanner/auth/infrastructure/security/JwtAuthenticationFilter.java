package com.sessafy.travelplanner.auth.infrastructure.security;

import com.sessafy.travelplanner.auth.infrastructure.jwt.JwtProvider;
import com.sessafy.travelplanner.common.exception.BusinessException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

// 검문소 ①: 요청마다 한 번, Authorization 헤더의 출입증(access token)을 확인한다.
// 확인되면 "회원 7번"이라는 이름표(Authentication)를 이 요청에 붙인다. DB는 보지 않는다.
//
// 출입증이 없거나 틀려도 여기서 바로 막지 않는다. 로그인·지역 목록처럼 출입증 없이 쓰는 주소도 있기 때문이다.
// 막는 일은 다음 검문소(권한 검사)가 하고, 그때 왜 틀렸는지(만료/가짜)를 알 수 있게 요청에 적어 둔다.
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    public static final String AUTH_ERROR_ATTRIBUTE = "authErrorCode";
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtProvider jwtProvider;

    public JwtAuthenticationFilter(JwtProvider jwtProvider) {
        this.jwtProvider = jwtProvider;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(BEARER_PREFIX)) {
            String accessToken = header.substring(BEARER_PREFIX.length());
            try {
                Long memberId = jwtProvider.parseMemberId(accessToken);
                // 이름표: principal = 회원 번호. 컨트롤러는 @AuthenticationPrincipal Long memberId로 받는다.
                var authentication = UsernamePasswordAuthenticationToken.authenticated(memberId, null, List.of());
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (BusinessException e) {
                request.setAttribute(AUTH_ERROR_ATTRIBUTE, e.getErrorCode()); // TOKEN_EXPIRED 또는 INVALID_TOKEN
            }
        }
        filterChain.doFilter(request, response);
    }
}
