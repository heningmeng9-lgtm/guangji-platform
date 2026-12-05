package cn.guangji.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates the first system administrator only when an operator explicitly supplies
 * bootstrap credentials and the database has no administrator yet.  This is an
 * installation-time escape hatch; ordinary administrator creation stays behind
 * the authenticated admin API.
 */
@Component
@Profile("mysql & !e2e")
public class FirstAdminBootstrap implements ApplicationRunner {
 private static final Logger log=LoggerFactory.getLogger(FirstAdminBootstrap.class);
 private final JdbcTemplate db;
 private final String account,password,nickname;

 public FirstAdminBootstrap(JdbcTemplate db,
   @Value("${guangji.bootstrap-admin.account:}") String account,
   @Value("${guangji.bootstrap-admin.password:}") String password,
   @Value("${guangji.bootstrap-admin.nickname:}") String nickname){
  this.db=db;this.account=account==null?"":account.strip();this.password=password==null?"":password;this.nickname=nickname==null?"":nickname.strip();
 }

 @Override @Transactional public void run(ApplicationArguments args){
  Long administrators=db.queryForObject("SELECT COUNT(*) FROM users WHERE role='ADMIN' AND status='ACTIVE'",Long.class);
  if(administrators!=null&&administrators>0)return;
  if(account.isBlank()&&password.isBlank()&&nickname.isBlank()){
   log.warn("No active administrator exists. Set ADMIN_BOOTSTRAP_ACCOUNT, ADMIN_BOOTSTRAP_PASSWORD and ADMIN_BOOTSTRAP_NICKNAME once to initialize one.");
   return;
  }
  if(!account.matches("[A-Za-z0-9_.@-]{4,190}")||password.length()<12||password.length()>128||nickname.isBlank()||nickname.length()>80){
   throw new IllegalStateException("No active administrator exists and bootstrap administrator settings are invalid");
  }
  db.update("INSERT INTO users(account,password_hash,nickname,role,status) VALUES(?,?,?,'ADMIN','ACTIVE')",account,Passwords.encode(password),nickname);
  long id=db.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
  db.update("INSERT INTO admin_audit_logs(actor_id,action,target_type,target_id,reason,trace_id) VALUES(?,?,?,?,?,?)",id,"FIRST_ADMIN_BOOTSTRAPPED","USER",Long.toString(id),"通过受控启动配置创建首位系统管理员","bootstrap");
  // Curated styles are shipped with the product. Attribute their first public
  // publication to the administrator who takes ownership at installation.
  db.update("INSERT INTO content_audit_logs(content_type,content_id,action,actor_id,detail) SELECT 'STYLE',s.id,'STATUS_CHANGED',?,'PUBLISHED' FROM photo_styles s WHERE s.status='PUBLISHED'",id);
  log.info("First system administrator was initialized. Remove bootstrap credentials from the runtime environment now.");
 }
}
