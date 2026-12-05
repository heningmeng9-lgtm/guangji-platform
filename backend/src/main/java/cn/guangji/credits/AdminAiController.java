package cn.guangji.credits;

import java.util.Map;
import cn.guangji.common.TraceFilter;
import cn.guangji.security.AuthenticatedUser;
import cn.guangji.security.AuthenticationFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/v1/admin/ai")
public class AdminAiController {
 private final ObjectProvider<AdminAiService> services;
 private final ObjectProvider<AiTaskService> tasks;
 private final ObjectProvider<AiTaskRunner> runners;
 public AdminAiController(ObjectProvider<AdminAiService> services,ObjectProvider<AiTaskService> tasks,ObjectProvider<AiTaskRunner> runners){this.services=services;this.tasks=tasks;this.runners=runners;}
 private ResponseEntity<?> unavailable(){return ResponseEntity.status(503).body(Map.of("message","AI 管理服务未配置"));}
 private boolean pagination(int page,int pageSize){return page>=1&&page<=100000&&pageSize>=1&&pageSize<=100;}
 private String text(String value){return value==null||value.isBlank()?null:value.strip();}
 private Long userId(Long value){return value==null||value<=0?null:value;}
 public record TaskAction(@NotBlank @Size(max=1000) String reason){}
 private long actor(HttpServletRequest request){return ((AuthenticatedUser)request.getAttribute(AuthenticationFilter.USER)).id();}
 private String trace(HttpServletRequest request){return (String)request.getAttribute(TraceFilter.TRACE_KEY);}
 @GetMapping("/tasks") public ResponseEntity<?> tasks(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int pageSize,@RequestParam(required=false) String status,@RequestParam(required=false) String kind,@RequestParam(required=false) Long userId){
  var s=services.getIfAvailable();if(s==null)return unavailable();
  if(!pagination(page,pageSize))return ResponseEntity.badRequest().body(Map.of("message","分页参数无效"));
  var st=text(status); if(st!=null&&!st.matches("QUEUED|RUNNING|SUCCEEDED|FAILED|TIMEOUT|CANCELLED"))return ResponseEntity.badRequest().body(Map.of("message","任务状态无效"));
  var kd=text(kind); if(kd!=null&&!kd.matches("METHOD_COMPOSE|METHOD_REVISE|COMPOSITION|PHOTO_ASSISTANT"))return ResponseEntity.badRequest().body(Map.of("message","任务类型无效"));
  return ResponseEntity.ok(s.tasks(page,pageSize,st,kd,userId(userId)));
 }
 @GetMapping("/tasks/{id}") public ResponseEntity<?> task(@PathVariable long id){
  if(id<=0)return ResponseEntity.badRequest().body(Map.of("message","任务编号无效"));
  var s=services.getIfAvailable();if(s==null)return unavailable();
  var result=s.task(id);return result.isEmpty()?ResponseEntity.status(404).body(Map.of("message","任务不存在")):ResponseEntity.ok(result);
 }
 @PostMapping("/tasks/{id}/cancel") public ResponseEntity<?> cancelTask(@PathVariable long id,@Valid @RequestBody TaskAction input,HttpServletRequest request){
  if(id<=0)return ResponseEntity.badRequest().body(Map.of("message","任务编号无效"));
  var service=tasks.getIfAvailable();if(service==null)return unavailable();
  var result=service.cancel(id,actor(request),input.reason().strip(),trace(request));
  if("NOT_FOUND".equals(result))return ResponseEntity.status(404).body(Map.of("message","任务不存在"));
  if("NOT_RUNNING".equals(result))return ResponseEntity.status(409).body(Map.of("message","只有排队中或处理中的任务可以取消"));
  return ResponseEntity.ok(Map.of("id",id,"status","CANCELLED"));
 }
 @PostMapping("/tasks/{id}/retry") public ResponseEntity<?> retryTask(@PathVariable long id,@Valid @RequestBody TaskAction input,HttpServletRequest request){
  if(id<=0)return ResponseEntity.badRequest().body(Map.of("message","任务编号无效"));
  var service=tasks.getIfAvailable();if(service==null)return unavailable();
  var result=service.retry(id,actor(request),input.reason().strip(),trace(request));
  if("NOT_FOUND".equals(result.error()))return ResponseEntity.status(404).body(Map.of("message","任务不存在"));
  if("METHOD_REFERENCE_UNSUPPORTED".equals(result.error()))return ResponseEntity.status(409).body(Map.of("message","请在拍法详情中重新生成参考图"));
  if("IMAGE_UNSUPPORTED".equals(result.error()))return ResponseEntity.status(409).body(Map.of("message","含用户上传图片的任务不能重试，请由用户重新提交"));
  if("NOT_RETRYABLE".equals(result.error()))return ResponseEntity.status(409).body(Map.of("message","只有失败、超时或已取消的任务可以重试"));
  var runner=runners.getIfAvailable();
  if(runner==null||!runner.submit(()->{if(service.start(id)){if("IMAGE_REFERENCE".equals(result.input().kind()))service.generateReference(id,result.input());else service.generate(id,result.input());}})){
   service.settle(id,null,"AI 任务队列繁忙，请联系管理员稍后重试");
   return ResponseEntity.status(503).body(Map.of("message","AI 任务队列繁忙，任务仍为失败状态"));
  }
  return ResponseEntity.ok(Map.of("id",id,"status","QUEUED"));
 }
 @GetMapping("/metrics") public ResponseEntity<?> metrics(){var s=services.getIfAvailable();return s==null?unavailable():ResponseEntity.ok(s.metrics());}
 @GetMapping("/evaluations") public ResponseEntity<?> evaluations(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int pageSize){var s=services.getIfAvailable();if(s==null)return unavailable();if(!pagination(page,pageSize))return ResponseEntity.badRequest().body(Map.of("message","分页参数无效"));return ResponseEntity.ok(s.evaluations(page,pageSize));}
 @GetMapping("/credit-accounts") public ResponseEntity<?> accounts(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int pageSize){
  var s=services.getIfAvailable();if(s==null)return unavailable();
  if(!pagination(page,pageSize))return ResponseEntity.badRequest().body(Map.of("message","分页参数无效"));
  return ResponseEntity.ok(s.accounts(page,pageSize));
 }
 @GetMapping("/credit-ledger") public ResponseEntity<?> ledger(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int pageSize,@RequestParam(required=false) Long userId,@RequestParam(required=false) String eventType){
  var s=services.getIfAvailable();if(s==null)return unavailable();
  if(!pagination(page,pageSize))return ResponseEntity.badRequest().body(Map.of("message","分页参数无效"));
  var et=text(eventType); if(et!=null&&!et.matches("INITIAL_GRANT|INITIAL_BONUS|PURCHASE|REFUND|RESERVE|CONSUME|RELEASE"))return ResponseEntity.badRequest().body(Map.of("message","流水类型无效"));
  return ResponseEntity.ok(s.ledger(page,pageSize,userId(userId),et));
 }
}
