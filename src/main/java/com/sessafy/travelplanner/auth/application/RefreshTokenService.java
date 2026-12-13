package com.sessafy.travelplanner.auth.application;

import com.sessafy.travelplanner.auth.domain.RefreshToken;
import com.sessafy.travelplanner.auth.domain.RefreshTokenRepository;
import com.sessafy.travelplanner.auth.infrastructure.jwt.JwtProperties;
import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.common.exception.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// refresh token 발급, 재발급(회전), 로그아웃(무효화).
//
// 회전: 재발급할 때마다 옛 토큰을 지우고 새 토큰을 준다. 새 토큰도 "지금부터 30일"이라
// 30일 안에 한 번이라도 앱을 열면 로그인이 계속 유지된다(2026-12-13 결정, 상한 없음).
// 훔친 토큰은 진짜 사용자와 도둑 중 먼저 쓴 쪽만 살아남아서, 다른 쪽이 끊기며 드러난다.
@Service
public class RefreshTokenService {

    private static final int TOKEN_BYTES = 32;

    private final RefreshTokenRepository refreshTokenRepository;
    private final Duration refreshTokenTtl;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public RefreshTokenService(RefreshTokenRepository refreshTokenRepository, JwtProperties jwtProperties,
                               Clock clock) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.refreshTokenTtl = jwtProperties.refreshTokenTtl();
        this.clock = clock;
    }

    // 로그인·가입 성공 때 부른다. 원문은 앱에 주고, DB에는 해시만 남긴다.
    @Transactional
    public String issue(Long memberId) {
        LocalDateTime now = LocalDateTime.now(clock);
        String token = newToken();
        refreshTokenRepository.save(RefreshToken.issue(memberId, hash(token), now.plus(refreshTokenTtl), now));
        return token;
    }

    // 옛 토큰을 확인하고 지운 뒤 새 토큰을 준다. 없거나 만료됐으면 INVALID_TOKEN(앱은 로그인 화면으로).
    @Transactional
    public RotatedRefreshToken rotate(String oldToken) {
        String oldHash = hash(oldToken);
        RefreshToken saved = refreshTokenRepository.findByTokenHash(oldHash)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_TOKEN));

        // 같은 토큰으로 두 요청이 동시에 와도 지우기는 한 요청만 성공한다(0줄이면 다른 요청이 먼저 썼다).
        // 그래서 한 토큰에서 새 토큰이 두 개 생기지 않는다.
        int deleted = refreshTokenRepository.deleteByTokenHash(oldHash);
        if (deleted == 0 || saved.isExpired(LocalDateTime.now(clock))) {
            throw new BusinessException(ErrorCode.INVALID_TOKEN);
        }
        return new RotatedRefreshToken(saved.getMemberId(), issue(saved.getMemberId()));
    }

    // 로그아웃: 이 기기의 토큰만 지운다. 이미 없어도 성공으로 본다(두 번 눌러도 같은 결과).
    @Transactional
    public void revoke(String token) {
        refreshTokenRepository.deleteByTokenHash(hash(token));
    }

    private String newToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    // SHA-256 해시를 16진수 64글자로. MessageDigest는 여러 요청이 같이 쓰면 안 되어서 매번 새로 만든다.
    private static String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256을 쓸 수 없습니다", e);
        }
    }
}
