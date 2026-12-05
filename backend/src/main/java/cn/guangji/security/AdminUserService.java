package cn.guangji.security;

import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service @Profile("mysql")
public class AdminUserService {
 private final JdbcTemplate db;
 public AdminUserService(JdbcTemplate db) { this.db=db; }
 public Map<String,Object> list(int page,int size,String keyword) {
  String pattern="%"+keyword.replace("\\","\\\\").replace("%","\\%").replace("_","\\_")+"%";
  String where=" WHERE (?='' OR account LIKE ? OR nickname LIKE ?)";
  Long total=db.queryForObject("SELECT COUNT(*) FROM users"+where,Long.class,keyword,pattern,pattern);
  var items=db.queryForList("SELECT id,account,nickname,role,status,created_at AS createdAt FROM users"+where+" ORDER BY id DESC LIMIT ? OFFSET ?",keyword,pattern,pattern,size,(page-1)*size);
  return Map.of("items",items,"page",page,"pageSize",size,"total",total==null?0:total);
 }

 @Transactional
 public String changeStatus(long id,long actor,String status,String reason,String trace) {
  var rows=db.queryForList("SELECT role,status FROM users WHERE id=? FOR UPDATE",id);
  if(rows.isEmpty()) return "NOT_FOUND";
  if(id==actor || "ADMIN".equals(rows.get(0).get("role"))) return "FORBIDDEN";
  if(status.equals(rows.get(0).get("status"))) return "UNCHANGED";
  db.update("UPDATE users SET status=? WHERE id=?",status,id);
  if("DISABLED".equals(status)) db.update("UPDATE user_sessions SET revoked_at=UTC_TIMESTAMP(6) WHERE user_id=? AND revoked_at IS NULL",id);
  db.update("INSERT INTO admin_audit_logs(actor_id,action,target_type,target_id,reason,trace_id) VALUES(?,?,?,?,?,?)",actor,"USER_"+status,"USER",Long.toString(id),reason,trace);
  return null;
 }
 @Transactional public String changeRole(long id,long actor,String role,String reason,String trace){var rows=db.queryForList("SELECT role FROM users WHERE id=? FOR UPDATE",id);if(rows.isEmpty())return "NOT_FOUND";if(id==actor)return "FORBIDDEN";if(role.equals(rows.get(0).get("role")))return "UNCHANGED";db.update("UPDATE users SET role=? WHERE id=?",role,id);db.update("INSERT INTO admin_audit_logs(actor_id,action,target_type,target_id,reason,trace_id) VALUES(?,?,?,?,?,?)",actor,"USER_ROLE_UPDATED","USER",Long.toString(id),reason,trace);return "OK";}

 @Transactional public String create(String account,String password,String nickname,String role,String reason,long actor,String trace) {
  try {
   db.update("INSERT INTO users(account,password_hash,nickname,role,status) VALUES(?,?,?,?,'ACTIVE')",account,Passwords.encode(password),nickname,role);
  } catch (org.springframework.dao.DuplicateKeyException ex) {
   return "EXISTS";
  }
  long id=db.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
  db.update("INSERT INTO admin_audit_logs(actor_id,action,target_type,target_id,reason,trace_id) VALUES(?,?,?,?,?,?)",actor,"USER_CREATED","USER",Long.toString(id),"新建账号（角色 "+role+"）："+reason,trace);
  return "OK:"+id;
 }

}
