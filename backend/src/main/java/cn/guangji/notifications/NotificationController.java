package cn.guangji.notifications;

import cn.guangji.security.AuthenticatedUser;
import cn.guangji.security.AuthenticationFilter;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/v1/notifications")
public class NotificationController {
 private final ObjectProvider<JdbcTemplate> providers;
 public NotificationController(ObjectProvider<JdbcTemplate> providers){this.providers=providers;}
 private long user(HttpServletRequest request){return ((AuthenticatedUser)request.getAttribute(AuthenticationFilter.USER)).id();}
 @GetMapping public ResponseEntity<?> list(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="5") int pageSize,HttpServletRequest request){
  var db=providers.getIfAvailable();if(db==null)return ResponseEntity.status(503).body(Map.of("message","通知服务未配置"));
  if(page<1||page>100000||pageSize<1||pageSize>20)return ResponseEntity.badRequest().body(Map.of("message","分页参数无效"));
  long id=user(request);var items=db.queryForList("SELECT id,event_key AS eventKey,title,body,target_path AS targetPath,created_at AS createdAt,read_at AS readAt FROM user_notifications WHERE user_id=? ORDER BY id DESC LIMIT ? OFFSET ?",id,pageSize,(page-1)*pageSize);
  long total=db.queryForObject("SELECT COUNT(*) FROM user_notifications WHERE user_id=?",Long.class,id);
  long unread=db.queryForObject("SELECT COUNT(*) FROM user_notifications WHERE user_id=? AND read_at IS NULL",Long.class,id);
  return ResponseEntity.ok(Map.of("items",items,"page",page,"pageSize",pageSize,"total",total,"unread",unread));
 }
 @GetMapping("/unread-count") public ResponseEntity<?> unreadCount(HttpServletRequest request){
  var db=providers.getIfAvailable();if(db==null)return ResponseEntity.status(503).body(Map.of("message","通知服务未配置"));
  long unread=db.queryForObject("SELECT COUNT(*) FROM user_notifications WHERE user_id=? AND read_at IS NULL",Long.class,user(request));
  return ResponseEntity.ok(Map.of("unread",unread));
 }
 @PostMapping("/{id}/read") public ResponseEntity<?> read(@PathVariable long id,HttpServletRequest request){
  var db=providers.getIfAvailable();if(db==null)return ResponseEntity.status(503).body(Map.of("message","通知服务未配置"));
  long owner=user(request);
  if(!Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM user_notifications WHERE id=? AND user_id=?)",Boolean.class,id,owner)))return ResponseEntity.status(404).body(Map.of("message","通知不存在"));
  db.update("UPDATE user_notifications SET read_at=COALESCE(read_at,UTC_TIMESTAMP(6)) WHERE id=? AND user_id=?",id,owner);
  return ResponseEntity.ok(Map.of("read",true));
 }
 @PostMapping("/read-all") public ResponseEntity<?> readAll(HttpServletRequest request){
  var db=providers.getIfAvailable();if(db==null)return ResponseEntity.status(503).body(Map.of("message","通知服务未配置"));
  int updated=db.update("UPDATE user_notifications SET read_at=COALESCE(read_at,UTC_TIMESTAMP(6)) WHERE user_id=? AND read_at IS NULL",user(request));
  return ResponseEntity.ok(Map.of("updated",updated));
 }
}
