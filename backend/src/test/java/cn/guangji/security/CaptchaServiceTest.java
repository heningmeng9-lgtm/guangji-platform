package cn.guangji.security;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CaptchaServiceTest {
 @Test void challengeReturnsPngAndTtl() {
  var service = new CaptchaService();
  var challenge = service.create();
  assertFalse(challenge.captchaId().isBlank());
  assertTrue(challenge.image().startsWith("data:image/png;base64,"));
  assertEquals(300, challenge.expiresInSeconds());
 }

 @Test void challengeIsConsumedOnFirstAttempt() {
  var service = new CaptchaService();
  var challenge = service.create();
  assertFalse(service.verify(challenge.captchaId(), "0000"));
  assertFalse(service.verify(challenge.captchaId(), "0000"));
 }

 @Test void unknownOrMissingChallengeIsRejected() {
  var service = new CaptchaService();
  assertFalse(service.verify("missing", "ABCD"));
  assertFalse(service.verify(null, "ABCD"));
  assertFalse(service.verify(service.create().captchaId(), ""));
 }
}
