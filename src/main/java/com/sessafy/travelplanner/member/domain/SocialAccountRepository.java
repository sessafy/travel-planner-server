package com.sessafy.travelplanner.member.domain;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SocialAccountRepository extends JpaRepository<SocialAccount, Long> {

    boolean existsByProviderAndProviderUserId(SocialProvider provider, String providerUserId);

    // 로그인할 때는 회원 상태(탈퇴 여부)를 바로 봐야 해서 회원을 같이 읽어 온다(fetch join, 질문 1번).
    @Query("select s from SocialAccount s join fetch s.member "
            + "where s.provider = :provider and s.providerUserId = :providerUserId")
    Optional<SocialAccount> findWithMember(@Param("provider") SocialProvider provider,
                                           @Param("providerUserId") String providerUserId);

    // 회원 한 명에 소셜 계정 하나라서 많아야 한 줄이다.
    Optional<SocialAccount> findByMemberId(Long memberId);

    // 탈퇴 때 Apple 연결을 끊는 데 성공하면 더는 필요 없는 Apple 열쇠를 지운다.
    @Modifying
    @Query("update SocialAccount s set s.appleRefreshToken = null where s.id = :id")
    int clearAppleRefreshToken(@Param("id") Long id);
}
