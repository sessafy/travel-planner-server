package com.sessafy.travelplanner.auth.infrastructure.kakao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.common.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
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
        kakaoClient = new KakaoClient(builder.build(), new KakaoProperties(OUR_APP_ID, API_URL));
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
}
