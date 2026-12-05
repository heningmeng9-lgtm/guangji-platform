package cn.guangji;

import cn.guangji.credits.AdminAiService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminAiServiceTest {
 @Test void taskListingAppliesFiltersAndPagination() {
  var db=mock(JdbcTemplate.class);
  when(db.queryForList(contains("ORDER BY t.id DESC LIMIT ? OFFSET ?"),any(Object[].class))).thenReturn(List.of());
  when(db.queryForObject(contains("COUNT(*) FROM ai_tasks t"),eq(Long.class),any(Object[].class))).thenReturn(7L);
  var service=new AdminAiService(db);
  var result=service.tasks(2,20,"SUCCEEDED","POSE",3L);
  assertEquals(7L,result.get("total"));
  verify(db).queryForList(contains("AND t.status=? AND t.kind=? AND t.user_id=?"),eq("SUCCEEDED"),eq("POSE"),eq(3L),eq(20),eq(20));
  verify(db).queryForObject(contains("COUNT(*) FROM ai_tasks t"),eq(Long.class),eq("SUCCEEDED"),eq("POSE"),eq(3L));
 }
 @Test void missingTaskReturnsEmptyMap() {
  var db=mock(JdbcTemplate.class);
  when(db.queryForList(contains("WHERE t.id=?"),eq(99L))).thenReturn(List.of());
  assertTrue(new AdminAiService(db).task(99).isEmpty());
 }
 @Test void ledgerSupportsUserAndEventFilters() {
  var db=mock(JdbcTemplate.class);
  when(db.queryForList(contains("ORDER BY l.id DESC LIMIT ? OFFSET ?"),any(Object[].class))).thenReturn(List.of());
  when(db.queryForObject(contains("COUNT(*) FROM ai_credit_ledger l"),eq(Long.class),any(Object[].class))).thenReturn(0L);
  var result=new AdminAiService(db).ledger(1,20,5L,"RELEASE");
  assertEquals(0L,result.get("total"));
  verify(db).queryForList(contains("AND l.user_id=? AND l.event_type=?"),eq(5L),eq("RELEASE"),eq(20),eq(0));
  verify(db).queryForObject(contains("COUNT(*) FROM ai_credit_ledger l"),eq(Long.class),eq(5L),eq("RELEASE"));
 }
 @Test void unfilteredQueriesStayUnbiased() {
  var db=mock(JdbcTemplate.class);
  when(db.queryForList(contains("WHERE 1=1 ORDER BY a.user_id DESC"),any(Object[].class))).thenReturn(List.of());
  when(db.queryForObject(eq("SELECT COUNT(*) FROM ai_credit_accounts"),eq(Long.class))).thenReturn(0L);
  var result=new AdminAiService(db).accounts(1,20);
  assertEquals(0L,result.get("total"));
 }
}
