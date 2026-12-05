package cn.guangji.knowledge;

import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/v1/knowledge")
public class KnowledgeController {
 private final ObjectProvider<KnowledgeService> services;
 public KnowledgeController(ObjectProvider<KnowledgeService> services){this.services=services;}
 private ResponseEntity<?> unavailable(){return ResponseEntity.status(503).body(Map.of("message","知识库服务未配置"));}
 private boolean pagination(int page,int pageSize){return page>=1&&page<=100000&&pageSize>=1&&pageSize<=50;}
 private String text(String value,int max){String s=value==null?null:value.strip();if(s!=null&&s.isEmpty())s=null;return s!=null&&s.length()>max?null:s;}
 @GetMapping public ResponseEntity<?> list(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int pageSize,@RequestParam(required=false) String category,@RequestParam(required=false) String keyword){
  var s=services.getIfAvailable();if(s==null)return unavailable();
  if(!pagination(page,pageSize))return ResponseEntity.badRequest().body(Map.of("message","分页参数无效"));
  String c=text(category,40);if(category!=null&&c==null)return ResponseEntity.badRequest().body(Map.of("message","分类过长"));
  String k=text(keyword,100);if(keyword!=null&&k==null)return ResponseEntity.badRequest().body(Map.of("message","关键词过长"));
  return ResponseEntity.ok(s.list(c,k,page,pageSize));
 }
 @GetMapping("/{id}") public ResponseEntity<?> detail(@PathVariable long id){
  if(id<=0)return ResponseEntity.badRequest().body(Map.of("message","条目编号无效"));
  var s=services.getIfAvailable();if(s==null)return unavailable();
  var result=s.detail(id);return result.isEmpty()?ResponseEntity.status(404).body(Map.of("message","条目不存在")):ResponseEntity.ok(result);
 }
}