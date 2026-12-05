package cn.guangji.common;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
@RestControllerAdvice
public class ApiExceptionHandler {
 @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class})
 public ResponseEntity<ApiResponse<Void>> badRequest(Exception ex, HttpServletRequest request) {
  return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ApiResponse<>("BAD_REQUEST", "请求参数无效", null, (String)request.getAttribute(TraceFilter.TRACE_KEY)));
 }
 @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
 public ResponseEntity<ApiResponse<Void>> tooLarge(Exception ex,HttpServletRequest request) {
  return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(new ApiResponse<>("PAYLOAD_TOO_LARGE","图片大小超过限制",null,(String)request.getAttribute(TraceFilter.TRACE_KEY)));
 }
 @ExceptionHandler(IllegalArgumentException.class)
 public ResponseEntity<ApiResponse<Void>> invalidContent(IllegalArgumentException ex,HttpServletRequest request) {
  String message=ex.getMessage()!=null&&ex.getMessage().startsWith("图片")?ex.getMessage():"请求内容无效";
  return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ApiResponse<>("INVALID_CONTENT",message,null,(String)request.getAttribute(TraceFilter.TRACE_KEY)));
 }
 @ExceptionHandler(IOException.class)
 public ResponseEntity<ApiResponse<Void>> storageUnavailable(IOException ex,HttpServletRequest request) {
  return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(new ApiResponse<>("STORAGE_UNAVAILABLE","图片存储暂时不可用，请稍后重试",null,(String)request.getAttribute(TraceFilter.TRACE_KEY)));
 }
}
