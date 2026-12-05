package cn.guangji.security;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.sql.Timestamp;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.imageio.ImageIO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * MySQL-backed captcha store. Codes are kept as SHA-256 hashes, expire after
 * five minutes and are consumed on the first verification attempt.
 */
@Service
public class CaptchaService {
 private static final String ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
 private static final int CODE_LENGTH = 4;
 private static final int TTL_SECONDS = 300;
 private static final int MAX_ENTRIES = 5000;
 private final SecureRandom random = new SecureRandom();
 private final JdbcTemplate jdbc;
 /* Used only by direct unit tests; the Spring mysql profile always injects JdbcTemplate. */
 private final Map<String, Entry> testEntries = new ConcurrentHashMap<>();

 private record Entry(String codeHash, Instant expiresAt) {}
 public record Challenge(String captchaId, String image, int expiresInSeconds) {}

 CaptchaService() { this.jdbc = null; }
 @Autowired(required = false) public CaptchaService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

 public Challenge create() {
  purgeExpired();
  String code = randomCode();
  byte[] bytes = new byte[24];
  random.nextBytes(bytes);
  String id = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  Instant expiresAt = Instant.now().plusSeconds(TTL_SECONDS);
  if (jdbc == null) testEntries.put(id, new Entry(hash(code), expiresAt));
  else jdbc.update("INSERT INTO captcha_challenges(captcha_id,code_hash,expires_at) VALUES(?,?,?)", id, hash(code), Timestamp.from(expiresAt));
  return new Challenge(id, render(code), TTL_SECONDS);
 }

 /** Removes the challenge before comparing, so one code can be tried only once. */
 @Transactional
 public boolean verify(String captchaId, String input) {
  if (captchaId == null || captchaId.isBlank() || input == null || input.isBlank()) return false;
  Entry entry;
  if (jdbc == null) entry = testEntries.remove(captchaId.trim());
  else {
   var rows = jdbc.query("SELECT code_hash,expires_at FROM captcha_challenges WHERE captcha_id=? FOR UPDATE", (rs, n) -> new Entry(rs.getString(1), rs.getTimestamp(2).toInstant()), captchaId.trim());
   jdbc.update("DELETE FROM captcha_challenges WHERE captcha_id=?", captchaId.trim());
   entry = rows.isEmpty() ? null : rows.get(0);
  }
  if (entry == null || Instant.now().isAfter(entry.expiresAt())) return false;
  String expected = entry.codeHash();
  String actual = hash(input.strip());
  return MessageDigest.isEqual(expected.getBytes(StandardCharsets.US_ASCII), actual.getBytes(StandardCharsets.US_ASCII));
 }

 private void purgeExpired() {
  if (jdbc != null) {
   jdbc.update("DELETE FROM captcha_challenges WHERE expires_at<=UTC_TIMESTAMP(6)");
   return;
  }
  Instant now = Instant.now();
  testEntries.entrySet().removeIf(e -> now.isAfter(e.getValue().expiresAt()));
  if (testEntries.size() > MAX_ENTRIES) testEntries.clear();
 }

 private String randomCode() {
  StringBuilder code = new StringBuilder(CODE_LENGTH);
  for (int i = 0; i < CODE_LENGTH; i++) code.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
  return code.toString();
 }

 private String render(String code) {
  int width = 120, height = 40;
  BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
  Graphics2D g = image.createGraphics();
  try {
   g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
   g.setColor(new Color(251, 249, 246));
   g.fillRect(0, 0, width, height);
   for (int i = 0; i < 5; i++) {
    g.setColor(new Color(180 + random.nextInt(50), 185 + random.nextInt(45), 180 + random.nextInt(50)));
    g.drawLine(random.nextInt(width), random.nextInt(height), random.nextInt(width), random.nextInt(height));
   }
   for (int i = 0; i < 60; i++) {
    g.setColor(new Color(random.nextInt(200), random.nextInt(200), random.nextInt(200)));
    g.fillRect(random.nextInt(width), random.nextInt(height), 1, 1);
   }
   g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 26));
   for (int i = 0; i < code.length(); i++) {
    g.setColor(new Color(55 + random.nextInt(30), 75 + random.nextInt(30), 60 + random.nextInt(30)));
    double angle = (random.nextDouble() - 0.5) * 0.45;
    int x = 12 + i * 26, y = 29 + random.nextInt(6);
    g.rotate(angle, x, y);
    g.drawString(String.valueOf(code.charAt(i)), x, y);
    g.rotate(-angle, x, y);
   }
  } finally {
   g.dispose();
  }
  try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
   ImageIO.write(image, "png", out);
   return "data:image/png;base64," + Base64.getEncoder().encodeToString(out.toByteArray());
  } catch (Exception ex) {
   throw new IllegalStateException("Captcha rendering unavailable", ex);
  }
 }

 private static String hash(String value) {
  try {
   return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.toUpperCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8)));
  } catch (Exception ex) {
   throw new IllegalStateException(ex);
  }
 }
}
