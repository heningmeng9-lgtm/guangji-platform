package cn.guangji.content;

import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

/** Public download entry. Only explicitly published APKs are exposed; no draft is reachable. */
@RestController @RequestMapping("/api/v1/app/releases")
public class AppReleaseController {
 private final ObjectProvider<AppReleaseService> services;
 public AppReleaseController(ObjectProvider<AppReleaseService> services){this.services=services;}
 @GetMapping("/latest") public ResponseEntity<?> latest(){
  var service=services.getIfAvailable();if(service==null)return ResponseEntity.status(503).body(java.util.Map.of("message","APK 发布服务未配置"));
  var latest=service.latest();
  return latest.isEmpty()?ResponseEntity.status(404).body(java.util.Map.of("message","暂无已发布的 Android 版本")):ResponseEntity.ok(latest);
 }
 @GetMapping("/latest/download") public ResponseEntity<Resource> download(){
  var service=services.getIfAvailable();if(service==null)return ResponseEntity.status(503).build();
  var download=service.download();
  if(download==null||!download.path().toFile().isFile())return ResponseEntity.notFound().build();
  String filename=("guangji-"+download.versionName()+".apk").replaceAll("[^0-9A-Za-z._-]","-");
  return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM)
   .header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.attachment().filename(filename,StandardCharsets.UTF_8).build().toString())
   .contentLength(download.path().toFile().length())
   .body(new FileSystemResource(download.path()));
 }
}
