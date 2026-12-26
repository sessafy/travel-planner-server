package com.sessafy.travelplanner.review.domain;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface ReviewAccountRepository extends JpaRepository<ReviewAccount, Long> {

    // 줄을 잠그고 읽는다. 심사자 두 명이 동시에 처음 로그인해도 회원과 예시 여행이 두 번 만들어지지 않는다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ReviewAccount r where r.id = 1")
    Optional<ReviewAccount> findForUpdate();
}
