package com.sessafy.travelplanner.trip.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 삭제된 여행의 표지. 여행은 진짜로 지우고 초대 코드만 남긴다.
// 옛 초대 링크로 들어오면 "없는 링크"가 아니라 "삭제된 여행"(410)이라고 알려 주려는 것이다.
@Entity
@Table(name = "deleted_trip_codes")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DeletedTripCode {

    @Id
    @Column(name = "invite_code", length = 6)
    private String inviteCode;

    @Column(name = "deleted_at", nullable = false)
    private LocalDateTime deletedAt;

    private DeletedTripCode(String inviteCode, LocalDateTime deletedAt) {
        this.inviteCode = inviteCode;
        this.deletedAt = deletedAt;
    }

    public static DeletedTripCode of(String inviteCode, LocalDateTime deletedAt) {
        return new DeletedTripCode(inviteCode, deletedAt);
    }
}
