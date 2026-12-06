package com.sessafy.travelplanner.region.presentation;

import com.sessafy.travelplanner.region.presentation.dto.RegionGroupResponse;
import com.sessafy.travelplanner.region.presentation.dto.RegionResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// 지금은 iOS와의 API 약속을 보여 주기 위한 가짜 응답이다. 161개 전체 목록은 코드표와 대조한 뒤 채운다.
@Tag(name = "지역", description = "여행 지역 목록")
@RestController
@RequestMapping("/regions")
public class RegionController {

    @Operation(
            summary = "지역 목록",
            description = """
                    여행 만들기(03)의 지역 선택에 쓴다. 전국 161개 지역을 시·도별로 묶어서 준다.
                    첫 번째 칸에서 시·도(name)를, 두 번째 칸에서 그 안의 지역(regions)을 고른다.
                    광주광역시와 전라남도는 2026년 7월 통합을 반영해 "전남광주" 하나로 묶는다. (예: 전남광주 광주, 경기 광주)
                    로그인 없이 부를 수 있다. 목록은 거의 바뀌지 않으니 앱이 실행 중에 한 번 받아 두고 써도 된다.

                    지금 가짜 응답은 일부만 들어 있다. 실제 목록은 구현 때 채운다.
                    """)
    @GetMapping
    public List<RegionGroupResponse> getRegions() {
        return List.of(
                new RegionGroupResponse("서울", List.of(
                        new RegionResponse("11000", "서울", "서울"))),
                new RegionGroupResponse("부산", List.of(
                        new RegionResponse("26000", "부산", "부산"))),
                new RegionGroupResponse("경기", List.of(
                        new RegionResponse("41110", "수원", "경기 수원"),
                        new RegionResponse("41610", "광주", "경기 광주"))),
                new RegionGroupResponse("강원", List.of(
                        new RegionResponse("51150", "강릉", "강원 강릉"),
                        new RegionResponse("51820", "고성", "강원 고성"))),
                new RegionGroupResponse("전남광주", List.of(
                        new RegionResponse("29000", "광주", "전남광주 광주"),
                        new RegionResponse("46150", "순천", "전남광주 순천"))),
                new RegionGroupResponse("경남", List.of(
                        new RegionResponse("48820", "고성", "경남 고성"))),
                new RegionGroupResponse("제주", List.of(
                        new RegionResponse("50110", "제주시", "제주 제주시"),
                        new RegionResponse("50130", "서귀포시", "제주 서귀포시")))
        );
    }
}
