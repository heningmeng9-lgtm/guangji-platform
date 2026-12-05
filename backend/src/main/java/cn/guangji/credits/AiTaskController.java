package cn.guangji.credits;

import cn.guangji.security.AuthenticatedUser;
import cn.guangji.security.AuthenticationFilter;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Read-only task polling; product-specific flows own all task creation. */
@RestController @RequestMapping("/api/v1/ai/tasks")
public class AiTaskController {
 private final ObjectProvider<AiTaskService> services;
 public AiTaskController(ObjectProvider<AiTaskService> services){this.services=services;}
 private long user(HttpServletRequest r){return ((AuthenticatedUser)r.getAttribute(AuthenticationFilter.USER)).id();}
 @GetMapping("/{id}") public ResponseEntity<?> get(@PathVariable long id,HttpServletRequest r){var s=services.getIfAvailable();if(s==null)return ResponseEntity.status(503).body(Map.of("message","AI 任务服务未配置"));var result=s.get(user(r),id);return result.isEmpty()?ResponseEntity.status(404).body(Map.of("message","任务不存在")):ResponseEntity.ok(result);}
 @GetMapping("/{id}/history") public ResponseEntity<?> history(@PathVariable long id,HttpServletRequest r){
  var service=services.getIfAvailable();
  if(service==null)return ResponseEntity.status(503).build();
  var task=service.historyDetail(user(r),id);
  return task.isEmpty()?ResponseEntity.status(404).body(Map.of("message","记录不存在或已删除")):ResponseEntity.ok(task);
 }
 @DeleteMapping("/{id}/history") public ResponseEntity<?> deleteHistory(@PathVariable long id,HttpServletRequest r){
  var service=services.getIfAvailable();
  if(service==null)return ResponseEntity.status(503).build();
  if(!service.removeFromHistory(user(r),id))return ResponseEntity.status(409).body(Map.of("message","记录不存在或任务尚未结束"));
  return ResponseEntity.noContent().build();
 }
 @GetMapping public ResponseEntity<?> list(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int pageSize,HttpServletRequest r){if(page<1||page>100000||pageSize<1||pageSize>100)return ResponseEntity.badRequest().body(Map.of("message","分页参数无效"));var s=services.getIfAvailable();return s==null?ResponseEntity.status(503).body(Map.of("message","AI 任务服务未配置")):ResponseEntity.ok(s.list(user(r),page,pageSize));}
}
