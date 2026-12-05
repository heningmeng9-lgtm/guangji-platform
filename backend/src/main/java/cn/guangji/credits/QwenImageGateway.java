package cn.guangji.credits;

import java.util.Base64;
import java.util.Map;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/** Calls Qwen's image endpoint. The API key stays on the server. */
@Service
public class QwenImageGateway {
 private final RestClient client;
 private final String key;
 private final String model;
 public QwenImageGateway(@Value("${QWEN_IMAGE_BASE_URL:${QWEN_BASE_URL:https://dashscope.aliyuncs.com/compatible-mode/v1}}") String baseUrl,
   @Value("${spring.ai.openai.api-key:}") String key,
   @Value("${QWEN_IMAGE_MODEL:qwen-image-3.0-pro}") String model) {
  var factory=new SimpleClientHttpRequestFactory(); factory.setConnectTimeout(5000); factory.setReadTimeout(120000);
  this.client=RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build(); this.key=key; this.model=model;
 }
 public boolean configured(){return key!=null&&!key.isBlank();}
 public String generate(AiTaskService.Input input) {
  String prompt="摄影灵感参考图，不是社区真实作品。场景："+input.scene()+"。风格与情绪："+input.style()+"。"
   +"生成一张无文字、无水印、无品牌标识的高质感摄影构图参考图；自然真实光线，暖白、米灰、低饱和墨绿的编辑摄影调性。"
   +"不要模仿特定摄影师或公众人物，不要生成可识别的真实人物身份。";
  String url=request(prompt,"1024x1536","url").path("url").asText();
  if(!url.startsWith("https://"))throw new IllegalStateException("AI image response invalid");
  return url;
 }
 public byte[] generateMethodReference(String prompt,int maxBytes) {
  String data=request(prompt,"1024x1024","b64_json").path("b64_json").asText();
  if(data.isBlank()||data.length()>4*((maxBytes+2)/3))throw new IllegalStateException("AI image response invalid");
  byte[] image=Base64.getDecoder().decode(data);
  if(image.length>maxBytes)throw new IllegalStateException("AI image exceeds size limit");
  return image;
 }
 private JsonNode request(String prompt,String size,String format) {
  if(!configured())throw new IllegalStateException("AI image model not configured");
  JsonNode response=client.post().uri("/images/generations")
   .contentType(MediaType.APPLICATION_JSON).header("Authorization","Bearer "+key)
   .body(Map.of("model",model,"prompt",prompt,"n",1,"size",size,"response_format",format,"prompt_extend","url".equals(format)))
   .retrieve().body(JsonNode.class);
  if(response==null)throw new IllegalStateException("AI image response invalid");
  return response.path("data").path(0);
 }
}
