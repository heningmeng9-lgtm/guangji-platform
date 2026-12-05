package cn.guangji;
import cn.guangji.security.Passwords;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class PasswordTest {
 @Test void saltedHashVerifiesAndRejectsInvalidPasswords() {
  String first = Passwords.encode("some long password"), second = Passwords.encode("some long password");
  assertNotEquals(first,second); assertTrue(Passwords.matches("some long password",first));
  assertFalse(Passwords.matches("wrong",first)); assertFalse(Passwords.matches("wrong","bad"));
 }
}
