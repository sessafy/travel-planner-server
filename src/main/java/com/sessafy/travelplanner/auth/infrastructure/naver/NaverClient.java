package com.sessafy.travelplanner.auth.infrastructure.naver;

import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.common.exception.ErrorCode;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.util.MultiValueMap;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

// 앱이 보낸 네이버 토큰을 네이버에게 직접 보여 주고 "누구 토큰인지" 확인받는다.
// 회원 식별자는 앱이 보낸 값이 아니라 네이버의 대답에서만 꺼낸다.
//
// 카카오와 달리 네이버는 "이 토큰이 어느 앱에서 발급됐는지"를 알려 주지 않는다.
// 대신 네이버의 식별자는 앱마다 다르다("각 애플리케이션마다 회원 별로 유니크한 값").
// 그래서 다른 앱에서 받은 민수의 토큰을 보내도 우리 앱의 민수 번호가 아니라 그 앱용 번호가 나온다.
// 우리 DB에 없는 번호라 "처음 온 사람"으로 처리될 뿐, 민수 계정에는 들어갈 수 없다(2026-12-13 결정 A).
@Component
public class NaverClient {

    private static final String PROFILE_PATH = "/v1/nid/me";
    private static final String REVOKE_PATH = "/oauth2.0/revoke";
    private static final String SUCCESS_CODE = "00";

    private final RestClient naverRestClient;
    private final NaverProperties properties;

    public NaverClient(@Qualifier("naverRestClient") RestClient naverRestClient, NaverProperties properties) {
        this.naverRestClient = naverRestClient;
        this.properties = properties;
    }

    // 토큰이 진짜면 네이버 회원 식별자(우리 앱 전용)를 돌려준다.
    // 가짜·만료 토큰(네이버가 4xx로 답함)이거나 응답에 식별자가 없으면 SOCIAL_AUTH_FAILED.
    // 네이버 서버 오류(5xx)나 시간 초과는 그대로 던져서 500으로 응답된다(카카오와 같다).
    public String fetchUserId(String accessToken) {
        NaverProfileResponse body = naverRestClient.get()
                .uri(PROFILE_PATH)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .onStatus(HttpStatusCode::is4xxClientError, (request, clientResponse) -> {
                    throw new BusinessException(ErrorCode.SOCIAL_AUTH_FAILED);
                })
                .body(NaverProfileResponse.class);

        if (body == null || !SUCCESS_CODE.equals(body.resultcode())
                || body.response() == null || body.response().id() == null || body.response().id().isBlank()) {
            throw new BusinessException(ErrorCode.SOCIAL_AUTH_FAILED);
        }
        return body.response().id();
    }

    // 탈퇴한 회원의 네이버 연결을 끊는다(네이버 문서: 연동 해제 = Token Revocation).
    // 성공하면 사용자의 "연결된 서비스 관리"에서 우리 앱이 사라진다. 이미 무효인 토큰이어도 네이버는 200으로 답한다.
    // 사용자의 네이버 토큰이 꼭 필요하다. 서버는 네이버 토큰을 저장하지 않으므로 앱이 탈퇴 요청에 담아 보낸다.
    // 주소가 API 주소(openapi)가 아니라 로그인 주소(nid)라서 전체 주소로 보낸다.
    // 거절(4xx, 5xx)이나 응답 없음은 그대로 던진다. 탈퇴를 실패시킬지는 부르는 쪽이 정한다.
    public void revoke(String naverAccessToken) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", properties.clientId());
        form.add("client_secret", properties.clientSecret());
        form.add("token", naverAccessToken);
        form.add("token_type_hint", "access_token");

        naverRestClient.post()
                .uri(properties.authUrl() + REVOKE_PATH)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .toBodilessEntity();
    }
}
