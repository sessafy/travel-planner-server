package com.sessafy.travelplanner.terms.domain;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface TermsRepository extends JpaRepository<Terms, Long> {

    // 종류(SERVICE, PRIVACY, AGE_14)마다 가장 높은 버전 = 지금 동의받아야 하는 약관.
    @Query("select t from Terms t where t.version = "
            + "(select max(t2.version) from Terms t2 where t2.type = t.type) order by t.id")
    List<Terms> findCurrent();
}
