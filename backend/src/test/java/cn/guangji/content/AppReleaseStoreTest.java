package cn.guangji.content;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

class AppReleaseStoreTest {
 @TempDir Path directory;

 @Test void savesApkWithSizeAndSha256() throws Exception {
  AppReleaseStore store=new AppReleaseStore(directory.toString(),1024);
  byte[] bytes="apk-content".getBytes(StandardCharsets.UTF_8);
  var saved=store.save(new MockMultipartFile("file","guangji-1.0.apk","application/vnd.android.package-archive",bytes));
  assertEquals("guangji-1.0.apk",saved.fileName());
  assertEquals(bytes.length,saved.size());
  assertEquals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)),saved.sha256());
  assertTrue(Files.exists(store.resolve(saved.key())));
 }

 @Test void rejectsNonApkExtension() {
  AppReleaseStore store=new AppReleaseStore(directory.toString(),1024);
  var file=new MockMultipartFile("file","payload.zip","application/zip","data".getBytes(StandardCharsets.UTF_8));
  assertThrows(IllegalArgumentException.class,()->store.save(file));
 }

 @Test void rejectsOversizedFile() {
  AppReleaseStore store=new AppReleaseStore(directory.toString(),4);
  var file=new MockMultipartFile("file","app.apk","application/vnd.android.package-archive","12345".getBytes(StandardCharsets.UTF_8));
  assertThrows(IllegalArgumentException.class,()->store.save(file));
 }

 @Test void rejectsPathTraversalKey() {
  AppReleaseStore store=new AppReleaseStore(directory.toString(),1024);
  assertThrows(IllegalArgumentException.class,()->store.resolve("../app.apk"));
  assertThrows(IllegalArgumentException.class,()->store.resolve("00000000-0000-0000-0000-000000000000.apk/../../x"));
 }
}
