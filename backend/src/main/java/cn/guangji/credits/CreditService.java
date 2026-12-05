package cn.guangji.credits;

import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service @Profile("mysql")
public class CreditService {
 private static final long INITIAL_FREE_CREDITS=3;
 private final JdbcTemplate db;
 public CreditService(JdbcTemplate db){this.db=db;}
 @Transactional public void ensureAccount(long userId){
  int inserted=db.update("INSERT IGNORE INTO ai_credit_accounts(user_id,available,reserved) VALUES (?,?,0)",userId,INITIAL_FREE_CREDITS);
  if(inserted==1)db.update("INSERT INTO ai_credit_ledger(user_id,event_type,available_delta,reserved_delta,reference_key) VALUES (?,'INITIAL_GRANT',?,0,'initial')",userId,INITIAL_FREE_CREDITS);
 }
 @Transactional public Map<String,Object> balance(long userId){ensureAccount(userId);var balance=db.queryForMap("SELECT a.available,a.reserved,u.unlimited_ai_credits AS unlimited FROM ai_credit_accounts a JOIN users u ON u.id=a.user_id WHERE a.user_id=?",userId);return balance;}
 @Transactional public void grantPurchase(long userId,long amount,long orderId){
  if(amount<=0)throw new IllegalArgumentException("Invalid credit purchase amount");
  ensureAccount(userId);db.queryForObject("SELECT user_id FROM ai_credit_accounts WHERE user_id=? FOR UPDATE",Long.class,userId);
  int inserted=db.update("INSERT IGNORE INTO ai_credit_ledger(user_id,event_type,available_delta,reserved_delta,reference_key) VALUES (?,'PURCHASE',?,0,?)",userId,amount,"credit-order:"+orderId);
  if(inserted==1)db.update("UPDATE ai_credit_accounts SET available=available+? WHERE user_id=?",amount,userId);
 }
 @Transactional public boolean revokePurchase(long userId,long amount,long orderId){
  if(amount<=0)throw new IllegalArgumentException("Invalid credit refund amount");
  ensureAccount(userId); db.queryForObject("SELECT user_id FROM ai_credit_accounts WHERE user_id=? FOR UPDATE",Long.class,userId);
  Long available=db.queryForObject("SELECT available FROM ai_credit_accounts WHERE user_id=?",Long.class,userId);
  if(available==null||available<amount)return false;
  int inserted=db.update("INSERT IGNORE INTO ai_credit_ledger(user_id,event_type,available_delta,reserved_delta,reference_key) VALUES (?,'REFUND',?,0,?)",userId,-amount,"credit-order:"+orderId);
  if(inserted==1)db.update("UPDATE ai_credit_accounts SET available=available-? WHERE user_id=?",amount,userId);
  return true;
 }
 @Transactional public boolean consume(long userId,String referenceKey){
  ensureAccount(userId);db.queryForObject("SELECT user_id FROM ai_credit_accounts WHERE user_id=? FOR UPDATE",Long.class,userId);
  Boolean unlimited=db.queryForObject("SELECT unlimited_ai_credits FROM users WHERE id=?",Boolean.class,userId);if(Boolean.TRUE.equals(unlimited))return true;
  int changed=db.update("UPDATE ai_credit_accounts SET available=available-1 WHERE user_id=? AND available>=1",userId);if(changed==0)return false;
  db.update("INSERT INTO ai_credit_ledger(user_id,event_type,available_delta,reserved_delta,reference_key) VALUES (?,'CONSUME',-1,0,?)",userId,referenceKey);return true;
 }
 @Transactional public Map<String,Object> ledger(long userId,int page,int size){ensureAccount(userId);var items=db.queryForList("SELECT id,event_type AS eventType,available_delta AS availableDelta,reserved_delta AS reservedDelta,reference_key AS referenceKey,created_at AS createdAt FROM ai_credit_ledger WHERE user_id=? ORDER BY id DESC LIMIT ? OFFSET ?",userId,size,(page-1)*size);Long total=db.queryForObject("SELECT COUNT(*) FROM ai_credit_ledger WHERE user_id=?",Long.class,userId);return Map.of("items",items,"page",page,"pageSize",size,"total",total);}
}
