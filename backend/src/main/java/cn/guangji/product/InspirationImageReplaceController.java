package cn.guangji.product;

import cn.guangji.security.AuthenticatedUser;
import cn.guangji.security.AuthenticationFilter;
import cn.guangji.storage.ImageStore;
import jakarta.servlet.http.HttpServletRequest;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/** Replaces a private inspiration image atomically from the user's point of view. */
@RestController
@RequestMapping("/api/v1/inspirations")
@Profile("mysql")
public class InspirationImageReplaceController {
 private final JdbcTemplate db; private final ImageStore storage;
 public InspirationImageReplaceController(JdbcTemplate db,ImageStore storage){this.db=db;this.storage=storage;}
 private long user(HttpServletRequest request){return ((AuthenticatedUser)request.getAttribute(AuthenticationFilter.USER)).id();}
 @PutMapping(value="/{inspirationId}/images/{fileId}",consumes=MediaType.MULTIPART_FORM_DATA_VALUE) @Transactional
 public ResponseEntity<?> replace(@PathVariable long inspirationId,@PathVariable long fileId,@RequestPart("file") MultipartFile file,HttpServletRequest request)throws Exception{
  long owner=user(request);if(file.isEmpty()||file.getSize()>8*1024*1024)return ResponseEntity.badRequest().body(java.util.Map.of("message","图片须小于 8MB"));
  var old=db.queryForList("SELECT i.file_id,i.thumbnail_file_id FROM inspiration_images i JOIN inspirations n ON n.id=i.inspiration_id WHERE i.inspiration_id=? AND i.file_id=? AND n.user_id=?",inspirationId,fileId,owner);if(old.isEmpty())return ResponseEntity.notFound().build();
  byte[] original=png(file.getBytes()),thumb=thumbnail(original);String originalKey=storage.write(original),thumbKey=storage.write(thumb);
  try{db.update("INSERT INTO stored_files(owner_id,storage_key,purpose,mime_type,size_bytes) VALUES (?,?,'INSPIRATION_IMAGE','image/png',?)",owner,originalKey,original.length);long newFile=db.queryForObject("SELECT LAST_INSERT_ID()",Long.class);db.update("INSERT INTO stored_files(owner_id,storage_key,purpose,mime_type,size_bytes) VALUES (?,?,'INSPIRATION_THUMBNAIL','image/png',?)",owner,thumbKey,thumb.length);long newThumb=db.queryForObject("SELECT LAST_INSERT_ID()",Long.class);var row=old.get(0);db.update("UPDATE inspiration_images SET file_id=?,thumbnail_file_id=? WHERE inspiration_id=? AND file_id=?",newFile,newThumb,inspirationId,fileId);db.update("UPDATE stored_files SET detached_at=UTC_TIMESTAMP(6) WHERE id IN (?,?) AND owner_id=?",((Number)row.get("file_id")).longValue(),((Number)row.get("thumbnail_file_id")).longValue(),owner);return ResponseEntity.ok(java.util.Map.of("fileId",newFile,"thumbnailFileId",newThumb));}catch(Exception ex){storage.delete(originalKey);storage.delete(thumbKey);throw ex;}
 }
 private static byte[] png(byte[] bytes)throws Exception{BufferedImage image=ImageIO.read(new ByteArrayInputStream(bytes));if(image==null)throw new IllegalArgumentException("图片格式无效，仅支持可读取的 JPG 或 PNG 图片");if((long)image.getWidth()*image.getHeight()>30_000_000L)throw new IllegalArgumentException("图片分辨率超过 3000 万像素，请压缩后重试");var out=new ByteArrayOutputStream();if(!ImageIO.write(image,"png",out))throw new IllegalArgumentException("图片格式无效，仅支持可读取的 JPG 或 PNG 图片");return out.toByteArray();}
 private static byte[] thumbnail(byte[] bytes)throws Exception{BufferedImage source=ImageIO.read(new ByteArrayInputStream(bytes));int longest=Math.max(source.getWidth(),source.getHeight());if(longest<=480)return bytes;double scale=480d/longest;var target=new BufferedImage(Math.max(1,(int)Math.round(source.getWidth()*scale)),Math.max(1,(int)Math.round(source.getHeight()*scale)),BufferedImage.TYPE_INT_RGB);Graphics2D graphics=target.createGraphics();graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);graphics.drawImage(source,0,0,target.getWidth(),target.getHeight(),null);graphics.dispose();var out=new ByteArrayOutputStream();ImageIO.write(target,"png",out);return out.toByteArray();}
}
