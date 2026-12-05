package cn.guangji;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
@RestController("legacyInspirationController")
@RequestMapping("/api/v1/inspiration")
public class InspirationController {
 private final RestClient client;
 private final String token;
 public InspirationController(@Value("${guangji.ai-url:http://127.0.0.1:8000}") String url,
                              @Value("${guangji.ai-token:}") String token) {
  var factory = new SimpleClientHttpRequestFactory();
  factory.setConnectTimeout(Duration.ofSeconds(3)); factory.setReadTimeout(Duration.ofSeconds(35));
  this.client = RestClient.builder().baseUrl(url).requestFactory(factory).build(); this.token = token;
 }
 public record Request(@NotBlank @Pattern(regexp="inspiration|pose") String kind,
                       @NotBlank @Size(max=500) String scene,
                       @Size(max=100) String style, @Size(max=40) String device) {}
 @PostMapping("/generate")
 public ResponseEntity<Map<String, String>> generate(@Valid @RequestBody Request request) {
  return ResponseEntity.status(410).body(Map.of("message", "请使用 AI 任务接口。"));
 }
}
