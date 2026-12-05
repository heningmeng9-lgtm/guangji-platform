package cn.guangji;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
@RestController
@RequestMapping("/api/v1/status")
public class StatusController {
 private final boolean aiConfigured;
 public StatusController(@Value("${spring.ai.model.chat:none}") String chatModel,@Value("${spring.ai.openai.api-key:}") String apiKey,@Value("${guangji.vision-model:}") String visionModel) { this.aiConfigured="openai".equalsIgnoreCase(chatModel)&&!apiKey.isBlank()&&!visionModel.isBlank(); }
 @GetMapping public Map<String,String> status() { return Map.of("service", "guangji-backend", "status", "ok"); }
 @GetMapping("/ai") public ResponseEntity<Map<String,String>> ai() { return aiConfigured?ResponseEntity.ok(Map.of("status","configured")):ResponseEntity.status(503).body(Map.of("status","unavailable")); }
}
