package com.sessafy.travelplanner.member.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// social_accounts 표 한 줄. "카카오의 4012345678번 사용자 = 우리 회원 7번"이라는 연결을 담는다.
// 로그인할 때 provider + providerUserId로 이 줄을 찾아서 어느 회원인지 알아낸다.
// apple_refresh_token 칸은 Apple 로그인을 붙일 때 암호화와 함께 추가한다.
@Entity
@Table(name = "social_accounts")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SocialAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 회원 한 명에 소셜 계정 하나(1:1). 소셜 계정 쪽만 회원을 안다(Member에는 연결 칸이 없다).
    // LAZY: 소셜 계정을 읽을 때 회원은 바로 읽지 않고, 실제로 member를 쓸 때 읽는다.
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false, unique = true)
    private Member member;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private SocialProvider provider;

    // 소셜이 준 사용자 고유 ID. 앱이나 다른 회원에게 내보내지 않는다.
    @Column(name = "provider_user_id", nullable = false)
    private String providerUserId;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private SocialAccount(Member member, SocialProvider provider, String providerUserId, LocalDateTime now) {
        this.member = member;
        this.provider = provider;
        this.providerUserId = providerUserId;
        this.createdAt = now;
    }

    public static SocialAccount connect(Member member, SocialProvider provider, String providerUserId,
                                        LocalDateTime now) {
        return new SocialAccount(member, provider, providerUserId, now);
    }
}
