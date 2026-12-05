package cn.guangji.knowledge;

import cn.guangji.common.TraceFilter;
import cn.guangji.security.AuthenticationFilter;
import cn.guangji.security.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/v1/admin/knowledge")
public class AdminKnowledgeController {
 private final ObjectProvider<AdminKnowledgeService> services;
 private final ObjectProvider<KnowledgeIndexService> indexes;
 public AdminKnowledgeController(ObjectProvider<AdminKnowledgeService> services,ObjectProvider<KnowledgeIndexService> indexes){this.services=services;this.indexes=indexes;}
 public record Brief(@NotBlank @Size(max=120) String title,@NotBlank @Size(max=40) String category,@Size(max=500) String summary,@NotBlank @Size(max=200000) String content,@Size(max=120) String sourceName,@Size(max=500) String sourceUrl,@Size(max=120) String author,@NotBlank @Size(max=80) String licenseNote) {}
 public record Reason(@NotBlank @Size(max=1000) String reason) {}
 public record Pause(boolean paused) {}
 private ResponseEntity<?> unavailable(){return ResponseEntity.status(503).body(Map.of("message","知识库管理服务未配置"));}
 private ResponseEntity<?> indexUnavailable(){return ResponseEntity.status(503).body(Map.of("message","知识索引服务未配置"));}
 private boolean pagination(int page,int pageSize){return page>=1&&page<=100000&&pageSize>=1&&pageSize<=100;}
 private String text(String value){String s=value==null?null:value.strip();return s==null||s.isEmpty()?null:s;}
 private String trace(HttpServletRequest request){return (String)request.getAttribute(TraceFilter.TRACE_KEY);}
 private ResponseEntity<?> mutation(String result){if("NOT_FOUND".equals(result))return ResponseEntity.status(404).body(Map.of("message","条目不存在"));if("IMMUTABLE".equals(result))return ResponseEntity.status(409).body(Map.of("message","已归档条目不可修改"));if("BAD_STATE".equals(result))return ResponseEntity.status(409).body(Map.of("message","当前状态不允许该操作"));return ResponseEntity.ok(Map.of("updated",true));}
 @GetMapping public ResponseEntity<?> list(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int pageSize,@RequestParam(required=false) String status,@RequestParam(required=false) String category,@RequestParam(required=false) String keyword){
  var s=services.getIfAvailable();if(s==null)return unavailable();
  if(!pagination(page,pageSize))return ResponseEntity.badRequest().body(Map.of("message","分页参数无效"));
  String st=text(status);if(st!=null&&!st.matches("DRAFT|PUBLISHED|ARCHIVED"))return ResponseEntity.badRequest().body(Map.of("message","条目状态无效"));
  String c=text(category);if(c!=null&&c.length()>40)return ResponseEntity.badRequest().body(Map.of("message","分类过长"));
  String k=text(keyword);if(k!=null&&k.length()>100)return ResponseEntity.badRequest().body(Map.of("message","关键词过长"));
  return ResponseEntity.ok(s.list(st,c,k,page,pageSize));
 }
 @GetMapping("/{id}") public ResponseEntity<?> detail(@PathVariable long id){
  if(id<=0)return ResponseEntity.badRequest().body(Map.of("message","条目编号无效"));
  var s=services.getIfAvailable();if(s==null)return unavailable();
  var result=s.detail(id);return result.isEmpty()?ResponseEntity.status(404).body(Map.of("message","条目不存在")):ResponseEntity.ok(result);
 }
 @PostMapping public ResponseEntity<?> create(@Valid @RequestBody Brief input,HttpServletRequest request){
  var s=services.getIfAvailable();if(s==null)return unavailable();
  var actor=(AuthenticatedUser)request.getAttribute(AuthenticationFilter.USER);
  long id=s.create(actor.id(),input,trace(request));
  return ResponseEntity.ok(Map.of("id",id,"version",1,"status","DRAFT"));
 }
 @PutMapping("/{id}") public ResponseEntity<?> update(@PathVariable long id,@Valid @RequestBody Brief input,HttpServletRequest request){
  if(id<=0)return ResponseEntity.badRequest().body(Map.of("message","条目编号无效"));
  var s=services.getIfAvailable();if(s==null)return unavailable();
  var actor=(AuthenticatedUser)request.getAttribute(AuthenticationFilter.USER);
  String result=s.update(actor.id(),id,input,trace(request));
  if("OK".equals(result)){var index=indexes.getIfAvailable();if(index!=null)index.enqueueIndexIfPublished(id,actor.id(),trace(request));}
  return mutation(result);
 }
 @PostMapping("/{id}/publish") public ResponseEntity<?> publish(@PathVariable long id,@Valid @RequestBody Reason reason,HttpServletRequest request){
  if(id<=0)return ResponseEntity.badRequest().body(Map.of("message","条目编号无效"));
  var s=services.getIfAvailable();if(s==null)return unavailable();
  var actor=(AuthenticatedUser)request.getAttribute(AuthenticationFilter.USER);
  String result=s.publish(actor.id(),id,reason.reason().strip(),trace(request));
  if("OK".equals(result)){var index=indexes.getIfAvailable();if(index!=null)index.enqueueIndexIfPublished(id,actor.id(),trace(request));}
  return mutation(result);
 }
 @PostMapping("/{id}/archive") public ResponseEntity<?> archive(@PathVariable long id,@Valid @RequestBody Reason reason,HttpServletRequest request){
  if(id<=0)return ResponseEntity.badRequest().body(Map.of("message","条目编号无效"));
  var s=services.getIfAvailable();if(s==null)return unavailable();
  var actor=(AuthenticatedUser)request.getAttribute(AuthenticationFilter.USER);
  String result=s.archive(actor.id(),id,reason.reason().strip(),trace(request));
  if("OK".equals(result)){var index=indexes.getIfAvailable();if(index!=null)index.enqueueDelete(id,actor.id(),trace(request));}
  return mutation(result);
 }
 @PostMapping("/{id}/index") public ResponseEntity<?> index(@PathVariable long id,HttpServletRequest request){
  if(id<=0)return ResponseEntity.badRequest().body(Map.of("message","条目编号无效"));
  var service=indexes.getIfAvailable();if(service==null)return indexUnavailable();
  var actor=(AuthenticatedUser)request.getAttribute(AuthenticationFilter.USER);
  var result=service.index(id,actor.id(),trace(request));
  if("NOT_FOUND".equals(result.status()))return ResponseEntity.status(404).body(Map.of("message",result.message()));
  if("BAD_STATE".equals(result.status()))return ResponseEntity.status(409).body(Map.of("message",result.message()));
  return ResponseEntity.ok(Map.of("status","QUEUED","jobId",result.message()));
 }
 @PostMapping("/reindex-published") public ResponseEntity<?> reindexPublished(HttpServletRequest request){
  var service=indexes.getIfAvailable();if(service==null)return indexUnavailable();
  var actor=(AuthenticatedUser)request.getAttribute(AuthenticationFilter.USER);
  return ResponseEntity.ok(service.reindexPublished(actor.id(),trace(request)));
 }
 @GetMapping("/index/jobs") public ResponseEntity<?> jobs(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int pageSize,@RequestParam(required=false) String status){
  var service=indexes.getIfAvailable();if(service==null)return indexUnavailable();
  if(!pagination(page,pageSize))return ResponseEntity.badRequest().body(Map.of("message","分页参数无效"));
  String st=text(status);if(st!=null&&!st.matches("QUEUED|RUNNING|SUCCEEDED|PARTIAL|FAILED|CANCELLED"))return ResponseEntity.badRequest().body(Map.of("message","任务状态无效"));
  return ResponseEntity.ok(service.jobs(page,pageSize,st));
 }
 @PostMapping("/index/jobs/{id}/retry") public ResponseEntity<?> retry(@PathVariable long id,HttpServletRequest request){
  if(id<=0)return ResponseEntity.badRequest().body(Map.of("message","任务编号无效"));
  var service=indexes.getIfAvailable();if(service==null)return indexUnavailable();
  var actor=(AuthenticatedUser)request.getAttribute(AuthenticationFilter.USER);
  var result=service.retry(id,actor.id(),trace(request));
  if("NOT_FOUND".equals(result.status()))return ResponseEntity.status(404).body(Map.of("message",result.message()));
  if("BAD_STATE".equals(result.status()))return ResponseEntity.status(409).body(Map.of("message",result.message()));
  return ResponseEntity.ok(Map.of("status","QUEUED","targets",result.message()));
 }
 @PostMapping("/index/pause") public ResponseEntity<?> pause(@RequestBody Pause input,HttpServletRequest request){
  var service=indexes.getIfAvailable();if(service==null)return indexUnavailable();
  var actor=(AuthenticatedUser)request.getAttribute(AuthenticationFilter.USER);
  return ResponseEntity.ok(service.pause(input.paused(),actor.id(),trace(request)));
 }
 @GetMapping("/index/generations") public ResponseEntity<?> generations(){
  var service=indexes.getIfAvailable();if(service==null)return indexUnavailable();
  return ResponseEntity.ok(service.generations());
 }
 @PostMapping("/index/generations") public ResponseEntity<?> createGeneration(HttpServletRequest request){
  var service=indexes.getIfAvailable();if(service==null)return indexUnavailable();
  var actor=(AuthenticatedUser)request.getAttribute(AuthenticationFilter.USER);
  var result=service.startGeneration(actor.id(),trace(request));
  if(result.containsKey("error"))return ResponseEntity.status(409).body(result);
  return ResponseEntity.ok(result);
 }
 @PostMapping("/index/generations/{version}/activate") public ResponseEntity<?> activateGeneration(@PathVariable int version,HttpServletRequest request){
  if(version<=0)return ResponseEntity.badRequest().body(Map.of("message","索引版本无效"));
  var service=indexes.getIfAvailable();if(service==null)return indexUnavailable();
  var actor=(AuthenticatedUser)request.getAttribute(AuthenticationFilter.USER);
  var result=service.activateGeneration(version,actor.id(),trace(request));
  if(result.containsKey("error"))return ResponseEntity.status(409).body(result);
  return ResponseEntity.ok(result);
 }
 @DeleteMapping("/index/generations/{version}") public ResponseEntity<?> dropGeneration(@PathVariable int version,HttpServletRequest request){
  if(version<=0)return ResponseEntity.badRequest().body(Map.of("message","索引版本无效"));
  var service=indexes.getIfAvailable();if(service==null)return indexUnavailable();
  var actor=(AuthenticatedUser)request.getAttribute(AuthenticationFilter.USER);
  var result=service.dropGeneration(version,actor.id(),trace(request));
  if(result.containsKey("error"))return ResponseEntity.status(409).body(result);
  return ResponseEntity.ok(result);
 }
}
