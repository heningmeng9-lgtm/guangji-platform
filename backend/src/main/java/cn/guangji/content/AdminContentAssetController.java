package cn.guangji.content;

import cn.guangji.common.TraceFilter;
import cn.guangji.security.AuthenticationFilter;
import cn.guangji.security.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

/** Auditable registry for the sources and permissions behind curated content. */
@RestController @RequestMapping("/api/v1/admin/content-assets") @Profile("mysql")
public class AdminContentAssetController {
 private final JdbcTemplate db;
 public AdminContentAssetController(JdbcTemplate db){this.db=db;}
 public record Input(@NotBlank @Pattern(regexp="STYLE|KNOWLEDGE") String targetType,long targetId,@NotBlank @Pattern(regexp="COVER|REFERENCE|EVIDENCE") String assetRole,@NotBlank @Size(max=1000) String assetUrl,@NotBlank @Size(max=160) String sourceName,@Size(max=1000) String sourceUrl,@NotBlank @Size(max=80) String licenseType,@Size(max=1000) String licenseProofUrl,@Size(max=1000) String notes) {}
 private boolean targetExists(String type,long id){return id>0&&!db.queryForList("SELECT id FROM "+("STYLE".equals(type)?"photo_styles":"knowledge_entries")+" WHERE id=?",id).isEmpty();}
 private ResponseEntity<?> missing(){return ResponseEntity.status(404).body(Map.of("message","内容不存在"));}
 @GetMapping public ResponseEntity<?> list(@RequestParam String targetType,@RequestParam long targetId){if(!targetExists(targetType,targetId))return missing();return ResponseEntity.ok(Map.of("items",db.queryForList("SELECT id,target_type AS targetType,target_id AS targetId,asset_role AS assetRole,asset_url AS assetUrl,source_name AS sourceName,source_url AS sourceUrl,license_type AS licenseType,license_proof_url AS licenseProofUrl,notes,created_at AS createdAt,updated_at AS updatedAt FROM admin_content_assets WHERE target_type=? AND target_id=? ORDER BY asset_role,id",targetType,targetId)));}
 @PostMapping public ResponseEntity<?> create(@Valid @RequestBody Input i,HttpServletRequest request){if(!targetExists(i.targetType(),i.targetId()))return missing();long actor=((AuthenticatedUser)request.getAttribute(AuthenticationFilter.USER)).id();db.update("INSERT INTO admin_content_assets(target_type,target_id,asset_role,asset_url,source_name,source_url,license_type,license_proof_url,notes,created_by) VALUES(?,?,?,?,?,?,?,?,?,?)",i.targetType(),i.targetId(),i.assetRole(),i.assetUrl().strip(),i.sourceName().strip(),blank(i.sourceUrl()),i.licenseType().strip(),blank(i.licenseProofUrl()),blank(i.notes()),actor);audit(actor,"CONTENT_ASSET_CREATED",i.targetType(),i.targetId(),request);return ResponseEntity.status(201).body(Map.of("id",db.queryForObject("SELECT LAST_INSERT_ID()",Long.class)));}
 @PutMapping("/{id}") public ResponseEntity<?> update(@PathVariable long id,@Valid @RequestBody Input i,HttpServletRequest request){if(!targetExists(i.targetType(),i.targetId()))return missing();long actor=((AuthenticatedUser)request.getAttribute(AuthenticationFilter.USER)).id();int changed=db.update("UPDATE admin_content_assets SET target_type=?,target_id=?,asset_role=?,asset_url=?,source_name=?,source_url=?,license_type=?,license_proof_url=?,notes=? WHERE id=?",i.targetType(),i.targetId(),i.assetRole(),i.assetUrl().strip(),i.sourceName().strip(),blank(i.sourceUrl()),i.licenseType().strip(),blank(i.licenseProofUrl()),blank(i.notes()),id);if(changed==0)return ResponseEntity.status(404).body(Map.of("message","素材记录不存在"));audit(actor,"CONTENT_ASSET_UPDATED",i.targetType(),i.targetId(),request);return ResponseEntity.ok(Map.of("updated",true));}
 @DeleteMapping("/{id}") public ResponseEntity<?> remove(@PathVariable long id,HttpServletRequest request){var rows=db.queryForList("SELECT target_type,target_id FROM admin_content_assets WHERE id=?",id);if(rows.isEmpty())return ResponseEntity.status(404).body(Map.of("message","素材记录不存在"));db.update("DELETE FROM admin_content_assets WHERE id=?",id);long actor=((AuthenticatedUser)request.getAttribute(AuthenticationFilter.USER)).id();audit(actor,"CONTENT_ASSET_REMOVED",(String)rows.get(0).get("target_type"),((Number)rows.get(0).get("target_id")).longValue(),request);return ResponseEntity.noContent().build();}
 private String blank(String value){return value==null||value.isBlank()?null:value.strip();}
 private void audit(long actor,String action,String type,long id,HttpServletRequest r){db.update("INSERT INTO admin_audit_logs(actor_id,action,target_type,target_id,reason,trace_id) VALUES(?,?,?,?,?,?)",actor,action,type,Long.toString(id),"素材来源/授权记录变更",r.getAttribute(TraceFilter.TRACE_KEY));}
}
