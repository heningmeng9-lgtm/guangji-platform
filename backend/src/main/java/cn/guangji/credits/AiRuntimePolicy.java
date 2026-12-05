package cn.guangji.credits;

import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** Reads only non-secret administrator policies; malformed values always fall back safely. */
@Service @Profile("mysql") public class AiRuntimePolicy {
 private final JdbcTemplate db; public AiRuntimePolicy(JdbcTemplate db){this.db=db;}
 private int value(String key,int fallback,int low,int high){try{var rows=db.queryForList("SELECT setting_value FROM system_settings WHERE setting_key=?",key);if(rows.isEmpty())return fallback;int result=Integer.parseInt(String.valueOf(rows.get(0).get("setting_value")));return result<low||result>high?fallback:result;}catch(Exception ignored){return fallback;}}
 public int attempts(){return value("AI_MAX_ATTEMPTS",2,1,5);} public int timeoutSeconds(){return value("AI_TIMEOUT_SECONDS",120,10,600);} public int userPerHour(){return value("AI_USER_LIMIT_PER_HOUR",20,1,500);} public int apiPerMinute(){return value("AI_API_LIMIT_PER_MINUTE",60,1,2000);} public int maxConcurrent(){return value("AI_MAX_CONCURRENT",4,1,16);}
}
