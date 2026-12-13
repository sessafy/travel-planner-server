package com.sessafy.travelplanner.member.domain;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SocialAccountRepository extends JpaRepository<SocialAccount, Long> {

    boolean existsByProviderAndProviderUserId(SocialProvider provider, String providerUserId);

    // 로그인할 때는 회원 상태(탈퇴 여부)를 바로 봐야 해서 회원을 같이 읽어 온다(fetch join, 질문 1번).
    @Query("select s from SocialAccount s join fetch s.member "
            + "where s.provider = :provider and s.providerUserId = :providerUserId")
    Optional<SocialAccount> findWithMember(@Param("provider") SocialProvider provider,
                                           @Param("providerUserId") String providerUserId);
}
