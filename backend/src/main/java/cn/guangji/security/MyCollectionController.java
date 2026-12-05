package cn.guangji.security;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/v1/users/me")
public class MyCollectionController {
 private final ObjectProvider<JdbcTemplate> dbs;
 public MyCollectionController(ObjectProvider<JdbcTemplate> dbs){this.dbs=dbs;}
 private long user(HttpServletRequest r){return ((AuthenticatedUser)r.getAttribute(AuthenticationFilter.USER)).id();}
 private boolean invalid(int page,int size){return page<1||page>100000||size<1||size>100;}
 private ResponseEntity<?> unavailable(){return ResponseEntity.status(503).body(Map.of("message","账号服务未配置"));}
 private ResponseEntity<?> bad(){return ResponseEntity.badRequest().body(Map.of("message","分页参数无效"));}
 @GetMapping("/following") public ResponseEntity<?> following(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int pageSize,HttpServletRequest r){
  if(invalid(page,pageSize))return bad();var db=dbs.getIfAvailable();if(db==null)return unavailable();long id=user(r);
  var items=db.queryForList("SELECT u.id,u.nickname,u.bio,u.location,f.created_at AS followedAt FROM user_follows f JOIN users u ON u.id=f.followed_id WHERE f.follower_id=? AND u.status='ACTIVE' ORDER BY f.created_at DESC,u.id DESC LIMIT ? OFFSET ?",id,pageSize,(page-1)*pageSize);
  Long total=db.queryForObject("SELECT COUNT(*) FROM user_follows f JOIN users u ON u.id=f.followed_id WHERE f.follower_id=? AND u.status='ACTIVE'",Long.class,id);
  return ResponseEntity.ok(Map.of("items",items,"page",page,"pageSize",pageSize,"total",total));
 }
 @GetMapping("/favorites") public ResponseEntity<?> favorites(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int pageSize,HttpServletRequest r){
  if(invalid(page,pageSize))return bad();var db=dbs.getIfAvailable();if(db==null)return unavailable();long id=user(r);
  var items=db.queryForList("SELECT p.id,p.title,p.body,p.category,p.topic,p.author_id AS authorId,u.nickname,f.created_at AS favoritedAt FROM post_favorites f JOIN posts p ON p.id=f.post_id JOIN users u ON u.id=p.author_id WHERE f.user_id=? AND p.status='PUBLISHED' AND u.status='ACTIVE' ORDER BY f.created_at DESC,p.id DESC LIMIT ? OFFSET ?",id,pageSize,(page-1)*pageSize);
  Long total=db.queryForObject("SELECT COUNT(*) FROM post_favorites f JOIN posts p ON p.id=f.post_id JOIN users u ON u.id=p.author_id WHERE f.user_id=? AND p.status='PUBLISHED' AND u.status='ACTIVE'",Long.class,id);
  return ResponseEntity.ok(Map.of("items",items,"page",page,"pageSize",pageSize,"total",total));
 }
}
