package com.sessafy.travelplanner.member.domain;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SocialAccountRepository extends JpaRepository<SocialAccount, Long> {

    boolean existsByProviderAndProviderUserId(SocialProvider provider, String providerUserId);
}
