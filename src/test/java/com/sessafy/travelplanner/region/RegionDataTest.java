package com.sessafy.travelplanner.region;

import static org.assertj.core.api.Assertions.assertThat;

import com.sessafy.travelplanner.region.domain.Region;
import com.sessafy.travelplanner.region.domain.RegionRepository;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;

// Flyway V5로 넣은 지역 데이터가 정책과 맞는지 확인한다(테스트용 PostgreSQL 컨테이너).
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class RegionDataTest {

    @Autowired private RegionRepository regionRepository;

    @Test
    void 지역은_161개이고_시도는_16개() {
        List<Region> regions = regionRepository.findAllOrdered();

        assertThat(regions).hasSize(161);
        assertThat(regions.stream().map(region -> region.getGroup().getName()).distinct()).hasSize(16);
    }

    @Test
    void 시도별_개수가_정책과_같다() {
        Map<String, Long> counts = regionRepository.findAllOrdered().stream()
                .collect(Collectors.groupingBy(region -> region.getGroup().getName(), Collectors.counting()));

        assertThat(counts).containsEntry("경기", 31L).containsEntry("강원", 18L).containsEntry("충북", 11L)
                .containsEntry("충남", 15L).containsEntry("전북", 14L).containsEntry("전남광주", 23L)
                .containsEntry("경북", 22L).containsEntry("경남", 18L).containsEntry("제주", 2L)
                .containsEntry("서울", 1L).containsEntry("세종", 1L);
    }

    @Test
    void 전체_이름은_시도를_붙이고_같으면_한_번만() {
        assertThat(fullName("11000")).isEqualTo("서울");
        assertThat(fullName("51150")).isEqualTo("강원 강릉");
        assertThat(fullName("51820")).isEqualTo("강원 고성");
        assertThat(fullName("48820")).isEqualTo("경남 고성");
        assertThat(fullName("41610")).isEqualTo("경기 광주");
        assertThat(fullName("29000")).isEqualTo("전남광주 광주");
        assertThat(fullName("50130")).isEqualTo("제주 서귀포시");
    }

    @Test
    void 군위는_경북에_없다() {
        assertThat(regionRepository.findById("47720")).isEmpty();
    }

    @Test
    void 가장_긴_자동_이름도_15자_안이다() {
        int longest = regionRepository.findAllOrdered().stream()
                .mapToInt(region -> (region.fullName() + " 98박 99일").length())
                .max().orElseThrow();

        assertThat(longest).isLessThanOrEqualTo(15);
    }

    private String fullName(String code) {
        return regionRepository.findWithGroup(code).orElseThrow().fullName();
    }
}
