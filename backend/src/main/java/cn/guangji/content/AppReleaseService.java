package cn.guangji.content;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

/** APK metadata. A release is downloadable only after an admin explicitly publishes it. */
@Service @Profile("mysql")
public class AppReleaseService {
 private final JdbcTemplate db;private final TransactionTemplate tx;private final AppReleaseStore store;
 public AppReleaseService(JdbcTemplate db,TransactionTemplate tx,AppReleaseStore store){this.db=db;this.tx=tx;this.store=store;}
 public Map<String,Object> adminList(){return Map.of("items",db.queryForList("SELECT id,version_name AS versionName,version_code AS versionCode,platform,file_name AS fileName,size_bytes AS sizeBytes,sha256,changelog,status,published_at AS publishedAt,created_at AS createdAt FROM app_releases ORDER BY version_code DESC,id DESC"));}
 public Map<String,Object> create(String versionName,int versionCode,String changelog,MultipartFile file,long admin,String trace){
  String name=versionName==null?"":versionName.strip();
  if(!name.matches("[0-9A-Za-z._-]{1,40}"))return Map.of("error","版本名需为 1-40 位字母、数字、点、下划线或短横线");
  if(versionCode<1)return Map.of("error","versionCode 必须为正整数");
  String note=changelog==null?null:changelog.strip();
  if(note!=null&&note.length()>2000)return Map.of("error","更新说明最多 2000 字");
  if(!db.queryForList("SELECT id FROM app_releases WHERE platform='ANDROID' AND version_code=?",versionCode).isEmpty())return Map.of("error","该 versionCode 已存在");
  AppReleaseStore.Saved saved;
  try{saved=store.save(file);}catch(IllegalArgumentException error){return Map.of("error",error.getMessage());}catch(Exception error){return Map.of("error","APK 保存失败");}
  try{
   db.update("INSERT INTO app_releases(version_name,version_code,platform,file_name,storage_key,size_bytes,sha256,changelog,created_by) VALUES(?,?,'ANDROID',?,?,?,?,?,?)",
    name,versionCode,saved.fileName(),saved.key(),saved.size(),saved.sha256(),note,admin);
   long id=db.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
   db.update("INSERT INTO admin_audit_logs(actor_id,action,target_type,target_id,reason,trace_id) VALUES(?,?,?,?,?,?)",admin,"APP_RELEASE_CREATED","APP_RELEASE",Long.toString(id),"上传 APK "+name+" ("+versionCode+")",trace);
   return Map.of("id",id,"status","DRAFT","sha256",saved.sha256());
  }catch(DuplicateKeyException error){
   store.delete(saved.key());return Map.of("error","该 versionCode 已存在");
  }catch(Exception error){
   store.delete(saved.key());return Map.of("error","APK 记录保存失败");
  }
 }
 public Map<String,Object> publish(long id,long admin,String trace){
  return tx.execute(status->{
   var rows=db.queryForList("SELECT version_name,version_code,status FROM app_releases WHERE id=? FOR UPDATE",id);
   if(rows.isEmpty())return Map.<String,Object>of("error","版本不存在");
   if("PUBLISHED".equals(rows.get(0).get("status")))return Map.<String,Object>of("error","该版本已发布");
   db.update("UPDATE app_releases SET status='RETIRED' WHERE platform='ANDROID' AND status='PUBLISHED' AND id<>?",id);
   db.update("UPDATE app_releases SET status='PUBLISHED',published_at=UTC_TIMESTAMP(6) WHERE id=?",id);
   db.update("INSERT INTO admin_audit_logs(actor_id,action,target_type,target_id,reason,trace_id) VALUES(?,?,?,?,?,?)",admin,"APP_RELEASE_PUBLISHED","APP_RELEASE",Long.toString(id),"发布 APK "+rows.get(0).get("version_name"),trace);
   return Map.<String,Object>of("id",id,"status","PUBLISHED");
  });
 }
 public Map<String,Object> retire(long id,long admin,String trace){
  int changed=db.update("UPDATE app_releases SET status='RETIRED' WHERE id=? AND status='PUBLISHED'",id);
  if(changed==0)return Map.of("error","只有已发布版本可以下架");
  db.update("INSERT INTO admin_audit_logs(actor_id,action,target_type,target_id,reason,trace_id) VALUES(?,?,?,?,?,?)",admin,"APP_RELEASE_RETIRED","APP_RELEASE",Long.toString(id),"下架 APK",trace);
  return Map.of("id",id,"status","RETIRED");
 }
 public Map<String,Object> latest(){
  var rows=db.queryForList("SELECT id,version_name AS versionName,version_code AS versionCode,file_name AS fileName,size_bytes AS sizeBytes,sha256,changelog,published_at AS publishedAt FROM app_releases WHERE platform='ANDROID' AND status='PUBLISHED' ORDER BY version_code DESC,id DESC LIMIT 1");
  return rows.isEmpty()?Map.of():rows.get(0);
 }
 public Download download(){
  var rows=db.queryForList("SELECT version_name,file_name,storage_key FROM app_releases WHERE platform='ANDROID' AND status='PUBLISHED' ORDER BY version_code DESC,id DESC LIMIT 1");
  if(rows.isEmpty())return null;
  var row=rows.get(0);Path path=store.resolve(String.valueOf(row.get("storage_key")));
  return new Download(path,String.valueOf(row.get("version_name")),String.valueOf(row.get("file_name")));
 }
 public record Download(Path path,String versionName,String fileName){}
 public Map<String,Object> storage(){
  var items=db.queryForList("SELECT purpose,COUNT(*) AS files,COALESCE(SUM(size_bytes),0) AS bytes FROM stored_files WHERE detached_at IS NULL GROUP BY purpose ORDER BY bytes DESC");
  Long total=db.queryForObject("SELECT COALESCE(SUM(size_bytes),0) FROM stored_files WHERE detached_at IS NULL",Long.class);
  var topUsers=db.queryForList("SELECT f.owner_id AS ownerId,u.account,COUNT(*) AS files,COALESCE(SUM(f.size_bytes),0) AS bytes FROM stored_files f LEFT JOIN users u ON u.id=f.owner_id WHERE f.detached_at IS NULL GROUP BY f.owner_id,u.account ORDER BY bytes DESC LIMIT 10");
  var queue=db.queryForList("SELECT COUNT(*) AS pending,COALESCE(SUM(attempts>0),0) AS retried,MAX(last_error) AS lastError FROM image_deletion_queue").get(0);
  Map<String,Object> result=new LinkedHashMap<>();
  result.put("byPurpose",items);result.put("totalBytes",total==null?0:total);result.put("topUsers",topUsers);
  result.put("deletionQueue",queue);result.put("apkBytes",db.queryForObject("SELECT COALESCE(SUM(size_bytes),0) FROM app_releases WHERE status<>'RETIRED'",Long.class));
  result.put("apkUsableBytes",store.usableBytes());result.put("apkTotalBytes",store.totalBytes());result.put("apkDirectory",store.directory());
  return result;
 }
 public int retryDeletions(){
  return db.update("UPDATE image_deletion_queue SET next_attempt_at=NULL,last_error=NULL WHERE attempts>0");
 }
}
