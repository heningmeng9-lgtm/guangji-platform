package cn.guangji.credits;

import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Owns manual, administrator-reviewed AI credit orders. */
@Service @Profile("mysql")
public class CreditPurchaseService {
 private final JdbcTemplate db; private final CreditService credits;
 public CreditPurchaseService(JdbcTemplate db,CreditService credits){this.db=db;this.credits=credits;}
 public Map<String,Object> catalog(){return Map.of("items",db.queryForList("SELECT id,code,title,credits,price_minor priceMinor,currency FROM credit_packages WHERE enabled=1 ORDER BY sort_order,id"));}
 @Transactional public Map<String,Object> create(long user,long packageId,String key){
  expire(); var existing=db.queryForList("SELECT id,package_code_snapshot packageCode,title_snapshot title,credits_snapshot credits,price_minor priceMinor,currency,status,expires_at expiresAt FROM credit_orders WHERE buyer_id=? AND idempotency_key=?",user,key);
  if(!existing.isEmpty())return existing.get(0);
  var packs=db.queryForList("SELECT id,code,title,credits,price_minor,currency FROM credit_packages WHERE id=? AND enabled=1",packageId); if(packs.isEmpty())throw new IllegalArgumentException("套餐已下架或不存在"); var p=packs.get(0);
  db.update("INSERT INTO credit_orders(buyer_id,package_id,idempotency_key,package_code_snapshot,title_snapshot,credits_snapshot,price_minor,currency,status,expires_at) VALUES(?,?,?,?,?,?,?,?, 'PENDING_PAYMENT',DATE_ADD(UTC_TIMESTAMP(6),INTERVAL 48 HOUR))",user,packageId,key,p.get("code"),p.get("title"),p.get("credits"),p.get("price_minor"),p.get("currency"));
  return detail(user,db.queryForObject("SELECT LAST_INSERT_ID()",Long.class));
 }
 @Transactional public Map<String,Object> submit(long user,long orderId,String reference,String note){
  expire(); var rows=db.queryForList("SELECT id,status FROM credit_orders WHERE id=? AND buyer_id=? FOR UPDATE",orderId,user);if(rows.isEmpty())throw new NoSuchElementException("订单不存在");if(!"PENDING_PAYMENT".equals(String.valueOf(rows.get(0).get("status"))))throw new IllegalStateException("订单当前不能提交审核");
  db.update("UPDATE credit_orders SET status='PENDING_REVIEW',payment_reference=?,buyer_note=? WHERE id=?",cut(reference,120),cut(note,500),orderId);return detail(user,orderId);
 }
 @Transactional public Map<String,Object> approve(long admin,long orderId,String note){
  var rows=db.queryForList("SELECT buyer_id,credits_snapshot,status,price_minor,currency FROM credit_orders WHERE id=? FOR UPDATE",orderId);if(rows.isEmpty())throw new NoSuchElementException("订单不存在");var row=rows.get(0);if(!"PENDING_REVIEW".equals(String.valueOf(row.get("status"))))throw new IllegalStateException("订单不在待核验状态");long buyer=((Number)row.get("buyer_id")).longValue();
  db.update("INSERT IGNORE INTO credit_payment_records(order_id,buyer_id,amount_minor,currency) VALUES(?,?,?,?)",orderId,buyer,row.get("price_minor"),row.get("currency"));db.update("UPDATE credit_orders SET status='PAID',paid_at=UTC_TIMESTAMP(6),reviewed_by=?,reviewed_at=UTC_TIMESTAMP(6),review_note=? WHERE id=?",admin,cut(note,500),orderId);credits.grantPurchase(buyer,((Number)row.get("credits_snapshot")).longValue(),orderId);return adminDetail(orderId);
 }
 @Transactional public Map<String,Object> reject(long admin,long orderId,String note){var rows=db.queryForList("SELECT status FROM credit_orders WHERE id=? FOR UPDATE",orderId);if(rows.isEmpty())throw new NoSuchElementException("订单不存在");if(!"PENDING_REVIEW".equals(String.valueOf(rows.get(0).get("status"))))throw new IllegalStateException("订单不在待核验状态");db.update("UPDATE credit_orders SET status='CANCELLED',reviewed_by=?,reviewed_at=UTC_TIMESTAMP(6),review_note=? WHERE id=?",admin,cut(note,500),orderId);return adminDetail(orderId);}
 public List<Map<String,Object>> orders(long user){expire();return db.queryForList("SELECT id,package_code_snapshot packageCode,title_snapshot title,credits_snapshot credits,price_minor priceMinor,currency,status,payment_reference paymentReference,buyer_note buyerNote,review_note reviewNote,expires_at expiresAt,created_at createdAt,paid_at paidAt FROM credit_orders WHERE buyer_id=? ORDER BY id DESC LIMIT 50",user);}
 public List<Map<String,Object>> pendingReviews(){expire();return db.queryForList("SELECT o.id,o.buyer_id buyerId,u.account,u.nickname,o.title_snapshot title,o.credits_snapshot credits,o.price_minor priceMinor,o.currency,o.payment_reference paymentReference,o.buyer_note buyerNote,o.created_at createdAt FROM credit_orders o JOIN users u ON u.id=o.buyer_id WHERE o.status='PENDING_REVIEW' ORDER BY o.created_at");}
 public Map<String,Object> detail(long user,long id){var rows=db.queryForList("SELECT id,package_code_snapshot packageCode,title_snapshot title,credits_snapshot credits,price_minor priceMinor,currency,status,payment_reference paymentReference,buyer_note buyerNote,review_note reviewNote,expires_at expiresAt,created_at createdAt,paid_at paidAt FROM credit_orders WHERE id=? AND buyer_id=?",id,user);if(rows.isEmpty())throw new NoSuchElementException("订单不存在");return rows.get(0);}
 private Map<String,Object> adminDetail(long id){return db.queryForMap("SELECT id,status FROM credit_orders WHERE id=?",id);}
 private String cut(String value,int max){if(value==null)return null;String clean=value.strip();return clean.isEmpty()?null:clean.substring(0,Math.min(max,clean.length()));}
 private void expire(){db.update("UPDATE credit_orders SET status='EXPIRED' WHERE status='PENDING_PAYMENT' AND expires_at<=UTC_TIMESTAMP(6)");}
}
