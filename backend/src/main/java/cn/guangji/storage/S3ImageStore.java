package cn.guangji.storage;

import java.io.IOException;
import java.util.UUID;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;

/** S3-compatible private object storage. Authorization remains in controllers. */
public final class S3ImageStore implements ImageStore {
 private final S3Client client; private final String bucket; private final String prefix;
 public S3ImageStore(S3Client client,String bucket,String prefix){if(client==null||bucket==null||bucket.isBlank())throw new IllegalArgumentException("S3 client and bucket are required");this.client=client;this.bucket=bucket;this.prefix=prefix==null||prefix.isBlank()?"guangji":prefix.replaceAll("^/+|/+$","");}
 private String key(String value){if(value==null||!value.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.png"))throw new IllegalArgumentException("Invalid image key");return prefix+"/"+value;}
 @Override public String write(byte[] bytes,String extension)throws IOException{if(bytes==null||bytes.length==0)throw new IOException("Image bytes are empty");if(!"png".equals(extension)&&!"jpg".equals(extension))throw new IOException("Unsupported image extension");String value=UUID.randomUUID()+"."+extension;try{client.putObject(PutObjectRequest.builder().bucket(bucket).key(key(value)).contentType("jpg".equals(extension)?"image/jpeg":"image/png").build(),RequestBody.fromBytes(bytes));return value;}catch(S3Exception ex){throw new IOException("S3 image upload failed",ex);}}
 @Override public Resource readable(String value){try{ResponseBytes<GetObjectResponse> response=client.getObjectAsBytes(GetObjectRequest.builder().bucket(bucket).key(key(value)).build());byte[] bytes=response.asByteArray();return new ByteArrayResource(bytes){@Override public String getFilename(){return value;}};}catch(NoSuchKeyException ex){return null;}catch(S3Exception ex){if(ex.statusCode()==404)return null;throw new IllegalStateException("S3 image read failed",ex);}}
 @Override public void delete(String value)throws IOException{try{client.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(key(value)).build());}catch(S3Exception ex){if(ex.statusCode()!=404)throw new IOException("S3 image deletion failed",ex);}}
 @Override public void verify()throws IOException{try{client.headBucket(HeadBucketRequest.builder().bucket(bucket).build());}catch(S3Exception ex){throw new IOException("S3 bucket verification failed",ex);}}
}
