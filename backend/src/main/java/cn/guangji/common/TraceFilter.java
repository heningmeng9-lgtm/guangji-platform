package cn.guangji.common;
import java.io.IOException;
import java.util.UUID;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
@Component
@org.springframework.core.annotation.Order(0)
public class TraceFilter extends OncePerRequestFilter {
 public static final String TRACE_KEY = "guangji.traceId";
 @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws ServletException, IOException {
  String traceId = UUID.randomUUID().toString();
  request.setAttribute(TRACE_KEY, traceId); response.setHeader("X-Trace-Id", traceId);
  chain.doFilter(request, response);
 }
}
