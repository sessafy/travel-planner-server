package com.sessafy.travelplanner.candidate.domain;

import com.sessafy.travelplanner.member.domain.Member;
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

// candidates 표 한 줄. 여행지 후보 하나(직접 입력).
@Entity
@Table(name = "candidates")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Candidate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trip_id", nullable = false)
    private Trip trip;

    // 추가한 사람. 여행에서 나가도 남고, 탈퇴하면 비운다(null).
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "suggester_id")
    private Member suggester;

    @Column(nullable = false, length = 30)
    private String name;

    @Column(length = 60)
    private String address;

    @Column(length = 100)
    private String memo;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    private Candidate(Trip trip, Member suggester, String name, String address, String memo, LocalDateTime now) {
        this.trip = trip;
        this.suggester = suggester;
        this.name = name;
        this.address = address;
        this.memo = memo;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public static Candidate suggest(Trip trip, Member suggester, String name, String address, String memo,
                                    LocalDateTime now) {
        return new Candidate(trip, suggester, name, address, memo, now);
    }

    // 수정은 장소명·주소·메모를 모두 바꾼다(비우려면 null). 추가한 사람은 바뀌지 않는다.
    public void change(String name, String address, String memo, LocalDateTime now) {
        this.name = name;
        this.address = address;
        this.memo = memo;
        this.updatedAt = now;
    }
}
