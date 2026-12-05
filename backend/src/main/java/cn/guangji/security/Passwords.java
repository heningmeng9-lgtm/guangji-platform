package cn.guangji.security;
import java.security.SecureRandom;
import java.security.MessageDigest;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Salted PBKDF2 password hashing; iteration count travels with the hash. */
public final class Passwords {
 private static final SecureRandom RANDOM = new SecureRandom();
 private static final int ITERATIONS = 310000;
 private Passwords() {}
 public static String encode(String password) {
  byte[] salt = new byte[16]; RANDOM.nextBytes(salt);
  return "pbkdf2$" + ITERATIONS + "$" + Base64.getEncoder().encodeToString(salt) + "$" + Base64.getEncoder().encodeToString(derive(password, salt, ITERATIONS));
 }
 public static boolean matches(String password, String encoded) {
  try {
   String[] parts = encoded.split("\\$");
   if (parts.length != 4 || !"pbkdf2".equals(parts[0])) return false;
   int iterations = Integer.parseInt(parts[1]);
   if (iterations < 100000 || iterations > 1000000) return false;
   byte[] salt = Base64.getDecoder().decode(parts[2]);
   byte[] expected = Base64.getDecoder().decode(parts[3]);
   return salt.length == 16 && expected.length == 32 && MessageDigest.isEqual(expected, derive(password, salt, iterations));
  } catch (IllegalArgumentException ex) { return false; }
 }
 private static byte[] derive(String password, byte[] salt, int iterations) {
  PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, iterations, 256);
  try { return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(); }
  catch (Exception ex) { throw new IllegalStateException("Password hashing unavailable", ex); }
  finally { spec.clearPassword(); }
 }
}
