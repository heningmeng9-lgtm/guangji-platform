package cn.guangji;

import java.io.IOException;
import cn.guangji.storage.ImageStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** Detached files are swept after retention once no domain row still references them. */
@Service @Profile("mysql")
public class ImageCleanup {
 private static final Logger log=LoggerFactory.getLogger(ImageCleanup.class);
 private final JdbcTemplate db; private final TransactionTemplate tx; private final ImageStore storage; private final int retentionDays;
 public ImageCleanup(JdbcTemplate db,TransactionTemplate tx,ImageStore storage,@Value("${guangji.image-retention-days:30}") int days){this.db=db;this.tx=tx;this.storage=storage;if(days<1)throw new IllegalArgumentException("Image retention must be at least one day");retentionDays=days;}
 @Scheduled(fixedDelayString="${guangji.image-cleanup-interval-ms:86400000}",initialDelayString="${guangji.image-cleanup-initial-delay-ms:300000}")
 public void clean(){
  db.update("UPDATE camera_sessions SET status='EXPIRED' WHERE status='ACTIVE' AND expires_at<=UTC_TIMESTAMP(6)");
  clean("AI_REFERENCE","SELECT 1 FROM inspiration_reference_images WHERE file_id=?");
  clean("INSPIRATION_IMAGE","SELECT 1 FROM inspiration_images WHERE file_id=?");
  clean("INSPIRATION_THUMBNAIL","SELECT 1 FROM inspiration_images WHERE thumbnail_file_id=?");
  clean("LIVE_PLAN_MEDIA","SELECT 1 FROM live_plan_media WHERE file_id=?");
  clean("WORK_IMAGE","SELECT 1 FROM works WHERE file_id=? AND deleted_at IS NULL");
  clean("WORK_THUMBNAIL","SELECT 1 FROM works WHERE thumbnail_file_id=? AND deleted_at IS NULL");
  drainQueue();
 }
 private void clean(String purpose,String referenceCheck){
  var ids=db.queryForList("SELECT f.id FROM stored_files f WHERE f.purpose=? AND f.detached_at < UTC_TIMESTAMP(6) - INTERVAL ? DAY AND NOT EXISTS("+referenceCheck.replace("=?","=f.id")+") ORDER BY f.id LIMIT 100",Long.class,purpose,retentionDays);
  for(Long id:ids){try{tx.executeWithoutResult(status->{var rows=db.queryForList("SELECT storage_key FROM stored_files WHERE id=? AND purpose=? AND detached_at < UTC_TIMESTAMP(6) - INTERVAL ? DAY AND NOT EXISTS("+referenceCheck+") FOR UPDATE",id,purpose,retentionDays,id);if(rows.isEmpty())return;String key=(String)rows.get(0).get("storage_key");db.update("INSERT INTO image_deletion_queue(storage_key) VALUES (?)",key);int deleted=db.update("DELETE FROM stored_files WHERE id=? AND purpose=? AND NOT EXISTS("+referenceCheck+")",id,purpose,id);if(deleted!=1)throw new IllegalStateException("Image still referenced: "+id);});}catch(Exception ex){log.error("Image cleanup enqueue failed for file {}",id,ex);}}
 }
 private void drainQueue(){
  var queued=db.queryForList("SELECT id,storage_key FROM image_deletion_queue WHERE next_attempt_at IS NULL OR next_attempt_at<=UTC_TIMESTAMP(6) ORDER BY id LIMIT 100");
  for(var row:queued){long id=((Number)row.get("id")).longValue();String key=(String)row.get("storage_key");try{storage.delete(key);db.update("DELETE FROM image_deletion_queue WHERE id=? AND storage_key=?",id,key);}catch(IOException|IllegalArgumentException ex){log.error("Image deletion failed for queue item {}",id,ex);try{db.update("UPDATE image_deletion_queue SET attempts=attempts+1,next_attempt_at=UTC_TIMESTAMP(6)+INTERVAL 1 DAY,last_error=? WHERE id=?",ex.getClass().getSimpleName(),id);}catch(Exception updateError){log.error("Cannot defer image deletion queue item {}",id,updateError);}}catch(Exception ex){log.error("Image deletion queue update failed for item {}",id,ex);}}
 }
}
