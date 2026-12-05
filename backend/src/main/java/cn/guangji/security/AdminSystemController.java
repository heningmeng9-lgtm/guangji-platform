package cn.guangji.security;

import cn.guangji.common.TraceFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

/** Deliberately whitelists non-secret runtime policy values. Secrets stay in deployment configuration. */
@RestController @RequestMapping("/api/v1/admin/system") @Profile("mysql")
public class AdminSystemController {
 private final JdbcTemplate db;
 public AdminSystemController(JdbcTemplate db){this.db=db;}
 public record Setting(@NotBlank @Pattern(regexp="AI_MAX_ATTEMPTS|AI_TIMEOUT_SECONDS|AI_USER_LIMIT_PER_HOUR|AI_API_LIMIT_PER_MINUTE|AI_MAX_CONCURRENT|UPLOAD_RETENTION_DAYS|IMAGE_RETENTION_DAYS") String key,@NotBlank @Size(max=2000) String value){}
 @GetMapping("/settings") public ResponseEntity<?> list(){
  var items=new java.util.ArrayList<Map<String,Object>>(db.queryForList("SELECT setting_key AS `key`,setting_value AS value,updated_by AS updatedBy,updated_at AS updatedAt FROM system_settings ORDER BY setting_key"));
  var present=new java.util.HashSet<String>();items.forEach(item->present.add(String.valueOf(item.get("key"))));
  String[][] defaults={{"AI_MAX_ATTEMPTS","2"},{"AI_TIMEOUT_SECONDS","120"},{"AI_USER_LIMIT_PER_HOUR","20"},{"AI_API_LIMIT_PER_MINUTE","60"},{"AI_MAX_CONCURRENT","4"},{"UPLOAD_RETENTION_DAYS","30"},{"IMAGE_RETENTION_DAYS","30"}};
  for(var item:defaults){if(present.contains(item[0]))continue;var row=new java.util.LinkedHashMap<String,Object>();row.put("key",item[0]);row.put("value",item[1]);row.put("updatedBy",null);row.put("updatedAt",null);items.add(row);}
  items.sort(java.util.Comparator.comparing(row->String.valueOf(row.get("key"))));
  return ResponseEntity.ok(items);
 }
 @PutMapping("/settings") public ResponseEntity<?> save(@Valid @RequestBody Setting input,HttpServletRequest request){
  if(!input.value().matches("[0-9]{1,6}"))return ResponseEntity.badRequest().body(Map.of("message","配置值必须是有效的非负整数"));
  long actor=((AuthenticatedUser)request.getAttribute(AuthenticationFilter.USER)).id();
  db.update("INSERT INTO system_settings(setting_key,setting_value,updated_by) VALUES(?,?,?) ON DUPLICATE KEY UPDATE setting_value=VALUES(setting_value),updated_by=VALUES(updated_by)",input.key(),input.value(),actor);
  db.update("INSERT INTO admin_audit_logs(actor_id,action,target_type,target_id,reason,trace_id) VALUES(?,?,?,?,?,?)",actor,"SYSTEM_SETTING_UPDATED","SYSTEM_SETTING",input.key(),"更新系统策略配置",request.getAttribute(TraceFilter.TRACE_KEY));
  return ResponseEntity.ok(Map.of("updated",true));
 }
 @GetMapping("/audit-logs") public ResponseEntity<?> audit(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="30") int pageSize){
  if(page<1||page>100000||pageSize<1||pageSize>100)return ResponseEntity.badRequest().body(Map.of("message","分页参数无效"));
  var items=db.queryForList("SELECT a.id,a.action,a.target_type AS targetType,a.target_id AS targetId,a.reason,a.trace_id AS traceId,a.created_at AS createdAt,u.account,u.nickname FROM admin_audit_logs a JOIN users u ON u.id=a.actor_id ORDER BY a.id DESC LIMIT ? OFFSET ?",pageSize,(page-1)*pageSize);
  Long total=db.queryForObject("SELECT COUNT(*) FROM admin_audit_logs",Long.class);
  return ResponseEntity.ok(Map.of("items",items,"page",page,"pageSize",pageSize,"total",total==null?0:total));
 }
}
