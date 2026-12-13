package com.sessafy.travelplanner.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// refresh_tokens 표 한 줄 = 기기 하나의 refresh token. 폰과 아이패드는 각자 줄을 가진다.
// 토큰 원문은 저장하지 않고 해시만 저장한다. DB가 새어 나가도 그 값으로는 재발급을 받을 수 없다.
// 회원은 번호만 들고 있다. 재발급과 로그아웃에는 회원 정보가 필요 없어서 Member를 읽지 않게 했다.
@Entity
@Table(name = "refresh_tokens")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long memberId;

    @Column(nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(nullable = false)
    private LocalDateTime expiresAt;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private RefreshToken(Long memberId, String tokenHash, LocalDateTime expiresAt, LocalDateTime now) {
        this.memberId = memberId;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
        this.createdAt = now;
    }

    public static RefreshToken issue(Long memberId, String tokenHash, LocalDateTime expiresAt, LocalDateTime now) {
        return new RefreshToken(memberId, tokenHash, expiresAt, now);
    }

    public boolean isExpired(LocalDateTime now) {
        return !now.isBefore(expiresAt);
    }
}
