package com.sessafy.travelplanner.trip.domain;

import com.sessafy.travelplanner.member.domain.Member;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// trip_members 표 한 줄. "회원 7번은 여행 3번의 계획자"처럼 여행과 회원을 잇는다.
// 한 여행에 같은 회원은 한 번만 들어간다(DB의 UNIQUE).
@Entity
@Table(name = "trip_members")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TripMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trip_id", nullable = false)
    private Trip trip;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TripRole role;

    // 계획자가 탈퇴할 때 "가장 먼저 참여한 동행자"를 찾는 기준
    @Column(name = "joined_at", nullable = false)
    private LocalDateTime joinedAt;

    private TripMember(Trip trip, Member member, TripRole role, LocalDateTime now) {
        this.trip = trip;
        this.member = member;
        this.role = role;
        this.joinedAt = now;
    }

    public static TripMember planner(Trip trip, Member member, LocalDateTime now) {
        return new TripMember(trip, member, TripRole.PLANNER, now);
    }

    public static TripMember companion(Trip trip, Member member, LocalDateTime now) {
        return new TripMember(trip, member, TripRole.COMPANION, now);
    }

    public boolean isPlanner() {
        return role == TripRole.PLANNER;
    }

    // 계획자가 탈퇴하면 가장 먼저 참여한 동행자가 계획자가 된다(정책).
    public void promoteToPlanner() {
        this.role = TripRole.PLANNER;
    }
}
