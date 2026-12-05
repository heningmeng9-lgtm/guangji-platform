package cn.guangji.security;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Seeds a fixed administrator for the e2e profile only; never active in production. */
@Component @Profile("e2e")
public class E2eAdminSeeder implements ApplicationRunner {
 public static final String ACCOUNT = "e2e_admin";
 public static final String PASSWORD = "GuangjiE2E!2026";
 private final JdbcTemplate db;
 public E2eAdminSeeder(JdbcTemplate db){this.db=db;}
 @Override public void run(ApplicationArguments args){
  var rows=db.queryForList("SELECT id FROM users WHERE account=?",ACCOUNT);
  if(rows.isEmpty())db.update("INSERT INTO users(account,password_hash,nickname,role,status) VALUES(?,?,?,'ADMIN','ACTIVE')",ACCOUNT,Passwords.encode(PASSWORD),"E2E 管理员");
  else db.update("UPDATE users SET role='ADMIN',status='ACTIVE' WHERE account=?",ACCOUNT);
 }
}
