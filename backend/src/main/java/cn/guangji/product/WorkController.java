package cn.guangji.product;

import cn.guangji.security.*;
import cn.guangji.storage.ImageStore;
import jakarta.servlet.http.HttpServletRequest;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/** Owns user photos independently of historical plan media. */
@RestController @RequestMapping("/api/v1/works") @Profile("mysql")
public class WorkController {
 private final JdbcTemplate db; private final ImageStore storage; private final TransactionTemplate tx;
 @Value("${guangji.work-quota-bytes:209715200}") private long workQuotaBytes;
 public WorkController(JdbcTemplate db,ImageStore storage,TransactionTemplate tx){this.db=db;this.storage=storage;this.tx=tx;}
 private long user(HttpServletRequest r){return ((AuthenticatedUser)r.getAttribute(AuthenticationFilter.USER)).id();}
 @GetMapping public ResponseEntity<?> list(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="24") int pageSize,HttpServletRequest r){
  if(page<1||pageSize<1||pageSize>60)return ResponseEntity.badRequest().body(Map.of("message","分页参数无效"));long user=user(r);var items=db.queryForList("SELECT w.id,w.width,w.height,w.bytes,w.source_type sourceType,w.source_id sourceId,w.caption,w.created_at createdAt,COALESCE(w.thumbnail_file_id,w.file_id) previewFileId FROM works w WHERE w.owner_id=? AND w.deleted_at IS NULL ORDER BY w.id DESC LIMIT ? OFFSET ?",user,pageSize,(page-1)*pageSize);long total=db.queryForObject("SELECT COUNT(*) FROM works WHERE owner_id=? AND deleted_at IS NULL",Long.class,user);return ResponseEntity.ok(Map.of("items",items,"page",page,"pageSize",pageSize,"total",total));
 }
 @PostMapping(consumes=MediaType.MULTIPART_FORM_DATA_VALUE) public ResponseEntity<?> upload(@RequestPart("file") MultipartFile file,@RequestParam(required=false) Long sessionId,@RequestParam(required=false) String caption,HttpServletRequest r)throws Exception{
  long user=user(r);if(file.isEmpty()||file.getSize()>16L*1024*1024)return ResponseEntity.badRequest().body(Map.of("message","照片须小于 16MB"));
  Long used=db.queryForObject("SELECT COALESCE(SUM(bytes),0) FROM works WHERE owner_id=? AND deleted_at IS NULL",Long.class,user);
  if(used!=null&&used+file.getSize()>workQuotaBytes)return ResponseEntity.status(409).body(Map.of("message","作品空间已满，请删除部分作品后再保存"));
  BufferedImage source=ImageIO.read(new ByteArrayInputStream(file.getBytes()));if(source==null||source.getWidth()<1||source.getHeight()<1||(long)source.getWidth()*source.getHeight()>30_000_000L)return ResponseEntity.badRequest().body(Map.of("message","照片格式或尺寸无效"));
  Map<String,Object> session=null;if(sessionId!=null){var sessions=db.queryForList("SELECT reference_type,reference_id,reference_version FROM camera_sessions WHERE id=? AND user_id=? AND status='ACTIVE' AND expires_at>UTC_TIMESTAMP(6)",sessionId,user);if(sessions.isEmpty())return ResponseEntity.status(409).body(Map.of("message","拍摄会话已失效，请重新打开相机"));session=sessions.get(0);}
  byte[] original=file.getBytes();ByteArrayOutputStream thumbBytes=new ByteArrayOutputStream();BufferedImage thumb=thumbnail(source);ImageIO.write(thumb,"jpg",thumbBytes);
  String originalKey=null,thumbKey=null;try{originalKey=storage.write(original,"jpg");thumbKey=storage.write(thumbBytes.toByteArray(),"jpg");db.update("INSERT INTO stored_files(owner_id,storage_key,purpose,mime_type,size_bytes) VALUES(?,?, 'WORK_IMAGE','image/jpeg',?)",user,originalKey,original.length);long fileId=db.queryForObject("SELECT LAST_INSERT_ID()",Long.class);db.update("INSERT INTO stored_files(owner_id,storage_key,purpose,mime_type,size_bytes) VALUES(?,?, 'WORK_THUMBNAIL','image/jpeg',?)",user,thumbKey,thumbBytes.size());long thumbId=db.queryForObject("SELECT LAST_INSERT_ID()",Long.class);db.update("INSERT INTO works(owner_id,file_id,thumbnail_file_id,width,height,bytes,source_type,source_id,source_version,caption) VALUES(?,?,?,?,?,?,?,?,?,?)",user,fileId,thumbId,source.getWidth(),source.getHeight(),original.length,session==null?null:session.get("reference_type"),session==null?null:session.get("reference_id"),session==null?null:session.get("reference_version"),caption==null?null:caption.strip().substring(0,Math.min(500,caption.strip().length())));long id=db.queryForObject("SELECT LAST_INSERT_ID()",Long.class);return ResponseEntity.status(201).body(Map.of("id",id,"saved",true));}catch(Exception e){if(originalKey!=null)try{storage.delete(originalKey);}catch(Exception ignored){}if(thumbKey!=null)try{storage.delete(thumbKey);}catch(Exception ignored){}throw e;}
 }
 @GetMapping("/{id}/image") public ResponseEntity<Resource> image(@PathVariable long id,@RequestParam(defaultValue="false") boolean thumbnail,HttpServletRequest r){return serve(id,thumbnail,user(r));}
 @PostMapping("/{id}/inspiration") public ResponseEntity<?> collect(@PathVariable long id,HttpServletRequest r){long u=user(r);var rows=db.queryForList("SELECT id,caption FROM works WHERE id=? AND owner_id=? AND deleted_at IS NULL",id,u);if(rows.isEmpty())return ResponseEntity.notFound().build();var row=rows.get(0);db.update("INSERT INTO inspirations(user_id,title,note,source_type,source_ref) VALUES(?,?,?,?,?)",u,"我的作品",row.get("caption"),"WORK",String.valueOf(id));long inspiration=db.queryForObject("SELECT LAST_INSERT_ID()",Long.class);var image=db.queryForList("SELECT file_id,thumbnail_file_id FROM works WHERE id=? AND owner_id=?",id,u).get(0);db.update("INSERT INTO inspiration_images(inspiration_id,file_id,thumbnail_file_id,position) VALUES(?,?,?,0)",inspiration,image.get("file_id"),image.get("thumbnail_file_id"));return ResponseEntity.status(201).body(Map.of("id",inspiration));}
 @DeleteMapping("/{id}") public ResponseEntity<?> delete(@PathVariable long id,HttpServletRequest r){long user=user(r);Boolean deleted=tx.execute(status->{var rows=db.queryForList("SELECT file_id,thumbnail_file_id FROM works WHERE id=? AND owner_id=? AND deleted_at IS NULL FOR UPDATE",id,user);if(rows.isEmpty())return false;db.update("UPDATE works SET deleted_at=UTC_TIMESTAMP(6) WHERE id=? AND owner_id=? AND deleted_at IS NULL",id,user);for(var row:rows){Object file=row.get("file_id");if(file instanceof Number number)db.update("UPDATE stored_files SET detached_at=UTC_TIMESTAMP(6) WHERE id=? AND detached_at IS NULL",number.longValue());Object thumb=row.get("thumbnail_file_id");if(thumb instanceof Number number)db.update("UPDATE stored_files SET detached_at=UTC_TIMESTAMP(6) WHERE id=? AND detached_at IS NULL",number.longValue());}return true;});return Boolean.TRUE.equals(deleted)?ResponseEntity.noContent().build():ResponseEntity.notFound().build();}
 private ResponseEntity<Resource> serve(long id,boolean thumbnail,long user){var rows=db.queryForList("SELECT f.storage_key FROM works w JOIN stored_files f ON f.id="+(thumbnail?"COALESCE(w.thumbnail_file_id,w.file_id)":"w.file_id")+" WHERE w.id=? AND w.owner_id=? AND w.deleted_at IS NULL",id,user);if(rows.isEmpty())return ResponseEntity.notFound().build();Resource body=storage.readable(String.valueOf(rows.get(0).get("storage_key")));return body==null?ResponseEntity.notFound().build():ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).body(body);}
 private static BufferedImage thumbnail(BufferedImage source){int max=480;double scale=Math.min(1d,(double)max/Math.max(source.getWidth(),source.getHeight()));BufferedImage result=new BufferedImage(Math.max(1,(int)Math.round(source.getWidth()*scale)),Math.max(1,(int)Math.round(source.getHeight()*scale)),BufferedImage.TYPE_INT_RGB);Graphics2D g=result.createGraphics();g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);g.drawImage(source,0,0,result.getWidth(),result.getHeight(),null);g.dispose();return result;}
}
