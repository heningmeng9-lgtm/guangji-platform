package cn.guangji;
import cn.guangji.security.LoginRateLimiter;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
class LoginRateLimiterTest {
 @Test void blocksExcessiveAttempts() {
  var jdbc=mock(JdbcTemplate.class);
  when(jdbc.queryForObject(anyString(),eq(Integer.class),anyString())).thenReturn(31,1);
  assertFalse(new LoginRateLimiter(jdbc).allow("127.0.0.1","alice@example.com"));
 }
}
