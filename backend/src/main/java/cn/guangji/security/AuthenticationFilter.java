package cn.guangji.security;
import cn.guangji.common.ApiResponse;
import cn.guangji.common.TraceFilter;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
@Component @Order(10)
public class AuthenticationFilter extends OncePerRequestFilter {
 public static final String USER = "guangji.authenticatedUser";
 private final ObjectProvider<SessionAuthenticator> authenticators;
 private final ObjectMapper json;
 public AuthenticationFilter(ObjectProvider<SessionAuthenticator> authenticators, ObjectMapper json) { this.authenticators=authenticators; this.json=json; }
 @Override protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain) throws ServletException, IOException {
  String path = req.getRequestURI(); String method = req.getMethod();
  boolean legacyPlanMutation=path.equals("/api/v1/plans")||path.matches("/api/v1/plans/[0-9]+/.+")||(!"GET".equals(method)&&path.matches("/api/v1/plans/[0-9]+"));
  boolean legacyPlanAdjacent=path.matches("/api/v1/(shared/plans|live/collaboration|ai/qa/tasks)(/.*)?")||path.matches("/api/v1/ai/tasks/[0-9]+/follow-ups(/.*)?")||("POST".equals(method)&&(path.equals("/api/v1/ai/tasks")||path.equals("/api/v1/ai/tasks/reference-image")))||path.equals("/api/v1/inspirations/plan-drafts")||path.matches("/api/v1/inspirations/[0-9]+/plans(/.*)?");
  if(path.matches("/api/v1/(community|photographers|creator|services|bookings|orders|after-sales|guides|requests|payments|settlements|shooting-plans)(/.*)?")||legacyPlanMutation||legacyPlanAdjacent){res.setStatus(410);res.setContentType(MediaType.APPLICATION_JSON_VALUE);json.writeValue(res.getOutputStream(),new ApiResponse<>("GONE","该旧业务已下线",null,(String)req.getAttribute(TraceFilter.TRACE_KEY)));return;}
  if ("GET".equals(method) && path.equals("/api/v1/community/tag-support")) { chain.doFilter(req,res); return; }
  // Community card images are fetched anonymously by the public feed. Keep this
  // explicit prefix/suffix check alongside the stricter routes below so a
  // published post's image list is never mistaken for an authenticated action.
  if ("GET".equals(method) && path.startsWith("/api/v1/community/posts/") && path.endsWith("/images")) { chain.doFilter(req,res); return; }
  if ("GET".equals(method) && path.startsWith("/api/v1/community/images/")) { chain.doFilter(req,res); return; }
  if ("GET".equals(method) && (path.matches("/api/v1/photographers/[0-9]+/reviews") || path.matches("/api/v1/shared/plans/[A-Za-z0-9_-]{43}") || path.matches("/api/v1/privacy/file-access/[A-Za-z0-9_-]{43}"))) { chain.doFilter(req,res); return; }
  if (("GET".equals(method) || "POST".equals(method)) && path.matches("/api/v1/live/collaboration/[A-Za-z0-9_-]{43}(/feedback|/messages|/media/[0-9]+)?")) { chain.doFilter(req,res); return; }
  // 免登录同行通过分享页向发起人发送"已到位"提醒，属于只读协作通道的公开动作。
  if ("POST".equals(method) && path.matches("/api/v1/shared/plans/[A-Za-z0-9_-]{43}/arrive")) { chain.doFilter(req,res); return; }
  if ("POST".equals(method) && path.equals("/api/v1/events/share-view")) { chain.doFilter(req,res); return; }
  // Public Android release metadata/download. Drafts remain admin-only.
  if ("GET".equals(method) && (path.equals("/api/v1/app/releases/latest") || path.equals("/api/v1/app/releases/latest/download"))) { chain.doFilter(req,res); return; }
  if ("OPTIONS".equals(method) || !path.startsWith("/api/v1/") || ("POST".equals(method) && (path.equals("/api/v1/auth/login") || path.equals("/api/v1/auth/register") || path.equals("/api/v1/auth/password/reset/request") || path.equals("/api/v1/auth/password/reset/confirm") || path.equals("/api/v1/assistant/guest/messages") || path.equals("/api/v1/assistant/guest/analysis"))) || ("GET".equals(method) && (path.equals("/api/v1/auth/captcha") || path.equals("/api/v1/status") || path.equals("/api/v1/status/ai") || path.equals("/api/v1/styles") || path.matches("/api/v1/styles/[0-9]+") || path.equals("/api/v1/community/posts") || path.matches("/api/v1/community/posts/[0-9]+(/comments|/images)?") || path.matches("/api/v1/community/images/[0-9]+") || path.matches("/api/v1/users/[0-9]+(/posts)?") || path.equals("/api/v1/guides") || path.matches("/api/v1/guides/[0-9]+(/cover)?") || path.equals("/api/v1/photographers") || path.matches("/api/v1/photographers/[0-9]+(/services|/availability|/cover)?") || path.equals("/api/v1/knowledge") || path.matches("/api/v1/knowledge/[0-9]+")))) { chain.doFilter(req,res); return; }
  String header=req.getHeader("Authorization"); var authenticator=authenticators.getIfAvailable();
  var user = authenticator != null && header != null && header.startsWith("Bearer ") ? authenticator.authenticate(header.substring(7)) : java.util.Optional.<AuthenticatedUser>empty();
  if (user.isEmpty()) { res.setStatus(401); res.setContentType(MediaType.APPLICATION_JSON_VALUE); json.writeValue(res.getOutputStream(),new ApiResponse<>("UNAUTHORIZED","请先登录",null,(String)req.getAttribute(TraceFilter.TRACE_KEY))); return; }
  if (path.startsWith("/api/v1/admin/")) {boolean contentPath=path.startsWith("/api/v1/admin/knowledge")||path.startsWith("/api/v1/admin/styles")||path.startsWith("/api/v1/admin/content-assets");boolean allowed=user.get().role()==AuthenticatedUser.Role.ADMIN||(user.get().role()==AuthenticatedUser.Role.CONTENT_ADMIN&&contentPath);if(!allowed){res.setStatus(403);res.setContentType(MediaType.APPLICATION_JSON_VALUE);json.writeValue(res.getOutputStream(),new ApiResponse<>("FORBIDDEN","无权访问",null,(String)req.getAttribute(TraceFilter.TRACE_KEY)));return;}}
  req.setAttribute(USER,user.get()); chain.doFilter(req,res);
 }
}
