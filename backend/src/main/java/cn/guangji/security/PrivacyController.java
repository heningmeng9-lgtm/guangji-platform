package cn.guangji.security;

import cn.guangji.storage.ImageStore;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

/** User-visible data controls; file bytes always flow through an authorization check. */
@RestController @RequestMapping("/api/v1/privacy") @Profile("mysql")
public class PrivacyController {
 private final JdbcTemplate db;private final ImageStore storage;private final ObjectMapper json;
 public PrivacyController(JdbcTemplate db,ImageStore storage,ObjectMapper json){this.db=db;this.storage=storage;this.json=json;}
 record Grant(@Min(1) long fileId,@Min(1) @Max(1440) int expiresInMinutes){}
 record DeleteRequest(@NotBlank String confirmation){}
 private long user(HttpServletRequest r){return ((AuthenticatedUser)r.getAttribute(AuthenticationFilter.USER)).id();}
 private String hash(String token)throws Exception{return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII)));}
 @GetMapping("/policy") public Object policy(){return Map.of("storage","文件使用私有对象存储，不提供公开对象 URL。","retentionDays",30,"detachedFileRule","已解除关联的私有文件在保留期结束后进入删除队列；删除失败会延迟重试。","exportRule","导出申请完成后仅通过一次受控下载提供。","deletionRule","账号注销申请需确认后进入人工处理，处理完成前账号及数据不会被直接删除。","temporaryAccessRule","临时访问链接最短 1 分钟、最长 24 小时，可随时撤销且不缓存。");}
 @GetMapping("/export") public ResponseEntity<?> export(HttpServletRequest r)throws Exception{long u=user(r);var result=new LinkedHashMap<String,Object>();result.put("profile",db.queryForList("SELECT account,nickname,bio,location,created_at createdAt FROM users WHERE id=?",u));result.put("legacyPlans",db.queryForList("SELECT id,title,shoot_at shootAt,created_at createdAt FROM light_plans WHERE user_id=?",u));result.put("inspirations",db.queryForList("SELECT id,title,note,source_url sourceUrl,place_note placeNote,group_name groupName,created_at createdAt FROM inspirations WHERE user_id=?",u));result.put("methods",db.queryForList("SELECT id,title,goal,current_version currentVersion,created_at createdAt,updated_at updatedAt FROM personal_photo_methods WHERE owner_id=?",u));result.put("methodVersions",db.queryForList("SELECT v.method_id methodId,v.version,v.origin,v.content_json content,v.created_at createdAt FROM personal_photo_method_versions v JOIN personal_photo_methods m ON m.id=v.method_id WHERE m.owner_id=?",u));result.put("works",db.queryForList("SELECT id,width,height,size_bytes bytes,source_type sourceType,caption,created_at createdAt FROM works WHERE owner_id=? AND deleted_at IS NULL",u));result.put("files",db.queryForList("SELECT id,purpose,mime_type mimeType,size_bytes sizeBytes,created_at createdAt,detached_at detachedAt FROM stored_files WHERE owner_id=?",u));result.put("privacyRequests",db.queryForList("SELECT request_type requestType,status,created_at createdAt,processed_at processedAt FROM privacy_requests WHERE user_id=?",u));byte[] bytes=json.writeValueAsBytes(result);return ResponseEntity.ok().contentType(org.springframework.http.MediaType.APPLICATION_JSON).header("Content-Disposition","attachment; filename=guangji-data-export.json").header("Cache-Control","no-store").body(new ByteArrayResource(bytes));}
 @PostMapping("/delete-requests") public ResponseEntity<?> deleteRequest(@Valid @RequestBody DeleteRequest input,HttpServletRequest r){if(!"DELETE MY ACCOUNT".equals(input.confirmation()))return ResponseEntity.badRequest().body(Map.of("message","请准确输入 DELETE MY ACCOUNT 确认申请"));long u=user(r);var pending=db.queryForList("SELECT id FROM privacy_requests WHERE user_id=? AND request_type='DELETE' AND status='PENDING'",u);if(!pending.isEmpty())return ResponseEntity.status(409).body(Map.of("message","已有待处理的账号注销申请"));db.update("INSERT INTO privacy_requests(user_id,request_type,details) VALUES(?,'DELETE','用户确认账号注销')",u);return ResponseEntity.status(202).body(Map.of("requested",true));}
 @GetMapping("/requests") public Object requests(HttpServletRequest r){return Map.of("items",db.queryForList("SELECT id,request_type requestType,status,details,created_at createdAt,processed_at processedAt FROM privacy_requests WHERE user_id=? ORDER BY id DESC",user(r)));}
 @GetMapping("/files/{fileId}") public ResponseEntity<?> ownerFile(@PathVariable long fileId,HttpServletRequest r){return serve(db.queryForList("SELECT storage_key FROM stored_files WHERE id=? AND owner_id=? AND detached_at IS NULL",fileId,user(r)));}
 @PostMapping("/file-grants") public ResponseEntity<?> grant(@Valid @RequestBody Grant input,HttpServletRequest r)throws Exception{long u=user(r);if(db.queryForObject("SELECT COUNT(*) FROM stored_files WHERE id=? AND owner_id=? AND detached_at IS NULL",Integer.class,input.fileId(),u)==0)return ResponseEntity.notFound().build();byte[] raw=new byte[32];new SecureRandom().nextBytes(raw);String token=Base64.getUrlEncoder().withoutPadding().encodeToString(raw);db.update("INSERT INTO file_access_grants(file_id,owner_id,token_hash,expires_at) VALUES(?,?,?,UTC_TIMESTAMP(6)+INTERVAL ? MINUTE)",input.fileId(),u,hash(token),input.expiresInMinutes());return ResponseEntity.status(201).body(Map.of("url","/api/v1/privacy/file-access/"+token,"expiresInMinutes",input.expiresInMinutes()));}
 @GetMapping("/file-access/{token}") public ResponseEntity<?> grantFile(@PathVariable String token)throws Exception{if(!token.matches("[A-Za-z0-9_-]{43}"))return ResponseEntity.notFound().build();return serve(db.queryForList("SELECT f.storage_key FROM file_access_grants g JOIN stored_files f ON f.id=g.file_id WHERE g.token_hash=? AND g.revoked_at IS NULL AND g.expires_at>UTC_TIMESTAMP(6) AND f.detached_at IS NULL",hash(token)));}
 @PostMapping("/storage/verify") public ResponseEntity<?> verify(HttpServletRequest r){var actor=(AuthenticatedUser)r.getAttribute(AuthenticationFilter.USER);if(actor.role()!=AuthenticatedUser.Role.ADMIN)return ResponseEntity.status(403).body(Map.of("message","需要管理员权限"));try{storage.verify();return ResponseEntity.ok(Map.of("verified",true));}catch(Exception e){return ResponseEntity.status(503).body(Map.of("message","对象存储验证失败","detail",e.getClass().getSimpleName()));}}
 private ResponseEntity<?> serve(java.util.List<Map<String,Object>> rows){if(rows.isEmpty())return ResponseEntity.notFound().build();try{Resource file=storage.readable((String)rows.get(0).get("storage_key"));return file==null?ResponseEntity.notFound().build():ResponseEntity.ok().header("Cache-Control","private, no-store").header("X-Content-Type-Options","nosniff").body(file);}catch(IllegalArgumentException e){return ResponseEntity.notFound().build();}}
}
