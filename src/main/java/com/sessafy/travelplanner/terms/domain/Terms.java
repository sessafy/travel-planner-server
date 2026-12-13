package com.sessafy.travelplanner.terms.domain;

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

// terms 표 한 줄 = 약관 한 버전. 약관 내용이 바뀌면 줄을 고치지 않고 version을 올린 새 줄을 넣는다.
// 그래야 "이 회원은 2버전에 동의했다"는 기록이 가리키는 약관이 사라지지 않는다.
@Entity
@Table(name = "terms")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Terms {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TermsType type;

    @Column(nullable = false)
    private int version;

    @Column(nullable = false, length = 50)
    private String title;

    @Column(nullable = false)
    private boolean required;

    // 만 14세 확인처럼 따로 볼 내용이 없으면 비어 있다.
    private String contentUrl;

    @Column(nullable = false)
    private LocalDateTime createdAt;
}
