package cn.guangji.security;

import cn.guangji.common.TraceFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/v1/admin/users")
public class AdminUserController {
 private final ObjectProvider<AdminUserService> services;
 public AdminUserController(ObjectProvider<AdminUserService> services) { this.services=services; }
 public record StatusChange(@NotBlank @Pattern(regexp="ACTIVE|DISABLED") String status, @NotBlank @Size(max=1000) String reason) {}
 public record RoleChange(@NotBlank @Pattern(regexp="USER|CONTENT_ADMIN|ADMIN") String role,@NotBlank @Size(max=1000) String reason) {}
 public record NewUser(@NotBlank @Pattern(regexp="[A-Za-z0-9_.@-]{4,190}") String account,@NotBlank @Size(min=8,max=128) String password,@NotBlank @Size(max=80) String nickname,@NotBlank @Pattern(regexp="USER|CONTENT_ADMIN|ADMIN") String role,@NotBlank @Size(max=1000) String reason) {}
 @PostMapping public ResponseEntity<?> create(@Valid @RequestBody NewUser input,HttpServletRequest request) {
  var service=services.getIfAvailable(); if(service==null) return ResponseEntity.status(503).body(Map.of("message","账号服务未配置"));
  var actor=(AuthenticatedUser)request.getAttribute(AuthenticationFilter.USER);
  String result=service.create(input.account().strip(),input.password(),input.nickname().strip(),input.role(),input.reason().strip(),actor.id(),(String)request.getAttribute(TraceFilter.TRACE_KEY));
  if("EXISTS".equals(result)) return ResponseEntity.status(409).body(Map.of("message","账号已存在"));
  return ResponseEntity.status(201).body(Map.of("id",Long.parseLong(result.substring(3))));
 }
 @GetMapping public ResponseEntity<?> list(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int pageSize,@RequestParam(defaultValue="") String keyword) {
  var service=services.getIfAvailable(); if(service==null) return ResponseEntity.status(503).body(Map.of("message","账号服务未配置"));
  if(page<1 || page>100000 || pageSize<1 || pageSize>100) return ResponseEntity.badRequest().body(Map.of("message","分页参数无效"));
  if(keyword.length()>100) return ResponseEntity.badRequest().body(Map.of("message","搜索内容过长"));
  return ResponseEntity.ok(service.list(page,pageSize,keyword.strip()));
 }
 @PatchMapping("/{id}/status") public ResponseEntity<?> status(@PathVariable long id,@Valid @RequestBody StatusChange input,HttpServletRequest request) {
  var service=services.getIfAvailable(); if(service==null) return ResponseEntity.status(503).body(Map.of("message","账号服务未配置"));
  var actor=(AuthenticatedUser)request.getAttribute(AuthenticationFilter.USER);
  var result=service.changeStatus(id,actor.id(),input.status(),input.reason().strip(),(String)request.getAttribute(TraceFilter.TRACE_KEY));
  if("NOT_FOUND".equals(result)) return ResponseEntity.status(404).body(Map.of("message","用户不存在"));
  if("FORBIDDEN".equals(result)) return ResponseEntity.status(403).body(Map.of("message","不能修改管理员账号状态"));
  if("UNCHANGED".equals(result)) return ResponseEntity.ok(Map.of("updated",false));
  return ResponseEntity.ok(Map.of("updated",true));
 }
 @PatchMapping("/{id}/role") public ResponseEntity<?> role(@PathVariable long id,@Valid @RequestBody RoleChange input,HttpServletRequest request){var service=services.getIfAvailable();if(service==null)return ResponseEntity.status(503).body(Map.of("message","账号服务未配置"));var actor=(AuthenticatedUser)request.getAttribute(AuthenticationFilter.USER);var result=service.changeRole(id,actor.id(),input.role(),input.reason().strip(),(String)request.getAttribute(TraceFilter.TRACE_KEY));if("NOT_FOUND".equals(result))return ResponseEntity.status(404).body(Map.of("message","用户不存在"));if("FORBIDDEN".equals(result))return ResponseEntity.status(403).body(Map.of("message","不能修改自己的后台角色"));return ResponseEntity.ok(Map.of("updated",!"UNCHANGED".equals(result)));}
}
