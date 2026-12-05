package cn.guangji;

import cn.guangji.credits.AiModelGateway;
import cn.guangji.credits.AiTaskService;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class SpringAiGatewayTest {
 static final AtomicReference<String> request = new AtomicReference<>();
 static HttpServer server;
 @DynamicPropertySource static void properties(DynamicPropertyRegistry registry) throws Exception {
  server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
  server.createContext("/chat/completions", exchange -> {
   request.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
   byte[] body = ("{\"id\":\"test\",\"object\":\"chat.completion\",\"created\":1,\"model\":\"test\",\"choices\":[{\"index\":0,\"message\":{\"role\":\"assistant\",\"content\":\"试试侧身站立\"},\"finish_reason\":\"stop\"}],\"usage\":{\"prompt_tokens\":1,\"completion_tokens\":1,\"total_tokens\":2}}").getBytes(StandardCharsets.UTF_8);
   exchange.getResponseHeaders().set("Content-Type", "application/json");
   exchange.sendResponseHeaders(200, body.length);
   try (var out = exchange.getResponseBody()) { out.write(body); }
  });
  server.start();
  registry.add("spring.ai.model.chat", () -> "openai");
  registry.add("spring.ai.openai.api-key", () -> "test-only");
  registry.add("spring.ai.openai.base-url", () -> "http://127.0.0.1:" + server.getAddress().getPort());
  registry.add("guangji.vision-model", () -> "vision-test");
 }
 @Test void sendsImageToVisionModel() {
  gateway.analyze(new AiTaskService.Input("ANALYSIS", "构图", "", "", "a".repeat(64)), new byte[]{1,2,3});
  assertTrue(request.get().contains("vision-test"));
  assertTrue(request.get().contains("AQID"));
  assertTrue(request.get().contains("可观察事实"));
 }
 @Autowired AiModelGateway gateway;
 @Test void sendsPromptAndReadsCompatibleResponse() {
  String result = gateway.generate(new AiTaskService.Input("POSE", "咖啡馆", "自然", "手机"));
  assertEquals("试试侧身站立", result);
  assertTrue(request.get().contains("咖啡馆"));
  assertTrue(request.get().contains("区分推测与建议"));
 }
 @AfterAll static void stop() { if (server != null) server.stop(0); }
}
