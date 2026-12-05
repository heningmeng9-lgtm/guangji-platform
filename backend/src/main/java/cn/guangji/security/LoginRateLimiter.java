package cn.guangji.security;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
@Component @Profile("mysql")
public class LoginRateLimiter {
 private final JdbcTemplate jdbc;
 public LoginRateLimiter(JdbcTemplate jdbc) { this.jdbc=jdbc; }
 @Transactional
 public boolean allow(String ip, String account) {
  // Lock keys in stable order to avoid deadlocks and count atomically across instances.
  String ipKey = digest("ip:" + ip), accountKey = digest("account:" + account.toLowerCase(Locale.ROOT));
  String first = ipKey.compareTo(accountKey) < 0 ? ipKey : accountKey;
  String second = first.equals(ipKey) ? accountKey : ipKey;
  int firstLimit = first.equals(ipKey) ? 30 : 10, firstSeconds = first.equals(ipKey) ? 60 : 900;
  int secondLimit = second.equals(ipKey) ? 30 : 10, secondSeconds = second.equals(ipKey) ? 60 : 900;
  int a = increment(first, firstSeconds), b = increment(second, secondSeconds);
  return a <= firstLimit && b <= secondLimit;
 }
 /** Failed attempts for the account in the current window, without incrementing it. */
 public int attempts(String account) {
  String accountKey = digest("account:" + account.toLowerCase(Locale.ROOT));
  Integer count = jdbc.queryForObject("SELECT COALESCE(MAX(attempts),0) FROM login_rate_limits WHERE bucket_key=? AND window_start > UTC_TIMESTAMP(6) - INTERVAL 900 SECOND", Integer.class, accountKey);
  return count == null ? 0 : count;
 }

 public void reset(String ip, String account) {
  jdbc.update("DELETE FROM login_rate_limits WHERE bucket_key=?", digest("account:" + account.toLowerCase(Locale.ROOT)));
 }

 private int increment(String key, int seconds) {
  jdbc.update("INSERT IGNORE INTO login_rate_limits(bucket_key,window_start,attempts) VALUES(?,UTC_TIMESTAMP(6),0)",key);
  jdbc.update("UPDATE login_rate_limits SET attempts=IF(window_start <= UTC_TIMESTAMP(6)-INTERVAL ? SECOND,1,attempts+1), window_start=IF(window_start <= UTC_TIMESTAMP(6)-INTERVAL ? SECOND,UTC_TIMESTAMP(6),window_start) WHERE bucket_key=?",seconds,seconds,key);
  Integer count = jdbc.queryForObject("SELECT attempts FROM login_rate_limits WHERE bucket_key=?",Integer.class,key);
  if (count == null) throw new IllegalStateException("Login limiter unavailable");
  return count;
 }
 private static String digest(String value) { try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); } catch(Exception ex) { throw new IllegalStateException(ex); } }
}
