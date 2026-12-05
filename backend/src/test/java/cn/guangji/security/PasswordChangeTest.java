package cn.guangji.security;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PasswordChangeTest {
 @Test void incorrectPasswordDoesNotChangeAccountOrSessions() {
  var db=mock(JdbcTemplate.class);
  when(db.queryForList(anyString(),eq(String.class),eq(42L))).thenReturn(List.of(Passwords.encode("original password")));
  assertFalse(new AuthService(db).changePassword(42L,"wrong password","new password"));
  verify(db,never()).update(anyString(),any(),any());
  verify(db,never()).update(contains("user_sessions"),eq(42L));
 }
 @Test void successfulChangeUpdatesHashAndRevokesSessions() {
  var db=mock(JdbcTemplate.class);
  when(db.queryForList(anyString(),eq(String.class),eq(42L))).thenReturn(List.of(Passwords.encode("original password")));
  assertTrue(new AuthService(db).changePassword(42L,"original password","new password"));
  verify(db).update(contains("UPDATE users SET password_hash"),argThat((String value)->Passwords.matches("new password",value)),eq(42L));
  verify(db).update(contains("UPDATE user_sessions SET revoked_at"),eq(42L));
 }
}
