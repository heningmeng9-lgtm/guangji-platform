package cn.guangji.knowledge;

import cn.guangji.common.TraceFilter;
import cn.guangji.security.AuthenticatedUser;
import cn.guangji.security.AuthenticationFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/v1/admin/rag")
public class RagEvaluationController {
 private final ObjectProvider<RagEvaluationService> services;
 public RagEvaluationController(ObjectProvider<RagEvaluationService> services){this.services=services;}
 public record SetInput(@NotBlank @Size(max=120) String name,@Size(max=500) String description){}
 public record CaseInput(@NotBlank @Size(max=1000) String question,@NotBlank @Size(max=1000) String expectedKeywords,boolean noAnswer){}
 public record RunInput(@Min(1) long setId,@Min(1) @Max(20) int k){}
 private ResponseEntity<?> unavailable(){return ResponseEntity.status(503).body(Map.of("message","RAG 评估服务未配置"));}
 private long actor(HttpServletRequest request){return ((AuthenticatedUser)request.getAttribute(AuthenticationFilter.USER)).id();}
 private String trace(HttpServletRequest request){return (String)request.getAttribute(TraceFilter.TRACE_KEY);}
 @GetMapping("/sets") public ResponseEntity<?> sets(HttpServletRequest request){
  var s=services.getIfAvailable();if(s==null)return unavailable();
  return ResponseEntity.ok(s.sets(actor(request)));
 }
 @PostMapping("/sets") public ResponseEntity<?> createSet(@Valid @RequestBody SetInput input,HttpServletRequest request){
  var s=services.getIfAvailable();if(s==null)return unavailable();
  return ResponseEntity.ok(Map.of("id",s.createSet(input.name().strip(),input.description()==null?null:input.description().strip(),actor(request))));
 }
 @GetMapping("/sets/{id}/cases") public ResponseEntity<?> cases(@PathVariable long id){
  var s=services.getIfAvailable();if(s==null)return unavailable();
  var result=s.cases(id);return result.isEmpty()?ResponseEntity.status(404).body(Map.of("message","评估集不存在")):ResponseEntity.ok(result);
 }
 @PostMapping("/sets/{id}/cases") public ResponseEntity<?> addCase(@PathVariable long id,@Valid @RequestBody CaseInput input){
  var s=services.getIfAvailable();if(s==null)return unavailable();
  long caseId=s.addCase(id,input.question().strip(),input.expectedKeywords().strip(),input.noAnswer());
  return caseId==0?ResponseEntity.status(404).body(Map.of("message","评估集不存在")):ResponseEntity.ok(Map.of("id",caseId));
 }
 @DeleteMapping("/cases/{id}") public ResponseEntity<?> deleteCase(@PathVariable long id){
  var s=services.getIfAvailable();if(s==null)return unavailable();
  return s.deleteCase(id)?ResponseEntity.ok(Map.of("deleted",true)):ResponseEntity.status(404).body(Map.of("message","用例不存在"));
 }
 @GetMapping("/runs") public ResponseEntity<?> runs(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int pageSize){
  var s=services.getIfAvailable();if(s==null)return unavailable();
  if(page<1||page>100000||pageSize<1||pageSize>100)return ResponseEntity.badRequest().body(Map.of("message","分页参数无效"));
  return ResponseEntity.ok(s.runs(page,pageSize));
 }
 @GetMapping("/runs/{id}") public ResponseEntity<?> run(@PathVariable long id){
  var s=services.getIfAvailable();if(s==null)return unavailable();
  var result=s.run(id);return result.isEmpty()?ResponseEntity.status(404).body(Map.of("message","评估记录不存在")):ResponseEntity.ok(result);
 }
 @PostMapping("/runs") public ResponseEntity<?> start(@Valid @RequestBody RunInput input,HttpServletRequest request){
  var s=services.getIfAvailable();if(s==null)return unavailable();
  var result=s.start(input.setId(),input.k(),actor(request),trace(request));
  if(result.containsKey("error"))return ResponseEntity.status(409).body(result);
  return ResponseEntity.ok(result);
 }
}
