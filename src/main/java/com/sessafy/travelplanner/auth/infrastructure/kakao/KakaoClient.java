package com.sessafy.travelplanner.auth.infrastructure.kakao;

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

// 앱이 보낸 카카오 토큰을 카카오에게 직접 보여 주고 "누구 토큰인지" 확인받는다.
// 회원번호는 앱이 보낸 값이 아니라 카카오의 대답에서만 꺼낸다.
@Component
public class KakaoClient {

    private static final String TOKEN_INFO_PATH = "/v1/user/access_token_info";
    private static final String UNLINK_PATH = "/v1/user/unlink";

    private final RestClient kakaoRestClient;
    private final long appId;
    private final String adminKey;

    public KakaoClient(@Qualifier("kakaoRestClient") RestClient kakaoRestClient, KakaoProperties properties) {
        this.kakaoRestClient = kakaoRestClient;
        this.appId = properties.appId();
        this.adminKey = properties.adminKey();
    }

    // 토큰이 진짜이고 우리 앱에서 발급된 것이면 카카오 회원번호를 돌려준다.
    // 가짜·만료 토큰(카카오가 4xx로 답함)이거나 다른 앱의 토큰이면 SOCIAL_AUTH_FAILED.
    // 카카오 서버 오류(5xx)나 시간 초과는 우리가 고칠 수 없는 문제라 그대로 던져서 500으로 응답된다.
    public String fetchUserId(String accessToken) {
        KakaoTokenInfoResponse response = kakaoRestClient.get()
                .uri(TOKEN_INFO_PATH)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .onStatus(HttpStatusCode::is4xxClientError, (request, clientResponse) -> {
                    throw new BusinessException(ErrorCode.SOCIAL_AUTH_FAILED);
                })
                .body(KakaoTokenInfoResponse.class);

        if (response == null || response.id() == null || response.appId() == null) {
            throw new BusinessException(ErrorCode.SOCIAL_AUTH_FAILED);
        }
        // 다른 앱에서 받은 진짜 토큰으로 우리 앱에 로그인하는 것을 막는다.
        if (response.appId() != appId) {
            throw new BusinessException(ErrorCode.SOCIAL_AUTH_FAILED);
        }
        return String.valueOf(response.id());
    }

    // 탈퇴한 회원의 카카오 연결을 끊는다. 사용자 토큰 없이 우리 어드민 키와 회원번호로 끊는다(카카오 문서: 어드민 키 방식).
    // 카카오가 거절하거나(4xx, 5xx) 응답이 없으면 그대로 던진다. 탈퇴를 실패시킬지는 부르는 쪽이 정한다.
    public void unlink(String kakaoUserId) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("target_id_type", "user_id");
        form.add("target_id", kakaoUserId);

        kakaoRestClient.post()
                .uri(UNLINK_PATH)
                .header(HttpHeaders.AUTHORIZATION, "KakaoAK " + adminKey)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .toBodilessEntity();
    }
}
