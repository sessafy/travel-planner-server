package com.sessafy.travelplanner.region.presentation;

import com.sessafy.travelplanner.region.application.RegionService;
import com.sessafy.travelplanner.region.presentation.dto.RegionGroupResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// 161개 지역은 DB(Flyway V5)에 있다.
@Tag(name = "지역", description = "여행 지역 목록")
@RestController
@RequestMapping("/regions")
public class RegionController {

    private final RegionService regionService;

    public RegionController(RegionService regionService) {
        this.regionService = regionService;
    }

    @Operation(
            summary = "지역 목록",
            description = """
                    여행 만들기(03)의 지역 선택에 쓴다. 전국 161개 지역을 시·도별로 묶어서 준다.
                    첫 번째 칸에서 시·도(name)를, 두 번째 칸에서 그 안의 지역(regions)을 고른다.
                    광주광역시와 전라남도는 2026년 7월 통합을 반영해 "전남광주" 하나로 묶는다. (예: 전남광주 광주, 경기 광주)
                    로그인 없이 부를 수 있다. 목록은 거의 바뀌지 않으니 앱이 실행 중에 한 번 받아 두고 써도 된다.
                    """)
    @GetMapping
    public List<RegionGroupResponse> getRegions() {
        return regionService.getRegions();
    }
}
