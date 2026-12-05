package cn.guangji.common;

import java.util.Arrays;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/** Explicit CORS allowlist for the Android Capacitor WebView and deployed web UI. */
@Configuration
public class CorsConfiguration {
 @Bean CorsConfigurationSource corsConfigurationSource(@Value("${guangji.cors-allowed-origins:capacitor://localhost,http://localhost}") String origins){
  var config=new org.springframework.web.cors.CorsConfiguration();
  config.setAllowedOrigins(Arrays.stream(origins.split(",")).map(String::trim).filter(value->!value.isEmpty()).toList());
  config.setAllowedMethods(java.util.List.of("GET","POST","PUT","PATCH","DELETE","OPTIONS"));
  config.setAllowedHeaders(java.util.List.of("Authorization","Content-Type","Idempotency-Key","X-Requested-With"));
  config.setExposedHeaders(java.util.List.of("Content-Disposition","X-Trace-Id"));
  config.setAllowCredentials(true);config.setMaxAge(3600L);
  var source=new UrlBasedCorsConfigurationSource();source.registerCorsConfiguration("/api/**",config);return source;
 }
}
