package cn.guangji.security;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/v1/users")
public class MeController {
 private final ObjectProvider<JdbcTemplate> jdbc;
 public MeController(ObjectProvider<JdbcTemplate> jdbc) { this.jdbc=jdbc; }
 public record ProfileUpdate(@NotBlank @Size(max=80) String nickname, @Size(max=500) String bio, @Size(max=120) String location, @Size(max=80) String focalLengths, @jakarta.validation.constraints.Min(0) @jakarta.validation.constraints.Max(100) Integer shootingBalance) {}
 @GetMapping("/me") public ResponseEntity<?> me(HttpServletRequest request) {
  var user=(AuthenticatedUser)request.getAttribute(AuthenticationFilter.USER); var db=jdbc.getIfAvailable();
  if(db==null) return ResponseEntity.status(503).body(Map.of("message","账号服务未配置"));
  return ResponseEntity.ok(db.queryForMap("SELECT id,account,nickname,role,bio,location,focal_lengths AS focalLengths,shooting_balance AS shootingBalance FROM users WHERE id=? AND status='ACTIVE'",user.id()));
 }
 @GetMapping("/me/permissions") public ResponseEntity<?> permissions(HttpServletRequest request) {
  var user=(AuthenticatedUser)request.getAttribute(AuthenticationFilter.USER); var db=jdbc.getIfAvailable();
  if(db==null) return ResponseEntity.status(503).body(Map.of("message","账号服务未配置"));
  return ResponseEntity.ok(Map.of("permissions",db.queryForList("SELECT permission FROM user_permissions WHERE user_id=? ORDER BY permission",String.class,user.id())));
 }
 @GetMapping("/{id}") public ResponseEntity<?> publicProfile(@PathVariable long id) {
  var db=jdbc.getIfAvailable(); if(db==null) return ResponseEntity.status(503).body(Map.of("message","账号服务未配置"));
  var rows=db.queryForList("SELECT id,nickname,bio,location FROM users WHERE id=? AND status='ACTIVE'",id);
  return rows.isEmpty() ? ResponseEntity.status(404).body(Map.of("message","用户不存在")) : ResponseEntity.ok(rows.get(0));
 }
 @PatchMapping("/me") public ResponseEntity<?> update(@Valid @RequestBody ProfileUpdate update,HttpServletRequest request) {
  var user=(AuthenticatedUser)request.getAttribute(AuthenticationFilter.USER); var db=jdbc.getIfAvailable();
  if(db==null) return ResponseEntity.status(503).body(Map.of("message","账号服务未配置"));
  int changed=db.update("UPDATE users SET nickname=?, bio=?, location=?, focal_lengths=?, shooting_balance=? WHERE id=? AND status='ACTIVE'",update.nickname().strip(),update.bio()==null ? "" : update.bio().strip(),update.location()==null ? "" : update.location().strip(),update.focalLengths()==null ? null : update.focalLengths().strip(),update.shootingBalance(),user.id());
  return changed==1 ? ResponseEntity.ok(Map.of("updated",true)) : ResponseEntity.status(404).body(Map.of("message","用户不存在"));
 }
}
