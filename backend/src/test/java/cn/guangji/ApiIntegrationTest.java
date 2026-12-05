package cn.guangji;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@SpringBootTest(properties={"guangji.ai-token=", "guangji.ai-url=http://127.0.0.1:1"})
@AutoConfigureMockMvc
class ApiIntegrationTest {
 @Autowired MockMvc mvc;
 @org.springframework.boot.test.mock.mockito.MockBean cn.guangji.security.SessionAuthenticator authenticator;
 @org.junit.jupiter.api.BeforeEach void login() { org.mockito.Mockito.when(authenticator.authenticate("test-token")).thenReturn(java.util.Optional.of(new cn.guangji.security.AuthenticatedUser(1, cn.guangji.security.AuthenticatedUser.Role.USER))); }
 @Test void unauthenticatedRequestRejected() throws Exception { mvc.perform(post("/api/v1/inspiration/generate").contentType(MediaType.APPLICATION_JSON).content("{}" )).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.traceId").isNotEmpty()); }
 @Test void healthEndpoint() throws Exception { mvc.perform(get("/api/v1/status")).andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("ok")); }
 @Test void unavailableAi() throws Exception { mvc.perform(get("/api/v1/status/ai")).andExpect(status().isServiceUnavailable()); }
 @Test void retiredCommunityEndpointIsGone() throws Exception { mvc.perform(get("/api/v1/community/posts")).andExpect(status().isGone()); }
 @Test void unconfiguredGeneration() throws Exception { mvc.perform(post("/api/v1/inspiration/generate").header("Authorization","Bearer test-token").contentType(MediaType.APPLICATION_JSON).content("{\"kind\":\"pose\",\"scene\":\"window\"}")).andExpect(status().isGone()); }
 @Test void invalidGeneration() throws Exception { mvc.perform(post("/api/v1/inspiration/generate").header("Authorization","Bearer test-token").contentType(MediaType.APPLICATION_JSON).content("{\"kind\":\"invalid\",\"scene\":\"\"}")).andExpect(status().isBadRequest()); }
}

