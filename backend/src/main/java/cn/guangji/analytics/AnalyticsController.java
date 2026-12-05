package cn.guangji.analytics;

import cn.guangji.security.AuthenticatedUser;
import cn.guangji.security.AuthenticationFilter;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

/** Product analytics: only a fixed event vocabulary is accepted so the table stays queryable. */
@RestController @RequestMapping("/api/v1/events")
public class AnalyticsController {
 private final ObjectProvider<JdbcTemplate> providers;
 private final ObjectMapper json;
 public AnalyticsController(ObjectProvider<JdbcTemplate> providers,ObjectMapper json){this.providers=providers;this.json=json;}
 public record Input(@NotBlank @Pattern(regexp="[A-Z][A-Z0-9_]{2,63}") String name,@Size(max=500) String path,Map<String,Object> meta){}
 private ResponseEntity<?> store(JdbcTemplate db,Long userId,Input input,String path){
  String meta=null;
  if(input.meta()!=null&&!input.meta().isEmpty()){
   try{meta=json.writeValueAsString(input.meta());}catch(Exception ignored){meta=null;}
   if(meta!=null&&meta.length()>1000)meta=null;
  }
  db.update("INSERT INTO analytics_events(user_id,event_name,path,metadata_json) VALUES(?,?,?,?)",userId,input.name(),path,meta);
  return ResponseEntity.status(202).body(Map.of("recorded",true));
 }
 @PostMapping public ResponseEntity<?> track(@Valid @RequestBody Input input,HttpServletRequest request){
  var db=providers.getIfAvailable();if(db==null)return ResponseEntity.status(503).body(Map.of("message","埋点服务未配置"));
  long userId=((AuthenticatedUser)request.getAttribute(AuthenticationFilter.USER)).id();
  return store(db,userId,input,input.path()==null?null:input.path().strip());
 }
 @PostMapping("/share-view") public ResponseEntity<?> shareView(@Valid @RequestBody Input input){
  var db=providers.getIfAvailable();if(db==null)return ResponseEntity.status(503).body(Map.of("message","埋点服务未配置"));
  if(!"SHARE_VIEW".equals(input.name()))return ResponseEntity.badRequest().body(Map.of("message","事件名称无效"));
  return store(db,null,input,"/shared/plans");
 }
}
