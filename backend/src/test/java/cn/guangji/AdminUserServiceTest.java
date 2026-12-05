package cn.guangji;

import cn.guangji.security.AdminUserService;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminUserServiceTest {
 @Test void disablingRevokesSessionsAndWritesAudit() {
  var db=mock(JdbcTemplate.class); var service=new AdminUserService(db);
  when(db.queryForList(anyString(),eq(7L))).thenReturn(List.of(Map.of("role","USER","status","ACTIVE")));
  assertNull(service.changeStatus(7,2,"DISABLED","violation","trace"));
  verify(db).update(contains("UPDATE user_sessions"),eq(7L));
  verify(db).update(contains("INSERT INTO admin_audit_logs"),eq(2L),eq("USER_DISABLED"),eq("USER"),eq("7"),eq("violation"),eq("trace"));
 }
 @Test void adminAndRepeatOperationsDoNotMutate() {
  var db=mock(JdbcTemplate.class); var service=new AdminUserService(db);
  when(db.queryForList(anyString(),eq(7L))).thenReturn(List.of(Map.of("role","ADMIN","status","ACTIVE")));
  assertEquals("FORBIDDEN",service.changeStatus(7,2,"DISABLED","test","trace"));
  when(db.queryForList(anyString(),eq(8L))).thenReturn(List.of(Map.of("role","USER","status","ACTIVE")));
  assertEquals("UNCHANGED",service.changeStatus(8,2,"ACTIVE","test","trace"));
  verify(db,never()).update(anyString(),any(Object[].class));
 }
}
