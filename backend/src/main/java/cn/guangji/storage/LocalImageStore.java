package cn.guangji.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;

/** Local single-node image storage. Authorization is checked before calling this class. */
public final class LocalImageStore implements ImageStore {
 private final Path root;
 public LocalImageStore(String directory){root=Path.of(directory).toAbsolutePath().normalize();}
 private Path resolve(String key){if(key==null||!key.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(png|jpg)"))throw new IllegalArgumentException("Invalid image key");return root.resolve(key);}
 public String write(byte[] bytes,String extension)throws IOException{
  Files.createDirectories(root);if(Files.isSymbolicLink(root))throw new IOException("Image storage root must not be a symbolic link");
  if(!"png".equals(extension)&&!"jpg".equals(extension))throw new IOException("Unsupported image extension");
  String key=UUID.randomUUID()+"."+extension;Files.write(resolve(key),bytes,StandardOpenOption.CREATE_NEW);return key;
 }
 public Resource readable(String key){Path path=resolve(key);return !Files.isSymbolicLink(root)&&Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)?new FileSystemResource(path):null;}
 public void delete(String key)throws IOException{Path path=resolve(key);if(!Files.isDirectory(root,LinkOption.NOFOLLOW_LINKS))throw new IOException("Image storage root is unavailable or not a directory");if(Files.isSymbolicLink(path))throw new IOException("Refusing symbolic link");if(Files.exists(path,LinkOption.NOFOLLOW_LINKS)&&!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS))throw new IOException("Not a regular image file");Files.deleteIfExists(path);}
 @Override public void verify()throws IOException{Files.createDirectories(root);if(!Files.isDirectory(root,LinkOption.NOFOLLOW_LINKS)||Files.isSymbolicLink(root))throw new IOException("Image storage root is unavailable");}
}
