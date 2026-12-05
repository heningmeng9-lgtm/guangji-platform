package cn.guangji.credits;

import cn.guangji.security.AuthenticatedUser;
import cn.guangji.security.AuthenticationFilter;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/v1/credits")
public class CreditController {
 private final ObjectProvider<CreditService> services;
 public CreditController(ObjectProvider<CreditService> services){this.services=services;}
 private long user(HttpServletRequest r){return ((AuthenticatedUser)r.getAttribute(AuthenticationFilter.USER)).id();}
 private ResponseEntity<?> unavailable(){return ResponseEntity.status(503).body(Map.of("message","额度服务未配置"));}
 @GetMapping("/me") public ResponseEntity<?> balance(HttpServletRequest r){var s=services.getIfAvailable();return s==null?unavailable():ResponseEntity.ok(s.balance(user(r)));}
 @GetMapping("/ledger") public ResponseEntity<?> ledger(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int pageSize,HttpServletRequest r){if(page<1||page>100000||pageSize<1||pageSize>100)return ResponseEntity.badRequest().body(Map.of("message","分页参数无效"));var s=services.getIfAvailable();return s==null?unavailable():ResponseEntity.ok(s.ledger(user(r),page,pageSize));}
}
