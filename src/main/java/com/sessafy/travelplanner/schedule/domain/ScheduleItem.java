package com.sessafy.travelplanner.schedule.domain;

import com.sessafy.travelplanner.candidate.domain.Candidate;
import com.sessafy.travelplanner.trip.domain.Trip;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

// schedule_items 표 한 줄. "DAY 1의 2번째는 후보 13(강릉 중앙시장)"
@Entity
@Table(name = "schedule_items")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ScheduleItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trip_id", nullable = false)
    private Trip trip;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidate_id", nullable = false)
    private Candidate candidate;

    @Column(nullable = false)
    private int day;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private ScheduleItem(Trip trip, Candidate candidate, int day, int position, LocalDateTime now) {
        this.trip = trip;
        this.candidate = candidate;
        this.day = day;
        this.position = position;
        this.createdAt = now;
    }

    public static ScheduleItem place(Trip trip, Candidate candidate, int day, int position, LocalDateTime now) {
        return new ScheduleItem(trip, candidate, day, position, now);
    }

    public void moveTo(int position) {
        this.position = position;
    }
}
