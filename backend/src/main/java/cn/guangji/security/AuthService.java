package cn.guangji.security;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service @Profile("mysql")
public class AuthService implements SessionAuthenticator {
 private final JdbcTemplate jdbc;
 private final SecureRandom random = new SecureRandom();
 public AuthService(JdbcTemplate jdbc) { this.jdbc = jdbc; }
 public record UserRow(long id, String passwordHash, String role, String status, String nickname) {}
 public record Session(String accessToken, Instant expiresAt, long userId, String nickname, String role) {}
 @Transactional
 public void register(String account, String password, String nickname) {
  try { jdbc.update("INSERT INTO users(account,password_hash,nickname,role,status) VALUES(?,?,?,'USER','ACTIVE')", account, Passwords.encode(password), nickname); }
  catch (DataIntegrityViolationException ex) { throw new AccountExistsException(); }
 }
 @Transactional
 public Optional<Session> login(String account, String password) {
  var rows = jdbc.query("SELECT id,password_hash,role,status,nickname FROM users WHERE account=? FOR UPDATE", (rs,n)->new UserRow(rs.getLong(1),rs.getString(2),rs.getString(3),rs.getString(4),rs.getString(5)), account);
  if (rows.isEmpty()) return Optional.empty();
  var user = rows.get(0);
  if (!Passwords.matches(password,user.passwordHash()) || !"ACTIVE".equals(user.status())) return Optional.empty();
  byte[] bytes = new byte[32]; random.nextBytes(bytes);
  String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  Instant expires = Instant.now().plus(7, ChronoUnit.DAYS);
  jdbc.update("INSERT INTO user_sessions(user_id,token_hash,expires_at) VALUES(?,?,?)", user.id(), hash(token), Timestamp.from(expires));
  return Optional.of(new Session(token, expires, user.id(), user.nickname(), user.role()));
 }
 @Override public Optional<AuthenticatedUser> authenticate(String token) {
  if (token == null || token.length() != 43) return Optional.empty();
  var rows = jdbc.query("SELECT u.id,u.role FROM user_sessions s JOIN users u ON u.id=s.user_id WHERE s.token_hash=? AND s.revoked_at IS NULL AND s.expires_at>UTC_TIMESTAMP(6) AND u.status='ACTIVE'", (rs,n)->new AuthenticatedUser(rs.getLong(1), AuthenticatedUser.Role.valueOf(rs.getString(2))), hash(token));
  return rows.stream().findFirst();
 }
 @Transactional
 public Optional<Session> refresh(String token) {
  if (token == null || token.length() != 43) return Optional.empty();
  var rows = jdbc.query("SELECT u.id,u.password_hash,u.role,u.status,u.nickname FROM user_sessions s JOIN users u ON u.id=s.user_id WHERE s.token_hash=? AND s.revoked_at IS NULL AND s.expires_at>UTC_TIMESTAMP(6) AND u.status='ACTIVE' FOR UPDATE", (rs,n)->new UserRow(rs.getLong(1),rs.getString(2),rs.getString(3),rs.getString(4),rs.getString(5)), hash(token));
  if (rows.isEmpty()) return Optional.empty();
  var user=rows.get(0); revoke(token);
  byte[] bytes=new byte[32]; random.nextBytes(bytes);
  String replacement=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  Instant expires=Instant.now().plus(7, ChronoUnit.DAYS);
  jdbc.update("INSERT INTO user_sessions(user_id,token_hash,expires_at) VALUES(?,?,?)",user.id(),hash(replacement),Timestamp.from(expires));
  return Optional.of(new Session(replacement,expires,user.id(),user.nickname(),user.role()));
 }
 @Override public void revoke(String token) {
  if (token != null && token.length() == 43) jdbc.update("UPDATE user_sessions SET revoked_at=UTC_TIMESTAMP(6) WHERE token_hash=? AND revoked_at IS NULL", hash(token));
 }
 @Transactional
 public boolean changePassword(long userId, String currentPassword, String newPassword) {
  var hashes=jdbc.queryForList("SELECT password_hash FROM users WHERE id=? AND status='ACTIVE' FOR UPDATE",String.class,userId);
  if(hashes.isEmpty() || !Passwords.matches(currentPassword,hashes.get(0))) return false;
  jdbc.update("UPDATE users SET password_hash=? WHERE id=?",Passwords.encode(newPassword),userId);
  jdbc.update("UPDATE user_sessions SET revoked_at=UTC_TIMESTAMP(6) WHERE user_id=? AND revoked_at IS NULL",userId);
  return true;
 }
 private static String hash(String value) {
  try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
  catch (Exception ex) { throw new IllegalStateException(ex); }
 }
 public static class AccountExistsException extends RuntimeException {}
}
