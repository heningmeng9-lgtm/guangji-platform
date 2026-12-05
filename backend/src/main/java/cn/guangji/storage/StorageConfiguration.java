package cn.guangji.storage;

import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

@Configuration
public class StorageConfiguration {
 @Bean public ImageStore imageStore(@Value("${guangji.storage-provider:local}") String provider,@Value("${guangji.storage-dir}") String directory,@Value("${guangji.s3.endpoint:}") String endpoint,@Value("${guangji.s3.region:us-east-1}") String region,@Value("${guangji.s3.bucket:}") String bucket,@Value("${guangji.s3.access-key:}") String accessKey,@Value("${guangji.s3.secret-key:}") String secretKey,@Value("${guangji.s3.prefix:guangji}") String prefix,@Value("${guangji.s3.path-style:true}") boolean pathStyle) {
  if(provider==null||provider.isBlank()||provider.equalsIgnoreCase("local"))return new LocalImageStore(directory);
  if(!provider.equalsIgnoreCase("s3"))throw new IllegalArgumentException("Unsupported storage provider: "+provider);
  if(bucket.isBlank()||accessKey.isBlank()||secretKey.isBlank())throw new IllegalArgumentException("S3 bucket and credentials are required");
  var builder=S3Client.builder().region(Region.of(region)).credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey,secretKey))).forcePathStyle(pathStyle);
  if(!endpoint.isBlank())builder.endpointOverride(URI.create(endpoint));
  return new S3ImageStore(builder.build(),bucket,prefix);
 }
}
