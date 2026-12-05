package cn.guangji.security;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfEnvironmentVariable(named="GUANGJI_MYSQL_TEST", matches="true")
@SpringBootTest @ActiveProfiles("mysql")
class CaptchaPersistenceMySqlTest {
 @Autowired CaptchaService captcha;
 @Autowired JdbcTemplate db;

 @Test void challengeIsPersistedAndConsumedAcrossServiceInstances() {
  var challenge = captcha.create();
  assertTrue(db.queryForObject("SELECT COUNT(*) FROM captcha_challenges WHERE captcha_id=?", Integer.class, challenge.captchaId()) == 1);
  var secondInstance = new CaptchaService(db);
  assertFalse(secondInstance.verify(challenge.captchaId(), "0000"));
  assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM captcha_challenges WHERE captcha_id=?", Integer.class, challenge.captchaId()));
 }
}
