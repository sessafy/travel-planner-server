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
                    여행 만들기(2.1)의 지역 선택에 쓴다. 전국 161개 지역을 묶음별로 준다.
                    로그인 없이 부를 수 있다. 목록은 거의 바뀌지 않으니 앱이 실행 중에 한 번 받아 두고 써도 된다.
                    검색은 앱이 받은 목록 안에서 한다.

                    지금 가짜 응답은 일부만 들어 있다. 실제 목록은 구현 때 채운다.
                    """)
    @GetMapping
    public List<RegionGroupResponse> getRegions() {
        return List.of(
                new RegionGroupResponse("시 단위", List.of(
                        new RegionResponse("11000", "서울"),
                        new RegionResponse("26000", "부산"),
                        new RegionResponse("29000", "광주"))),
                new RegionGroupResponse("경기", List.of(
                        new RegionResponse("41110", "수원"),
                        new RegionResponse("41610", "경기 광주"))),
                new RegionGroupResponse("강원", List.of(
                        new RegionResponse("51150", "강릉"),
                        new RegionResponse("51820", "강원 고성"))),
                new RegionGroupResponse("경남", List.of(
                        new RegionResponse("48820", "경남 고성"))),
                new RegionGroupResponse("제주", List.of(
                        new RegionResponse("50110", "제주시"),
                        new RegionResponse("50130", "서귀포시")))
        );
    }
}
