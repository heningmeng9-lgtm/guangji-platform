package cn.guangji.common;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;
@RestControllerAdvice(basePackages = "cn.guangji")
public class ApiEnvelopeAdvice implements ResponseBodyAdvice<Object> {
 @Override public boolean supports(MethodParameter method, Class<? extends HttpMessageConverter<?>> converter) { return !org.springframework.http.converter.ResourceHttpMessageConverter.class.isAssignableFrom(converter); }
 @Override public Object beforeBodyWrite(Object body, MethodParameter method, MediaType type, Class<? extends HttpMessageConverter<?>> converter, ServerHttpRequest request, ServerHttpResponse response) {
  if (body instanceof ApiResponse<?>) return body;
  HttpServletRequest servlet = ((ServletServerHttpRequest) request).getServletRequest();
  String trace = (String) servlet.getAttribute(TraceFilter.TRACE_KEY);
  int status = ((org.springframework.http.server.ServletServerHttpResponse) response).getServletResponse().getStatus();
  if (status >= 400) {
   String message = body instanceof Map<?, ?> map && map.get("message") instanceof String m ? m : "请求处理失败";
   return new ApiResponse<>("HTTP_" + status, message, body, trace);
  }
  return new ApiResponse<>("OK", "成功", body, trace);
 }
}
