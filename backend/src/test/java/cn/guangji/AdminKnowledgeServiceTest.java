package cn.guangji;

import cn.guangji.knowledge.AdminKnowledgeController;
import cn.guangji.knowledge.AdminKnowledgeService;
import cn.guangji.knowledge.KnowledgeService;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminKnowledgeServiceTest {
 private final AdminKnowledgeController.Brief brief=new AdminKnowledgeController.Brief("测光入门","用光","摘要","正文内容","来源名","https://example.com","作者","CC BY");
 @Test void listingAppliesFiltersAndPagination() {
  var db=mock(JdbcTemplate.class);
  when(db.queryForList(contains("AND status=? AND category=? AND (title LIKE ? OR summary LIKE ?) ORDER BY id DESC"),any(Object[].class))).thenReturn(List.of());
  when(db.queryForObject(contains("COUNT(*)"),eq(Long.class),any(Object[].class))).thenReturn(5L);
  var result=new AdminKnowledgeService(db).list("DRAFT","构图","a",2,20);
  assertEquals(5L,result.get("total"));
  verify(db).queryForList(contains("WHERE 1=1 AND status=? AND category=? AND (title LIKE ? OR summary LIKE ?)"),eq("DRAFT"),eq("构图"),eq("%a%"),eq("%a%"),eq(20),eq(20));
  verify(db).queryForObject(contains("COUNT(*)"),eq(Long.class),eq("DRAFT"),eq("构图"),eq("%a%"),eq("%a%"));
 }
 @Test void archivedEntryIsImmutable() {
  var db=mock(JdbcTemplate.class);
  when(db.queryForList(contains("FOR UPDATE"),eq(42L))).thenReturn(List.of(Map.of("status","ARCHIVED")));
  assertEquals("IMMUTABLE",new AdminKnowledgeService(db).update(7L,42L,brief,"tr"));
  verify(db,never()).update(startsWith("UPDATE knowledge_entries SET title"));
 }
 @Test void updateResetsIndexStatusToNotIndexed() {
  var db=mock(JdbcTemplate.class);
  when(db.queryForList(contains("FOR UPDATE"),eq(42L))).thenReturn(List.of(Map.of("status","DRAFT")));
  when(db.update(contains("SET title=?,category=?,summary=?,content=?"),any(Object[].class))).thenReturn(1);
  assertEquals("OK",new AdminKnowledgeService(db).update(7L,42L,brief,"tr"));
  verify(db).update(contains("index_status='NOT_INDEXED'"),eq("测光入门"),eq("用光"),eq("摘要"),eq("正文内容"),eq("来源名"),eq("https://example.com"),eq("作者"),eq("CC BY"),eq(42L));
 }
 @Test void publishWritesAuditTrail() {
  var db=mock(JdbcTemplate.class);
  when(db.update(contains("SET status='PUBLISHED'"),any(Object[].class))).thenReturn(1);
  assertEquals("OK",new AdminKnowledgeService(db).publish(7L,42L,"内容已审核","trace-1"));
  verify(db).update(startsWith("INSERT INTO admin_audit_logs"),eq(7L),eq("KNOWLEDGE_PUBLISHED"),eq("KNOWLEDGE"),eq("42"),eq("内容已审核"),eq("trace-1"));
 }
 @Test void publishMissingEntryReportsNotFound() {
  var db=mock(JdbcTemplate.class);
  when(db.queryForList(contains("SELECT status FROM knowledge_entries WHERE id=?"),eq(42L))).thenReturn(List.of());
  assertEquals("NOT_FOUND",new AdminKnowledgeService(db).publish(7L,42L,"x","tr"));
 }
 @Test void publishWrongStateReportsConflict() {
  var db=mock(JdbcTemplate.class);
  when(db.queryForList(contains("SELECT status FROM knowledge_entries WHERE id=?"),eq(42L))).thenReturn(List.of(Map.of("status","PUBLISHED")));
  assertEquals("BAD_STATE",new AdminKnowledgeService(db).publish(7L,42L,"x","tr"));
 }
 @Test void createReturnsNewIdAndAudits() {
  var db=mock(JdbcTemplate.class);
  when(db.queryForObject(eq("SELECT LAST_INSERT_ID()"),eq(Long.class))).thenReturn(42L);
  assertEquals(42L,new AdminKnowledgeService(db).create(7L,brief,"tr"));
  verify(db).update(startsWith("INSERT INTO knowledge_entries(title"),eq("测光入门"),eq("用光"),eq("摘要"),eq("正文内容"),eq("来源名"),eq("https://example.com"),eq("作者"),eq("CC BY"),eq(7L));
 }
 @Test void publicDetailHidesUnpublishedEntries() {
  var db=mock(JdbcTemplate.class);
  when(db.queryForList(contains("AND status='PUBLISHED'"),eq(42L))).thenReturn(List.of());
  assertTrue(new KnowledgeService(db).detail(42).isEmpty());
 }
}
