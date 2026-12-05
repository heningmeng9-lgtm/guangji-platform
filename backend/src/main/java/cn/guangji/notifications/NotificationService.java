package cn.guangji.notifications;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** Idempotent in-app notifications. Call inside the same transaction as the business change so
 *  a rolled-back business operation never leaves a notification behind. */
@Service @Profile("mysql")
public class NotificationService {
 private final JdbcTemplate db;
 public NotificationService(JdbcTemplate db){this.db=db;}
 public void send(long userId,String eventKey,String title,String body,String targetPath){
  if(userId<=0)return;
  db.update("INSERT IGNORE INTO user_notifications(user_id,event_key,title,body,target_path) VALUES (?,?,?,?,?)",
   userId,cut(eventKey,160),cut(title,160),cut(body,500),cut(targetPath,240));
 }
 private String cut(String value,int max){if(value==null)return "";return value.length()<=max?value:value.substring(0,max);}
}
