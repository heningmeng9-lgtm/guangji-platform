package cn.guangji;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
class ImageCleanupTest {
 @TempDir Path dir;
 @SuppressWarnings("unchecked") @Test void removesOnlyEligibleUnreferencedFile() throws Exception {
  var db=mock(JdbcTemplate.class);var tx=mock(TransactionTemplate.class);
  doAnswer(call->{((Consumer<TransactionStatus>)call.getArgument(0)).accept(null);return null;}).when(tx).executeWithoutResult(any());
  String key=UUID.randomUUID()+".png";Files.write(dir.resolve(key),new byte[]{1});
  when(db.queryForList(anyString(),eq(Long.class),eq("AI_REFERENCE"),eq(30))).thenReturn(List.of(1L,2L));
  when(db.queryForList(anyString(),eq(1L),eq("AI_REFERENCE"),eq(30),eq(1L))).thenReturn(List.of(Map.of("storage_key",key)));
  when(db.update(contains("DELETE FROM stored_files"),eq(1L),eq("AI_REFERENCE"),eq(1L))).thenReturn(1);
  when(db.queryForList(contains("SELECT id,storage_key FROM image_deletion_queue"))).thenReturn(List.of(Map.of("id",10L,"storage_key",key)));
  when(db.queryForList(anyString(),eq(2L),eq("AI_REFERENCE"),eq(30),eq(2L))).thenReturn(List.of());
  new ImageCleanup(db,tx,new cn.guangji.storage.LocalImageStore(dir.toString()),30).clean();
  assertFalse(Files.exists(dir.resolve(key)));verify(db).update(contains("DELETE FROM stored_files"),eq(1L),eq("AI_REFERENCE"),eq(1L));verify(db,never()).update(contains("DELETE FROM stored_files"),eq(2L),eq("AI_REFERENCE"),eq(2L));
 }
 @SuppressWarnings("unchecked") @Test void keepsFileWhenDatabaseDeleteFails() throws Exception {
  var db=mock(JdbcTemplate.class);var tx=mock(TransactionTemplate.class);
  doAnswer(call->{((Consumer<TransactionStatus>)call.getArgument(0)).accept(null);return null;}).when(tx).executeWithoutResult(any());
  String key=UUID.randomUUID()+".png";Files.write(dir.resolve(key),new byte[]{1});
  when(db.queryForList(anyString(),eq(Long.class),eq("AI_REFERENCE"),eq(30))).thenReturn(List.of(1L));
  when(db.queryForList(anyString(),eq(1L),eq("AI_REFERENCE"),eq(30),eq(1L))).thenReturn(List.of(Map.of("storage_key",key)));
  when(db.update(contains("DELETE FROM stored_files"),eq(1L),eq("AI_REFERENCE"),eq(1L))).thenThrow(new org.springframework.dao.DataIntegrityViolationException("still referenced"));
  new ImageCleanup(db,tx,new cn.guangji.storage.LocalImageStore(dir.toString()),30).clean();
  assertTrue(Files.exists(dir.resolve(key)));
 }
 @SuppressWarnings("unchecked") @Test void removesDetachedUnreferencedGuideCover() throws Exception {
  var db=mock(JdbcTemplate.class);var tx=mock(TransactionTemplate.class);
  doAnswer(call->{((Consumer<TransactionStatus>)call.getArgument(0)).accept(null);return null;}).when(tx).executeWithoutResult(any());
  String key=UUID.randomUUID()+".png";Files.write(dir.resolve(key),new byte[]{1});
  when(db.queryForList(anyString(),eq(Long.class),eq("GUIDE_COVER"),eq(30))).thenReturn(List.of(3L));
  when(db.queryForList(contains("photography_guides WHERE cover_file_id=?"),eq(3L),eq("GUIDE_COVER"),eq(30),eq(3L))).thenReturn(List.of(Map.of("storage_key",key)));
  when(db.update(contains("DELETE FROM stored_files"),eq(3L),eq("GUIDE_COVER"),eq(3L))).thenReturn(1);
  when(db.queryForList(contains("SELECT id,storage_key FROM image_deletion_queue"))).thenReturn(List.of(Map.of("id",10L,"storage_key",key)));
  new ImageCleanup(db,tx,new cn.guangji.storage.LocalImageStore(dir.toString()),30).clean();
  assertFalse(Files.exists(dir.resolve(key)));
 }
 @Test void invalidQueuedKeyIsRetainedForInvestigation() {
  var db=mock(JdbcTemplate.class);var tx=mock(TransactionTemplate.class);
  when(db.queryForList(contains("SELECT id,storage_key FROM image_deletion_queue"))).thenReturn(List.of(Map.of("id",10L,"storage_key","invalid-key")));
  new ImageCleanup(db,tx,new cn.guangji.storage.LocalImageStore(dir.toString()),30).clean();
  verify(db,never()).update(contains("DELETE FROM image_deletion_queue"),eq(10L),eq("invalid-key"));
  verify(db).update(contains("next_attempt_at=UTC_TIMESTAMP(6)+INTERVAL 1 DAY"),eq("IllegalArgumentException"),eq(10L));
 }
 @Test void missingFileCompletesQueuedDeletion() {
  var db=mock(JdbcTemplate.class);var tx=mock(TransactionTemplate.class);String key=UUID.randomUUID()+".png";
  when(db.queryForList(contains("SELECT id,storage_key FROM image_deletion_queue"))).thenReturn(List.of(Map.of("id",11L,"storage_key",key)));
  new ImageCleanup(db,tx,new cn.guangji.storage.LocalImageStore(dir.toString()),30).clean();
  verify(db).update(contains("DELETE FROM image_deletion_queue"),eq(11L),eq(key));
 }
 @Test void unavailableStorageKeepsQueuedDeletionForRetry() {
  var db=mock(JdbcTemplate.class);var tx=mock(TransactionTemplate.class);String key=UUID.randomUUID()+".png";
  when(db.queryForList(contains("SELECT id,storage_key FROM image_deletion_queue"))).thenReturn(List.of(Map.of("id",12L,"storage_key",key)));
  new ImageCleanup(db,tx,new cn.guangji.storage.LocalImageStore(dir.resolve("unavailable").toString()),30).clean();
  verify(db,never()).update(contains("DELETE FROM image_deletion_queue"),eq(12L),eq(key));
  verify(db).update(contains("next_attempt_at=UTC_TIMESTAMP(6)+INTERVAL 1 DAY"),eq("IOException"),eq(12L));
 }
 @Test void rejectsZeroRetention(){assertThrows(IllegalArgumentException.class,()->new ImageCleanup(mock(JdbcTemplate.class),mock(TransactionTemplate.class),new cn.guangji.storage.LocalImageStore(dir.toString()),0));}
}
