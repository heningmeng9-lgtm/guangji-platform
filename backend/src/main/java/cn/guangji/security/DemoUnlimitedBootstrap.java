package cn.guangji.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Secures the pre-provisioned demonstration account on a fresh installation.
 * It is a normal USER with unlimited AI credits, never an administrator, and
 * runs only once as recorded in the audited database.
 */
@Component
@Profile("mysql & !e2e")
public class DemoUnlimitedBootstrap implements ApplicationRunner {
 private final JdbcTemplate db;
 private final String account,password,nickname;

 public DemoUnlimitedBootstrap(JdbcTemplate db,
   @Value("${guangji.demo-unlimited.account:guangji-demo}") String account,
   @Value("${guangji.demo-unlimited.password:}") String password,
   @Value("${guangji.demo-unlimited.nickname:光迹体验账号}") String nickname) {
  this.db=db; this.account=account==null?"":account.strip(); this.password=password==null?"":password; this.nickname=nickname==null?"":nickname.strip();
 }

 @Override @Transactional public void run(ApplicationArguments args) {
  if (!"guangji-demo".equals(account)) throw new IllegalStateException("Demo unlimited account must remain guangji-demo");
  var rows=db.queryForList("SELECT id FROM users WHERE account=? FOR UPDATE",account);
  Long id;
  if (rows.isEmpty()) {
   requireValidSettings();
   db.update("INSERT INTO users(account,password_hash,nickname,role,status,unlimited_ai_credits) VALUES(?,?,?,'USER','ACTIVE',1)",account,Passwords.encode(password),nickname);
   id=db.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
  } else {
   id=((Number)rows.get(0).get("id")).longValue();
  }
  Long initialized=db.queryForObject("SELECT COUNT(*) FROM admin_audit_logs WHERE action='DEMO_UNLIMITED_BOOTSTRAPPED' AND target_type='USER' AND target_id=?",Long.class,Long.toString(id));
  if (initialized!=null && initialized>0) return;
  requireValidSettings();
  db.update("UPDATE users SET password_hash=?,nickname=?,role='USER',status='ACTIVE',unlimited_ai_credits=1 WHERE id=?",Passwords.encode(password),nickname,id);
  db.update("INSERT INTO admin_audit_logs(actor_id,action,target_type,target_id,reason,trace_id) VALUES(?,?,?,?,?,?)",id,"DEMO_UNLIMITED_BOOTSTRAPPED","USER",Long.toString(id),"受控启动配置初始化无限 AI 额度体验账号","bootstrap");
 }

 private void requireValidSettings() {
  if (password.length()<12 || password.length()>128 || nickname.isBlank() || nickname.length()>80) {
   throw new IllegalStateException("Set DEMO_UNLIMITED_PASSWORD (12-128 chars) and a valid DEMO_UNLIMITED_NICKNAME for guangji-demo before first startup");
  }
 }
}
