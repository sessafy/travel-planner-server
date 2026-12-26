package com.sessafy.travelplanner.appconfig;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {"swagger.username=test-user", "swagger.password=test-pass", "review.build=12",
        "review.login-id=test-reviewer", "review.login-password=test-review-password", "app.minimum-build=10"})
@AutoConfigureMockMvc
class AppConfigControllerTest {

    @Autowired private MockMvc mockMvc;

    @Test
    void 앱_설정은_토큰_없이_심사_중인_빌드에만_true를_준다() throws Exception {
        mockMvc.perform(get("/app/config").param("build", "12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewLoginEnabled").value(true))
                .andExpect(jsonPath("$.minimumBuild").value(10));
        mockMvc.perform(get("/app/config").param("build", "11"))
                .andExpect(jsonPath("$.reviewLoginEnabled").value(false));
        mockMvc.perform(get("/app/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewLoginEnabled").value(false));
        mockMvc.perform(get("/app/config").param("build", "abc")).andExpect(status().isBadRequest());
    }
}
