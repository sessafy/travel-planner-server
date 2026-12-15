package com.sessafy.travelplanner.auth.infrastructure.kakao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.common.exception.ErrorCode;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;

// 진짜 카카오 대신 가짜 서버(MockRestServiceServer)가 정해 둔 대답을 돌려준다.
class KakaoClientTest {

    private static final String API_URL = "https://kapi.kakao.test";
    private static final long OUR_APP_ID = 12345L;

    private MockRestServiceServer kakaoServer;
    private KakaoClient kakaoClient;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl(API_URL);
        kakaoServer = MockRestServiceServer.bindTo(builder).build();
        kakaoClient = new KakaoClient(builder.build(), new KakaoProperties(OUR_APP_ID, API_URL, "test-admin-key"));
    }

    @Test
    void 우리_앱의_진짜_토큰이면_카카오_회원번호를_돌려준다() {
        kakaoServer.expect(requestTo(API_URL + "/v1/user/access_token_info"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer kakao-token"))
                .andRespond(withSuccess("""
                        {"id": 4012345678, "app_id": 12345, "expires_in": 7199}
                        """, MediaType.APPLICATION_JSON));

        String userId = kakaoClient.fetchUserId("kakao-token");

        assertThat(userId).isEqualTo("4012345678");
        kakaoServer.verify();
    }

    @Test
    void 다른_앱에서_받은_토큰이면_로그인_실패() {
        kakaoServer.expect(requestTo(API_URL + "/v1/user/access_token_info"))
                .andRespond(withSuccess("""
                        {"id": 4012345678, "app_id": 99999, "expires_in": 7199}
                        """, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> kakaoClient.fetchUserId("other-app-token"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.SOCIAL_AUTH_FAILED);
    }

    @Test
    void 카카오가_가짜_또는_만료된_토큰이라고_하면_로그인_실패() {
        kakaoServer.expect(requestTo(API_URL + "/v1/user/access_token_info"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("""
                                {"msg": "this access token does not exist", "code": -401}
                                """));

        assertThatThrownBy(() -> kakaoClient.fetchUserId("fake-token"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.SOCIAL_AUTH_FAILED);
    }

    // ---- 탈퇴 때 연결 끊기 ----
    // 요청 모양은 카카오 문서(카카오 로그인 > REST API > 연결 해제, 어드민 키 방식)를 따랐다.

    @Test
    void 연결_끊기는_어드민_키와_회원번호로_보낸다() {
        kakaoServer.expect(requestTo(API_URL + "/v1/user/unlink"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "KakaoAK test-admin-key"))
                .andExpect(content().formDataContains(Map.of(
                        "target_id_type", "user_id",
                        "target_id", "4012345678")))
                .andRespond(withSuccess("{\"id\": 4012345678}", MediaType.APPLICATION_JSON));

        kakaoClient.unlink("4012345678");

        kakaoServer.verify();
    }

    @Test
    void 연결_끊기를_카카오가_실패하면_던진다() {
        kakaoServer.expect(requestTo(API_URL + "/v1/user/unlink"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThatThrownBy(() -> kakaoClient.unlink("4012345678"))
                .isInstanceOf(HttpServerErrorException.class);
    }
}
