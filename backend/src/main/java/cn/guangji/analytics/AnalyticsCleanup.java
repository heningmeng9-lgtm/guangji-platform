package cn.guangji.analytics;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/** Deletes analytics rows older than the retention window in small batches. */
@Service @Profile("mysql")
public class AnalyticsCleanup {
 private static final int BATCH = 5000;
 private final JdbcTemplate db;
 private final int retentionDays;
 public AnalyticsCleanup(JdbcTemplate db,@Value("${guangji.analytics-retention-days:90}") int days){
  if(days<1)throw new IllegalArgumentException("Analytics retention must be at least one day");
  this.db=db;this.retentionDays=days;
 }
 @Scheduled(fixedDelayString="${guangji.analytics-cleanup-interval-ms:86400000}",initialDelayString="${guangji.analytics-cleanup-initial-delay-ms:300000}")
 public void purge(){
  for(int i=0;i<10;i++){
   int deleted=db.update("DELETE FROM analytics_events WHERE created_at < UTC_TIMESTAMP(6) - INTERVAL ? DAY ORDER BY id LIMIT ?",retentionDays,BATCH);
   if(deleted<BATCH)return;
  }
 }
}
