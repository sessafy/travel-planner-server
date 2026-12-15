package com.sessafy.travelplanner.member.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// members 표 한 줄 = Member 객체 하나. 표 모양은 V1__create_member_tables.sql이 정하고,
// 이 클래스가 표와 다르면 서버가 켜질 때 JPA 검사(ddl-auto: validate)에서 멈춘다.
@Entity
@Table(name = "members")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JPA가 DB에서 읽어 올 때만 쓰는 빈 생성자
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY) // 번호는 DB가 매긴다
    private Long id;

    @Column(nullable = false, unique = true, length = 13)
    private String nickname;

    // 아이콘 12가지 이름표는 디자인이 정하면 enum으로 바꾼다. 지금은 글자 그대로 둔다.
    @Column(name = "profile_icon", nullable = false, length = 20)
    private String profileIcon;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MemberStatus status;

    private LocalDateTime withdrawnAt;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    private Member(String nickname, String profileIcon, LocalDateTime now) {
        this.nickname = nickname;
        this.profileIcon = profileIcon;
        this.status = MemberStatus.ACTIVE;
        this.createdAt = now;
        this.updatedAt = now;
    }

    // 닉네임, 무작위 단색, 지금 시각은 모두 바깥에서 받는다. 그래야 테스트에서 값을 정해 넣을 수 있다.
    public static Member join(String nickname, String profileIcon, LocalDateTime now) {
        return new Member(nickname, profileIcon, now);
    }

    public boolean isWithdrawn() {
        return status == MemberStatus.WITHDRAWN;
    }

    // 프로필 변경 화면은 닉네임과 아이콘을 한 번에 저장한다. 값 검사(모양, 중복, 아이콘 목록)는 부르기 전에 끝낸다.
    public void changeProfile(String nickname, String profileIcon, LocalDateTime now) {
        this.nickname = nickname;
        this.profileIcon = profileIcon;
        this.updatedAt = now;
    }

    // 탈퇴 표시만 한다. 여행·반응 정리는 탈퇴 기능(8번)에서 함께 만든다.
    public void withdraw(LocalDateTime now) {
        this.status = MemberStatus.WITHDRAWN;
        this.withdrawnAt = now;
        this.updatedAt = now;
    }
}
