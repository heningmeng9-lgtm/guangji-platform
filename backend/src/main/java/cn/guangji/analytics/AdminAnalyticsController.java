package cn.guangji.analytics;

import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

/** Read side of product analytics so recorded events can actually be reviewed. */
@RestController @RequestMapping("/api/v1/admin/analytics") @Profile("mysql")
public class AdminAnalyticsController {
 private final JdbcTemplate db;
 public AdminAnalyticsController(JdbcTemplate db){this.db=db;}
 @GetMapping public Map<String,Object> summary(@RequestParam(defaultValue="7") int days){
  int window=Math.max(1,Math.min(days,90));
  Long total=db.queryForObject("SELECT COUNT(*) FROM analytics_events WHERE created_at>=UTC_TIMESTAMP(6)-INTERVAL ? DAY",Long.class,window);
  Long users=db.queryForObject("SELECT COUNT(DISTINCT user_id) FROM analytics_events WHERE user_id IS NOT NULL AND created_at>=UTC_TIMESTAMP(6)-INTERVAL ? DAY",Long.class,window);
  var items=db.queryForList("SELECT event_name eventName,COUNT(*) eventCount,COUNT(DISTINCT user_id) userCount FROM analytics_events WHERE created_at>=UTC_TIMESTAMP(6)-INTERVAL ? DAY GROUP BY event_name ORDER BY eventCount DESC",window);
  var daily=db.queryForList("SELECT DATE(created_at) day,COUNT(*) eventCount FROM analytics_events WHERE created_at>=UTC_TIMESTAMP(6)-INTERVAL ? DAY GROUP BY DATE(created_at) ORDER BY day",window);
  return Map.of("days",window,"totalEvents",total==null?0L:total,"totalUsers",users==null?0L:users,"items",items,"daily",daily);
 }
}
