package cn.guangji;

import cn.guangji.storage.LocalImageStore;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class LocalImageStoreTest {
 @TempDir Path root;
 @Test void writesReadsAndDeletesGeneratedImage()throws Exception{
  var store=new LocalImageStore(root.toString());String key=store.write(new byte[]{1,2,3});
  assertArrayEquals(new byte[]{1,2,3},store.readable(key).getInputStream().readAllBytes());store.delete(key);assertNull(store.readable(key));
 }
 @Test void preservesJpegExtension()throws Exception{
  var store=new LocalImageStore(root.toString());String key=store.write(new byte[]{1,2,3},"jpg");
  assertTrue(key.endsWith(".jpg"));assertArrayEquals(new byte[]{1,2,3},store.readable(key).getInputStream().readAllBytes());
 }
 @Test void rejectsNonImageKeysAndTraversal(){var store=new LocalImageStore(root.toString());assertThrows(IllegalArgumentException.class,()->store.readable("../secret.png"));assertThrows(IllegalArgumentException.class,()->store.delete("wrong.png"));}
}
