package com.sessafy.travelplanner.auth.infrastructure.naver;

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
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

// 진짜 네이버 대신 가짜 서버(MockRestServiceServer)가 정해 둔 대답을 돌려준다.
// 응답 모양은 네이버 공식 가이드(naver/naver-openapi-guide, ko/login/profile/profile.md)를 따랐다.
class NaverClientTest {

    private static final String API_URL = "https://openapi.naver.test";
    private static final String AUTH_URL = "https://nid.naver.test";

    private MockRestServiceServer naverServer;
    private NaverClient naverClient;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl(API_URL);
        naverServer = MockRestServiceServer.bindTo(builder).build();
        naverClient = new NaverClient(builder.build(), new NaverProperties(API_URL, AUTH_URL, "test-client-id", "test-client-secret"));
    }

    @Test
    void 진짜_토큰이면_네이버_회원_식별자를_돌려준다() {
        naverServer.expect(requestTo(API_URL + "/v1/nid/me"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer naver-token"))
                .andRespond(withSuccess("""
                        {"resultcode": "00", "message": "success",
                         "response": {"id": "aB3xQw9kZt7mLp2cR5vN8yT1uE4oI6pA", "nickname": "minsu"}}
                        """, MediaType.APPLICATION_JSON));

        String userId = naverClient.fetchUserId("naver-token");

        assertThat(userId).isEqualTo("aB3xQw9kZt7mLp2cR5vN8yT1uE4oI6pA");
        naverServer.verify();
    }

    @Test
    void 네이버가_가짜_또는_만료된_토큰이라고_하면_로그인_실패() {
        naverServer.expect(requestTo(API_URL + "/v1/nid/me"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("""
                                {"resultcode": "024", "message": "Authentication failed"}
                                """));

        assertThatThrownBy(() -> naverClient.fetchUserId("fake-token"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.SOCIAL_AUTH_FAILED);
    }

    @Test
    void 성공_코드가_아니거나_식별자가_없으면_로그인_실패() {
        naverServer.expect(requestTo(API_URL + "/v1/nid/me"))
                .andRespond(withSuccess("""
                        {"resultcode": "00", "message": "success", "response": {"id": ""}}
                        """, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> naverClient.fetchUserId("naver-token"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.SOCIAL_AUTH_FAILED);
    }

    // ---- 탈퇴 때 연결 끊기 ----
    // 요청 모양은 네이버 공식 가이드(ko/login/api/api.md 3.3 토큰 폐기 요청)를 따랐다.

    @Test
    void 연결_끊기는_로그인_주소로_키와_사용자_토큰을_보낸다() {
        naverServer.expect(requestTo(AUTH_URL + "/oauth2.0/revoke"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().formDataContains(Map.of(
                        "client_id", "test-client-id",
                        "client_secret", "test-client-secret",
                        "token", "naver-token",
                        "token_type_hint", "access_token")))
                .andRespond(withSuccess()); // 네이버는 성공하면 본문 없이 200

        naverClient.revoke("naver-token");

        naverServer.verify();
    }

    @Test
    void 연결_끊기를_네이버가_거절하면_던진다() {
        naverServer.expect(requestTo(AUTH_URL + "/oauth2.0/revoke"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\": \"unauthorized_client\"}"));

        assertThatThrownBy(() -> naverClient.revoke("naver-token"))
                .isInstanceOf(HttpClientErrorException.class);
    }
}
