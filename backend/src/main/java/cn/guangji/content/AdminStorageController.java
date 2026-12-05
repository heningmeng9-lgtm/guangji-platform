package cn.guangji.content;

import cn.guangji.common.TraceFilter;
import cn.guangji.security.AuthenticatedUser;
import cn.guangji.security.AuthenticationFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.*;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController @RequestMapping("/api/v1/admin") @org.springframework.context.annotation.Profile("mysql")
public class AdminStorageController {
 private final ObjectProvider<AppReleaseService> services;
 public AdminStorageController(ObjectProvider<AppReleaseService> services){this.services=services;}
 public record RetireInput(@Size(max=500) String reason){}
 private ResponseEntity<?> unavailable(){return ResponseEntity.status(503).body(Map.of("message","文件与 APK 管理服务未配置"));}
 private long actor(HttpServletRequest request){return ((AuthenticatedUser)request.getAttribute(AuthenticationFilter.USER)).id();}
 private String trace(HttpServletRequest request){return (String)request.getAttribute(TraceFilter.TRACE_KEY);}
 @GetMapping("/storage/overview") public ResponseEntity<?> overview(){
  var s=services.getIfAvailable();return s==null?unavailable():ResponseEntity.ok(s.storage());
 }
 @PostMapping("/storage/deletions/retry") public ResponseEntity<?> retryDeletions(HttpServletRequest request){
  var s=services.getIfAvailable();if(s==null)return unavailable();
  int retried=s.retryDeletions();
  return ResponseEntity.ok(Map.of("retried",retried));
 }
 @GetMapping("/releases") public ResponseEntity<?> releases(){
  var s=services.getIfAvailable();return s==null?unavailable():ResponseEntity.ok(s.adminList());
 }
 @PostMapping(value="/releases",consumes=org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE) public ResponseEntity<?> create(@RequestParam String versionName,@RequestParam int versionCode,@RequestParam(required=false) String changelog,@RequestPart("file") MultipartFile file,HttpServletRequest request){
  var s=services.getIfAvailable();if(s==null)return unavailable();
  var result=s.create(versionName,versionCode,changelog,file,actor(request),trace(request));
  if(result.containsKey("error"))return ResponseEntity.status(409).body(result);
  return ResponseEntity.ok(result);
 }
 @PostMapping("/releases/{id}/publish") public ResponseEntity<?> publish(@PathVariable long id,HttpServletRequest request){
  var s=services.getIfAvailable();if(s==null)return unavailable();
  var result=s.publish(id,actor(request),trace(request));
  if(result.containsKey("error"))return ResponseEntity.status(409).body(result);
  return ResponseEntity.ok(result);
 }
 @PostMapping("/releases/{id}/retire") public ResponseEntity<?> retire(@PathVariable long id,@RequestBody(required=false) RetireInput input,HttpServletRequest request){
  var s=services.getIfAvailable();if(s==null)return unavailable();
  var result=s.retire(id,actor(request),trace(request));
  if(result.containsKey("error"))return ResponseEntity.status(409).body(result);
  return ResponseEntity.ok(result);
 }
}
