package com.sessafy.travelplanner.region.application;

import com.sessafy.travelplanner.region.domain.Region;
import com.sessafy.travelplanner.region.domain.RegionRepository;
import com.sessafy.travelplanner.region.presentation.dto.RegionGroupResponse;
import com.sessafy.travelplanner.region.presentation.dto.RegionResponse;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RegionService {

    private final RegionRepository regionRepository;

    public RegionService(RegionRepository regionRepository) {
        this.regionRepository = regionRepository;
    }

    // 161개를 시·도별로 묶는다. 이미 정렬해서 읽었으므로 들어온 순서를 지키는 LinkedHashMap에 담으면 된다.
    @Transactional(readOnly = true)
    public List<RegionGroupResponse> getRegions() {
        Map<String, List<RegionResponse>> byGroup = new LinkedHashMap<>();
        for (Region region : regionRepository.findAllOrdered()) {
            byGroup.computeIfAbsent(region.getGroup().getName(), key -> new ArrayList<>()).add(toResponse(region));
        }
        return byGroup.entrySet().stream()
                .map(entry -> new RegionGroupResponse(entry.getKey(), entry.getValue()))
                .toList();
    }

    public static RegionResponse toResponse(Region region) {
        return new RegionResponse(region.getCode(), region.getName(), region.fullName());
    }
}
