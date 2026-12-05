package cn.guangji.security;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/v1/auth")
public class AuthController {
 private static final int CAPTCHA_AFTER_FAILURES = 3;
 private final ObjectProvider<AuthService> service;
 private final ObjectProvider<LoginRateLimiter> limiter;
 private final CaptchaService captcha;
 private final boolean e2eMode;
 public AuthController(ObjectProvider<AuthService> service, ObjectProvider<LoginRateLimiter> limiter, CaptchaService captcha, Environment environment) { this.service = service; this.limiter = limiter; this.captcha = captcha; this.e2eMode = environment.acceptsProfiles(Profiles.of("e2e")); }
 public record Registration(@NotBlank @Size(max=190) String account, @NotBlank @Size(min=8,max=128) String password, @NotBlank @Size(max=80) String nickname, @NotBlank @Size(max=64) String captchaId, @NotBlank @Size(max=16) String captchaCode) {}
 public record Login(@NotBlank @Size(max=190) String account, @NotBlank @Size(max=128) String password, @Size(max=64) String captchaId, @Size(max=16) String captchaCode) {}
 public record PasswordChange(@NotBlank @Size(max=128) String currentPassword, @NotBlank @Size(min=8,max=128) String newPassword) {}
 @GetMapping("/captcha") public Map<String,Object> captcha() {
  var challenge = captcha.create();
  return Map.of("captchaId", challenge.captchaId(), "image", challenge.image(), "expiresInSeconds", challenge.expiresInSeconds());
 }
 @PostMapping("/register") public ResponseEntity<?> register(@Valid @RequestBody Registration input, jakarta.servlet.http.HttpServletRequest request) {
  var auth = service.getIfAvailable(); if (auth == null) return ResponseEntity.status(503).body(Map.of("message","账号服务未配置"));
  var rate = limiter.getIfAvailable(); if (rate == null) return ResponseEntity.status(503).body(Map.of("message","注册限流未配置"));
  if (!e2eMode && !captcha.verify(input.captchaId(),input.captchaCode())) return ResponseEntity.badRequest().body(Map.of("message","图形验证码错误或已过期"));
  try { if (!e2eMode && !rate.allow(request.getRemoteAddr(),"register") ) return ResponseEntity.status(429).body(Map.of("message","尝试次数过多，请稍后再试")); }
  catch (org.springframework.dao.DataAccessException ex) { return ResponseEntity.status(503).body(Map.of("message","注册服务暂不可用")); }
  try { auth.register(input.account(),input.password(),input.nickname()); return ResponseEntity.status(201).body(Map.of("registered",true)); }
  catch (AuthService.AccountExistsException ex) { return ResponseEntity.status(409).body(Map.of("message","账号已存在")); }
 }
 @PostMapping("/login") public ResponseEntity<?> login(@Valid @RequestBody Login input, jakarta.servlet.http.HttpServletRequest request) {
  var auth = service.getIfAvailable(); if (auth == null) return ResponseEntity.status(503).body(Map.of("message","账号服务未配置"));
  var rate = limiter.getIfAvailable(); if (rate == null) return ResponseEntity.status(503).body(Map.of("message","登录限流未配置"));
  try {
   if (!e2eMode && !captcha.verify(input.captchaId(),input.captchaCode()))
    return ResponseEntity.badRequest().body(Map.of("message","图形验证码错误或已过期"));
   if (!e2eMode && !rate.allow(request.getRemoteAddr(),input.account())) return ResponseEntity.status(429).body(Map.of("message","尝试次数过多，请稍后再试"));
   var session = auth.login(input.account(),input.password());
   if (session.isEmpty()) return ResponseEntity.status(401).body(Map.of("message","账号或密码错误"));
   rate.reset(request.getRemoteAddr(),input.account());
   return ResponseEntity.ok(session.get());
  } catch (org.springframework.dao.DataAccessException ex) { return ResponseEntity.status(503).body(Map.of("message","登录服务暂不可用")); }
 }
 @PostMapping("/refresh") public ResponseEntity<?> refresh(@RequestHeader("Authorization") String authorization) {
  var auth=service.getIfAvailable(); if(auth==null) return ResponseEntity.status(503).body(Map.of("message","账号服务未配置"));
  return auth.refresh(authorization.substring(7)).<ResponseEntity<?>>map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.status(401).body(Map.of("message","会话已失效")));
 }
 @PostMapping("/change-password") public ResponseEntity<?> changePassword(@Valid @RequestBody PasswordChange input, jakarta.servlet.http.HttpServletRequest request) {
  var auth=service.getIfAvailable(); var rate=limiter.getIfAvailable();
  if(auth==null || rate==null) return ResponseEntity.status(503).body(Map.of("message","账号服务暂不可用"));
  long userId=((AuthenticatedUser)request.getAttribute(AuthenticationFilter.USER)).id();
  if(!rate.allow(request.getRemoteAddr(),"password-change-user-"+userId)) return ResponseEntity.status(429).body(Map.of("message","尝试次数过多，请稍后再试"));
  if(!auth.changePassword(userId,input.currentPassword(),input.newPassword())) return ResponseEntity.status(400).body(Map.of("message","原密码不正确"));
  return ResponseEntity.ok(Map.of("changed",true));
 }
 @PostMapping("/logout") public Map<String,Boolean> logout(@RequestHeader("Authorization") String authorization) {
  service.getObject().revoke(authorization.substring(7)); return Map.of("loggedOut",true);
 }
}
