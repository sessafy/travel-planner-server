package com.sessafy.travelplanner.trip.domain;

import com.sessafy.travelplanner.region.domain.Region;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// trips 표 한 줄. 지역은 바꿀 수 없어서 바꾸는 메서드가 없다(팀 결정: 바꾸려면 새로 만든다).
// 초대 코드도 영구라 바꾸는 메서드가 없다.
@Entity
@Table(name = "trips")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Trip {

    // 최대 인원(계획자 포함). 응답의 maxMemberCount와 참여 제한에 쓴다.
    public static final int MAX_MEMBER_COUNT = 4;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 15)
    private String title;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "region_code", nullable = false)
    private Region region;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TripStatus status;

    @Column(name = "invite_code", nullable = false, length = 6, unique = true)
    private String inviteCode;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    private Trip(String title, Region region, LocalDate startDate, LocalDate endDate, String inviteCode,
                 LocalDateTime now) {
        this.title = title;
        this.region = region;
        this.startDate = startDate;
        this.endDate = endDate;
        this.status = TripStatus.COLLECTING;
        this.inviteCode = inviteCode;
        this.createdAt = now;
        this.updatedAt = now;
    }

    // 새 여행은 "의견 받는 중"으로 시작한다.
    public static Trip plan(String title, Region region, LocalDate startDate, LocalDate endDate, String inviteCode,
                            LocalDateTime now) {
        return new Trip(title, region, startDate, endDate, inviteCode, now);
    }

    public void changeTitleAndPeriod(String title, LocalDate startDate, LocalDate endDate, LocalDateTime now) {
        this.title = title;
        this.startDate = startDate;
        this.endDate = endDate;
        this.updatedAt = now;
    }

    // 확정과 취소의 조건(계획자, 인원, 빈 일정)은 TripService/ScheduleService가 검사한다.
    public void confirm(LocalDateTime now) {
        this.status = TripStatus.CONFIRMED;
        this.updatedAt = now;
    }

    public void cancelConfirmation(LocalDateTime now) {
        this.status = TripStatus.COLLECTING;
        this.updatedAt = now;
    }

    // 여행 일수. 12/27 ~ 12/29 → 3 (DAY 1 ~ DAY 3)
    public int days() {
        return (int) ChronoUnit.DAYS.between(startDate, endDate) + 1;
    }

    public boolean isConfirmed() {
        return status == TripStatus.CONFIRMED;
    }

    // 종료일이 오늘보다 앞이면 끝난 여행이다(한국 시간). 홈의 '끝남' 배지와 정렬에 쓴다.
    public boolean isEndedOn(LocalDate today) {
        return endDate.isBefore(today);
    }
}
