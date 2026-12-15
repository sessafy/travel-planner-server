package com.sessafy.travelplanner.auth.domain;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    // 지운 줄 수를 돌려준다. 같은 토큰으로 재발급이 동시에 두 번 와도 DB가 한 요청에만 1을 준다.
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from RefreshToken r where r.tokenHash = :tokenHash")
    int deleteByTokenHash(@Param("tokenHash") String tokenHash);

    // 탈퇴 때 그 회원의 열쇠를 기기 수와 상관없이 모두 지운다. 그러면 어느 기기에서도 재발급을 받을 수 없다.
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from RefreshToken r where r.memberId = :memberId")
    int deleteAllByMemberId(@Param("memberId") Long memberId);
}
