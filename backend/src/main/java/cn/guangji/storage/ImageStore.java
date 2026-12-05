package cn.guangji.storage;

import java.io.IOException;
import org.springframework.core.io.Resource;

/** Binary storage only; callers must authorize access before reading. */
public interface ImageStore {
 /** Stores an image with a generated key. Extensions are part of the key so original uploads can be retained. */
 String write(byte[] bytes, String extension) throws IOException;
 default String write(byte[] bytes) throws IOException { return write(bytes,"png"); }
 Resource readable(String key);
 void delete(String key) throws IOException;
 default void verify() throws IOException {}
}
