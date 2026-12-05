package cn.guangji.product;

import cn.guangji.credits.*;
import cn.guangji.security.*;
import jakarta.servlet.http.HttpServletRequest;
import java.io.*;
import java.security.MessageDigest;
import java.util.*;
import javax.imageio.ImageIO;
import org.springframework.context.annotation.Profile;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/** One explicit cloud request per frame; no video frame is persisted for free camera guidance. */
@RestController @RequestMapping("/api/v1/camera/sessions/{sessionId}/analysis") @Profile("mysql")
public class CameraCompositionController {
 private final JdbcTemplate db; private final AiTaskService tasks; private final AiTaskRunner runner; private final CameraReferenceService references;
 public CameraCompositionController(JdbcTemplate db,AiTaskService tasks,AiTaskRunner runner,CameraReferenceService references){this.db=db;this.tasks=tasks;this.runner=runner;this.references=references;}
 private long user(HttpServletRequest r){return ((AuthenticatedUser)r.getAttribute(AuthenticationFilter.USER)).id();}
 @PostMapping(consumes=MediaType.MULTIPART_FORM_DATA_VALUE) public ResponseEntity<?> analyze(@PathVariable long sessionId,@RequestHeader(value="Idempotency-Key",required=false) String key,@RequestPart("file") MultipartFile file,@RequestParam String frameId,@RequestParam(defaultValue="0") int shotIndex,HttpServletRequest r)throws Exception{
  long user=user(r);if(key==null||!key.matches("[A-Za-z0-9_-]{16,100}"))return ResponseEntity.badRequest().body(Map.of("message","请提供有效的幂等键"));if(frameId.length()>80||!frameId.matches("[A-Za-z0-9_-]+"))return ResponseEntity.badRequest().body(Map.of("message","画面标识无效"));
  var sessions=db.queryForList("SELECT reference_type,reference_id,reference_version,reference_snapshot FROM camera_sessions WHERE id=? AND user_id=? AND status='ACTIVE' AND expires_at>UTC_TIMESTAMP(6)",sessionId,user);if(sessions.isEmpty())return ResponseEntity.status(409).body(Map.of("message","拍摄会话已失效，请重新打开相机"));
  if(file.isEmpty()||file.getSize()>1024L*1024||!"image/jpeg".equalsIgnoreCase(file.getContentType()))return ResponseEntity.badRequest().body(Map.of("message","分析帧须为小于 1MB 的 JPEG"));byte[] image=file.getBytes();var decoded=ImageIO.read(new ByteArrayInputStream(image));if(decoded==null||Math.max(decoded.getWidth(),decoded.getHeight())>720)return ResponseEntity.badRequest().body(Map.of("message","分析帧最长边不能超过 720px"));
  var reference=sessions.get(0);var json=new com.fasterxml.jackson.databind.ObjectMapper();
  Object snapshot=reference.get("reference_snapshot");
  var context=snapshot==null?references.snapshot(user,reference):json.readTree(snapshot.toString());
  if(shotIndex<0 || (shotIndex>0 && !context.path("shots").has(shotIndex)))return ResponseEntity.badRequest().body(Map.of("message","分镜不存在"));
  String scene=json.writeValueAsString(Map.of("mode",reference.get("reference_type")==null?"FREE":"FOLLOW","method",context,"shotIndex",shotIndex,"previewAspectRatio",(double)decoded.getWidth()/decoded.getHeight()));
  String hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(image));var input=new AiTaskService.Input("COMPOSITION",scene,"构图辅助","手机",hash);var created=tasks.reserve(user,key,input);if("INSUFFICIENT".equals(created.error()))return ResponseEntity.status(409).body(Map.of("message","AI 额度不足；仍可直接拍照"));if(created.error()!=null)return ResponseEntity.status(409).body(Map.of("message","幂等键已用于其他请求"));
  if(created.created()&&!runner.submit(()->{if(tasks.start(created.id()))tasks.generate(created.id(),input,image);}))tasks.settle(created.id(),null,"AI 任务队列繁忙，额度已释放");var result=new HashMap<>(tasks.get(user,created.id()));result.put("frameId",frameId);return ResponseEntity.ok(result);
 }
}
