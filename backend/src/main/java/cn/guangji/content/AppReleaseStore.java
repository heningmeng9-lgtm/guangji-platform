package cn.guangji.content;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/** Local APK storage, intentionally separate from user image storage and its retention sweeper. */
@Service
public class AppReleaseStore {
 private final Path directory;private final long maxBytes;
 public record Saved(String fileName,String key,long size,String sha256){}
 public AppReleaseStore(@Value("${guangji.apk-dir:./data/apk}") String directory,@Value("${guangji.apk-max-bytes:125829120}") long maxBytes){
  this.directory=Path.of(directory).toAbsolutePath().normalize();this.maxBytes=maxBytes;
  try{Files.createDirectories(this.directory);}catch(IOException error){throw new IllegalStateException("无法创建 APK 存储目录",error);}
 }
 public Saved save(MultipartFile file){
  if(file==null||file.isEmpty())throw new IllegalArgumentException("请选择 APK 文件");
  if(file.getSize()>maxBytes)throw new IllegalArgumentException("APK 超过允许的 "+maxBytes+" 字节");
  String original=file.getOriginalFilename()==null?"app-release.apk":file.getOriginalFilename();
  if(!original.toLowerCase().endsWith(".apk"))throw new IllegalArgumentException("仅支持 .apk 文件");
  String key=UUID.randomUUID()+".apk";Path target=directory.resolve(key);Path temp=null;
  try{
   temp=Files.createTempFile(directory,"upload-", ".tmp");
   MessageDigest digest=MessageDigest.getInstance("SHA-256");
   long size=0;
   try(InputStream input=new DigestInputStream(file.getInputStream(),digest);var output=Files.newOutputStream(temp)){
    byte[] buffer=new byte[64*1024];int read;while((read=input.read(buffer))>0){size+=read;output.write(buffer,0,read);}
   }
   if(size!=file.getSize())throw new IOException("APK 上传不完整");
   try{Files.move(temp,target,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
   catch(AtomicMoveNotSupportedException ignored){Files.move(temp,target,StandardCopyOption.REPLACE_EXISTING);}
   temp=null;
   return new Saved(original,key,size,HexFormat.of().formatHex(digest.digest()));
  }catch(Exception error){
   throw new IllegalStateException("APK 保存失败",error);
  }finally{
   if(temp!=null)try{Files.deleteIfExists(temp);}catch(IOException ignored){}
  }
 }
 public Path resolve(String key){
  if(key==null||!key.matches("[a-f0-9-]{36}\\.apk"))throw new IllegalArgumentException("APK 存储键无效");
  Path path=directory.resolve(key).normalize();
  if(!path.startsWith(directory))throw new IllegalArgumentException("APK 存储键无效");
  return path;
 }
 public void delete(String key){try{Files.deleteIfExists(resolve(key));}catch(IOException ignored){}}
 public String directory(){return directory.toString();}
 public long usableBytes(){return directory.toFile().getUsableSpace();}
 public long totalBytes(){return directory.toFile().getTotalSpace();}
}
