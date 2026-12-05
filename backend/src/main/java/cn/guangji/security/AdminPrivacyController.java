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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** Admin review loop for export/cancellation requests submitted through /privacy. */
@RestController @RequestMapping("/api/v1/admin/privacy-requests") @Profile("mysql")
public class AdminPrivacyController {
 private final JdbcTemplate db;
 public AdminPrivacyController(JdbcTemplate db) { this.db=db; }

 public record Decision(@NotBlank @Pattern(regexp="APPROVE|REJECT",message="处理结果无效") String decision,@NotBlank @Size(max=1000) String reason) {}

 @GetMapping public ResponseEntity<?> list(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int pageSize,@RequestParam(defaultValue="") String status) {
  if(page<1||pageSize<1||pageSize>100) return bad("分页参数无效");
  if(!status.isEmpty()&&!status.matches("PENDING|COMPLETED|REJECTED")) return bad("状态无效");
  String where=status.isEmpty()?"":" WHERE r.status=?";
  Long total=status.isEmpty()?db.queryForObject("SELECT COUNT(*) FROM privacy_requests",Long.class):db.queryForObject("SELECT COUNT(*) FROM privacy_requests WHERE status=?",Long.class,status);
  String sql="SELECT r.id,r.user_id userId,r.request_type requestType,r.status,r.details,r.resolution,r.created_at createdAt,r.processed_at processedAt,u.account,u.nickname FROM privacy_requests r JOIN users u ON u.id=r.user_id"+where+" ORDER BY r.id DESC LIMIT ? OFFSET ?";
  var items=status.isEmpty()?db.queryForList(sql,pageSize,(page-1)*pageSize):db.queryForList(sql,status,pageSize,(page-1)*pageSize);
  return ResponseEntity.ok(Map.of("items",items,"page",page,"pageSize",pageSize,"total",total==null?0:total));
 }

 @PostMapping("/{id}/decide") @Transactional public ResponseEntity<?> decide(@PathVariable long id,@Valid @RequestBody Decision input,HttpServletRequest request) {
  long actor=((AuthenticatedUser)request.getAttribute(AuthenticationFilter.USER)).id();
  var rows=db.queryForList("SELECT r.user_id userId,r.request_type requestType,r.status,u.role,u.status userStatus FROM privacy_requests r JOIN users u ON u.id=r.user_id WHERE r.id=? FOR UPDATE",id);
  if(rows.isEmpty()) return ResponseEntity.notFound().build();
  var row=rows.get(0);
  if(!"PENDING".equals(row.get("status"))) return ResponseEntity.status(409).body(Map.of("message","该申请已处理"));
  long userId=((Number)row.get("userId")).longValue();
  boolean approve="APPROVE".equals(input.decision());
  if(approve&&"DELETE".equals(row.get("requestType"))) {
   if("ADMIN".equals(row.get("role"))) return ResponseEntity.status(409).body(Map.of("message","管理员账号需线下处理注销申请"));
   db.update("UPDATE users SET status='DISABLED' WHERE id=?",userId);
   db.update("UPDATE user_sessions SET revoked_at=UTC_TIMESTAMP(6) WHERE user_id=? AND revoked_at IS NULL",userId);
  }
  String status=approve?"COMPLETED":"REJECTED";
  db.update("UPDATE privacy_requests SET status=?,processed_at=UTC_TIMESTAMP(6),processed_by=?,resolution=? WHERE id=?",status,actor,input.reason().strip(),id);
  db.update("INSERT INTO admin_audit_logs(actor_id,action,target_type,target_id,reason,trace_id) VALUES(?,?,?,?,?,?)",actor,"PRIVACY_REQUEST_"+status,"PRIVACY_REQUEST",Long.toString(id),input.reason().strip(),request.getAttribute(TraceFilter.TRACE_KEY));
  return ResponseEntity.ok(Map.of("status",status,"userId",userId));
 }

 private ResponseEntity<?> bad(String message) { return ResponseEntity.badRequest().body(Map.of("message",message)); }
}
