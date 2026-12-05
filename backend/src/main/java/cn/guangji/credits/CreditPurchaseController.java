package cn.guangji.credits;

import cn.guangji.security.*;
import jakarta.servlet.http.HttpServletRequest;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/v1/credits") @Profile("mysql")
public class CreditPurchaseController {
 private final CreditPurchaseService purchases;
 private final boolean purchasesEnabled; private final String qrUrl,payeeName,instructions;
 public CreditPurchaseController(CreditPurchaseService purchases,@Value("${guangji.credit-purchases-enabled:false}") boolean purchasesEnabled,@Value("${guangji.manual-payment-qr-url:}") String qrUrl,@Value("${guangji.manual-payment-payee-name:}") String payeeName,@Value("${guangji.manual-payment-instructions:请扫码转账，转账后提交订单号等待人工核验。}") String instructions){this.purchases=purchases;this.purchasesEnabled=purchasesEnabled;this.qrUrl=qrUrl;this.payeeName=payeeName;this.instructions=instructions;}
 private long user(HttpServletRequest r){return ((AuthenticatedUser)r.getAttribute(AuthenticationFilter.USER)).id();}
 private void admin(HttpServletRequest r){if(((AuthenticatedUser)r.getAttribute(AuthenticationFilter.USER)).role()!=AuthenticatedUser.Role.ADMIN)throw new SecurityException("无权审核充值订单");}
 @GetMapping("/packages") public Object packages(){var catalog=new LinkedHashMap<>(purchases.catalog());catalog.put("purchaseEnabled",purchasesEnabled);catalog.put("manualPayment",Map.of("qrUrl",qrUrl,"payeeName",payeeName,"instructions",instructions));return catalog;}
 @GetMapping("/orders") public Object orders(HttpServletRequest r){return purchases.orders(user(r));}
 @PostMapping("/orders") public ResponseEntity<?> create(@RequestBody Map<String,Long> input,@RequestHeader("Idempotency-Key") String key,HttpServletRequest r){if(!purchasesEnabled)return unavailable();Long packageId=input.get("packageId");if(packageId==null||packageId<1||key==null||!key.matches("[A-Za-z0-9_-]{16,100}"))return ResponseEntity.badRequest().body(Map.of("message","请选择套餐并提供有效幂等键"));return ResponseEntity.status(HttpStatus.CREATED).body(purchases.create(user(r),packageId,key));}
 @PostMapping("/orders/{id}/submit") public ResponseEntity<?> submit(@PathVariable long id,@RequestBody Map<String,String> input,HttpServletRequest r){if(!purchasesEnabled)return unavailable();String reference=input.get("paymentReference");if(reference==null||reference.isBlank())return ResponseEntity.badRequest().body(Map.of("message","请填写付款流水号、付款时间或截图编号，方便人工核验"));return ResponseEntity.ok(purchases.submit(user(r),id,reference,input.get("buyerNote")));}
 @GetMapping("/admin/orders/pending") public Object pending(HttpServletRequest r){admin(r);return purchases.pendingReviews();}
 @PostMapping("/admin/orders/{id}/approve") public Object approve(@PathVariable long id,@RequestBody(required=false) Map<String,String> input,HttpServletRequest r){admin(r);return purchases.approve(user(r),id,input==null?null:input.get("note"));}
 @PostMapping("/admin/orders/{id}/reject") public Object reject(@PathVariable long id,@RequestBody(required=false) Map<String,String> input,HttpServletRequest r){admin(r);return purchases.reject(user(r),id,input==null?null:input.get("note"));}
 private ResponseEntity<?> unavailable(){return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("message","积分充值暂未开放"));}
 @ExceptionHandler({NoSuchElementException.class}) public ResponseEntity<?> missing(){return ResponseEntity.notFound().build();}
 @ExceptionHandler({SecurityException.class}) public ResponseEntity<?> forbidden(SecurityException e){return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message",e.getMessage()));}
}
