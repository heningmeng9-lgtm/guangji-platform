package cn.guangji;

import cn.guangji.storage.S3ImageStore;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class S3ImageStoreTest {
 @Test void writesReadsAndDeletesOnlyInsideConfiguredPrefix() throws Exception {
  S3Client client=mock(S3Client.class); when(client.putObject(any(PutObjectRequest.class),any(RequestBody.class))).thenReturn(PutObjectResponse.builder().build());
  S3ImageStore store=new S3ImageStore(client,"photos","guangji/private"); String key=store.write(new byte[]{1,2,3});
  assertTrue(key.matches("[0-9a-f-]{36}\\.png")); ArgumentCaptor<PutObjectRequest> put=ArgumentCaptor.forClass(PutObjectRequest.class);verify(client).putObject(put.capture(),any(RequestBody.class));assertTrue(put.getValue().key().matches("guangji/private/[0-9a-f-]{36}\\.png"));
  when(client.getObjectAsBytes(any(GetObjectRequest.class))).thenReturn(ResponseBytes.fromByteArray(GetObjectResponse.builder().build(),"ok".getBytes(StandardCharsets.UTF_8)));
  assertArrayEquals("ok".getBytes(StandardCharsets.UTF_8),store.readable(key).getInputStream().readAllBytes());
  store.delete(key);ArgumentCaptor<DeleteObjectRequest> delete=ArgumentCaptor.forClass(DeleteObjectRequest.class);verify(client).deleteObject(delete.capture());assertNotNull(delete.getValue().key());assertTrue(delete.getValue().key().endsWith(key));
 }
}
