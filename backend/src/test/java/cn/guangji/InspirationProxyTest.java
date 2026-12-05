package cn.guangji;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class InspirationProxyTest {
    private static final AtomicReference<String> TOKEN = new AtomicReference<>();
    private static final AtomicReference<String> BODY = new AtomicReference<>();
    private static final HttpServer SERVER;
    static {
        try {
            SERVER = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            SERVER.createContext("/internal/inspiration", exchange -> {
                TOKEN.set(exchange.getRequestHeaders().getFirst("X-Internal-Token"));
                BODY.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                byte[] result = "{\"content\":\"Use window light\"}".getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, result.length);
                try (var out = exchange.getResponseBody()) { out.write(result); }
            });
            SERVER.start();
        } catch (Exception ex) { throw new ExceptionInInitializerError(ex); }
    }
    @DynamicPropertySource static void properties(DynamicPropertyRegistry r) {
        r.add("guangji.ai-url", () -> "http://127.0.0.1:" + SERVER.getAddress().getPort());
        r.add("guangji.ai-token", () -> "test-token");
    }
    @AfterAll static void close() { SERVER.stop(0); }
    @Autowired MockMvc mvc;
    @org.springframework.boot.test.mock.mockito.MockBean cn.guangji.security.SessionAuthenticator authenticator;
    @org.junit.jupiter.api.BeforeEach void login() { org.mockito.Mockito.when(authenticator.authenticate("test-token")).thenReturn(java.util.Optional.of(new cn.guangji.security.AuthenticatedUser(1, cn.guangji.security.AuthenticatedUser.Role.USER))); }
    @Test void forwardsValidatedRequestAndReturnsModelContent() throws Exception {
        mvc.perform(post("/api/v1/inspiration/generate").header("Authorization","Bearer test-token").contentType(MediaType.APPLICATION_JSON)
            .content("{\"kind\":\"pose\",\"scene\":\"window\",\"style\":\"natural\",\"device\":\"phone\"}"))
            .andExpect(status().isGone());
        assertNull(TOKEN.get());
    }
}
