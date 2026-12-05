package cn.guangji.product;

import cn.guangji.security.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

/** A free-shoot session is intentionally separate from a plan and never consumes AI credit. */
@RestController @RequestMapping("/api/v1/camera/sessions") @Profile("mysql")
public class CameraSessionController {
 private final JdbcTemplate db; private final CameraReferenceService references;
 public CameraSessionController(JdbcTemplate db,CameraReferenceService references){this.db=db;this.references=references;}
 private long user(HttpServletRequest r){return ((AuthenticatedUser)r.getAttribute(AuthenticationFilter.USER)).id();}
 public record Open(@Pattern(regexp="|STYLE|PERSONAL_METHOD|AI_PLAN|METHOD_DRAFT") String referenceType,Long referenceId,Integer referenceVersion,Integer plan, String draftTitle, String draftGoal){ public Open(String type,Long id,Integer version){this(type,id,version,null,null,null);} }
 @org.springframework.transaction.annotation.Transactional
 @PostMapping public ResponseEntity<?> open(@Valid @RequestBody(required=false) Open input,HttpServletRequest r){
  long user=user(r); Open value=input==null?new Open("",null,null):input;
  if(value.referenceType()!=null&&!value.referenceType().isBlank()&&value.referenceId()==null)return ResponseEntity.badRequest().body(Map.of("message","带参考进入相机时需要参考编号"));
  var reference=new HashMap<String,Object>();
  reference.put("reference_type",blank(value.referenceType()));
  reference.put("reference_id",value.referenceId());
  reference.put("reference_version",value.referenceVersion());
  reference.put("plan",value.plan());
  if("METHOD_DRAFT".equals(value.referenceType()) && value.draftTitle()!=null && value.draftGoal()!=null){
   if(value.draftTitle().length()>160 || value.draftGoal().length()>1000)return ResponseEntity.badRequest().build();
   reference.put("draftTitle",value.draftTitle());reference.put("draftGoal",value.draftGoal());
  }
  var snapshot=references.snapshot(user,reference);
  db.update("UPDATE camera_sessions SET status='EXPIRED' WHERE user_id=? AND status='ACTIVE' AND expires_at<=UTC_TIMESTAMP(6)",user);
  db.update("INSERT INTO camera_sessions(user_id,reference_type,reference_id,reference_version,reference_snapshot,status,expires_at) VALUES(?,?,?,?,?, 'ACTIVE',DATE_ADD(UTC_TIMESTAMP(6),INTERVAL 2 HOUR))",user,blank(value.referenceType()),value.referenceId(),snapshot.has("version")?snapshot.get("version").asInt():null,snapshot.toString());
  long id=db.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
  return ResponseEntity.ok(detail(user,id));
 }
 @GetMapping("/{id}") public ResponseEntity<?> get(@PathVariable long id,HttpServletRequest r){try{return ResponseEntity.ok(detail(user(r),id));}catch(NoSuchElementException e){return ResponseEntity.notFound().build();}}
 @PostMapping("/{id}/close") public ResponseEntity<?> close(@PathVariable long id,HttpServletRequest r){int changed=db.update("UPDATE camera_sessions SET status='CLOSED' WHERE id=? AND user_id=? AND status='ACTIVE'",id,user(r));return changed==0?ResponseEntity.notFound().build():ResponseEntity.ok(Map.of("closed",true));}
 private Map<String,Object> detail(long user,long id){var rows=db.queryForList("SELECT id,reference_type referenceType,reference_id referenceId,reference_version referenceVersion,reference_snapshot methodSnapshot,status,created_at createdAt,expires_at expiresAt FROM camera_sessions WHERE id=? AND user_id=?",id,user);if(rows.isEmpty())throw new NoSuchElementException();var result=rows.get(0);return result;}
 private static String blank(String value){return value==null||value.isBlank()?null:value;}
}
