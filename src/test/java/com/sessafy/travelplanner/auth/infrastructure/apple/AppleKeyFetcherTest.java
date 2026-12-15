package com.sessafy.travelplanner.auth.infrastructure.apple;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.PublicKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;

// 진짜 Apple 대신 가짜 서버가 대답한다.
// 대답 내용은 2026-12-15에 진짜 https://appleid.apple.com/auth/keys 에서 받은 응답 그대로다(공개키라 비밀이 아니다).
class AppleKeyFetcherTest {

    private static final String API_URL = "https://appleid.apple.test";

    private MockRestServiceServer appleServer;
    private AppleKeyFetcher fetcher;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl(API_URL);
        appleServer = MockRestServiceServer.bindTo(builder).build();
        fetcher = new AppleKeyFetcher(builder.build());
    }

    @Test
    void 진짜_Apple_응답_모양에서_kid별_공개키를_꺼낸다() throws IOException {
        String realAppleResponse = new ClassPathResource("apple/apple-keys.json")
                .getContentAsString(StandardCharsets.UTF_8);
        appleServer.expect(requestTo(API_URL + "/auth/keys"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(realAppleResponse, MediaType.APPLICATION_JSON));

        Map<String, PublicKey> keys = fetcher.fetch();

        assertThat(keys).containsOnlyKeys("8nTlO3M2Bk", "GNCf4J83Oh", "nP41CGTvOz");
        assertThat(keys.get("GNCf4J83Oh")).isInstanceOf(RSAPublicKey.class);
        appleServer.verify();
    }

    @Test
    void Apple_서버_오류는_그대로_던진다() {
        appleServer.expect(requestTo(API_URL + "/auth/keys"))
                .andRespond(withServerError());

        assertThatThrownBy(() -> fetcher.fetch())
                .isInstanceOf(HttpServerErrorException.class);
    }
}
