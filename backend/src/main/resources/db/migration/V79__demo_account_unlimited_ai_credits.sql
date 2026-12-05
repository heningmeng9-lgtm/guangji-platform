ALTER TABLE users ADD COLUMN unlimited_ai_credits TINYINT(1) NOT NULL DEFAULT 0 AFTER status;

INSERT INTO users(account,password_hash,nickname,role,status,unlimited_ai_credits)
VALUES ('guangji-demo','pbkdf2$310000$OiT0Pa74tsRs91Vvc8rJtQ==$vQRXsLx+0yYe4QtWwuMFksRghvxYtce5obi/aRXxh6w=','光迹演示账号','USER','ACTIVE',1)
ON DUPLICATE KEY UPDATE nickname=VALUES(nickname),role='USER',status='ACTIVE',unlimited_ai_credits=1;
