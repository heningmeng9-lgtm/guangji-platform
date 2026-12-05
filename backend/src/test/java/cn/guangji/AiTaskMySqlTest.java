package cn.guangji;

import cn.guangji.credits.AiTaskService;
import cn.guangji.security.AuthService;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="GUANGJI_MYSQL_TEST",matches="true")
@SpringBootTest @ActiveProfiles("mysql")
class AiTaskMySqlTest {
 private static HttpServer server;
 @DynamicPropertySource static void config(DynamicPropertyRegistry properties){try{server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);server.createContext("/internal/inspiration",exchange->{exchange.getRequestBody().readAllBytes();byte[] bytes="{\"content\":\"Test pose suggestion\"}".getBytes(StandardCharsets.UTF_8);exchange.getResponseHeaders().set("Content-Type","application/json");exchange.sendResponseHeaders(200,bytes.length);try(var out=exchange.getResponseBody()){out.write(bytes);}});server.start();}catch(Exception e){throw new IllegalStateException(e);}properties.add("guangji.ai-url",()->"http://127.0.0.1:"+server.getAddress().getPort());properties.add("guangji.ai-token",()->"local-test-token");}
 @AfterAll static void close(){if(server!=null)server.stop(0);}
 @Autowired AiTaskService service; @Autowired AuthService auth; @Autowired JdbcTemplate db;
 @org.springframework.boot.test.mock.mockito.MockBean cn.guangji.credits.AiModelGateway gateway;
 @Test void concurrencySuccessAndTimeoutRecovery() throws Exception {
  String account="aitest_"+UUID.randomUUID().toString().replace("-","");auth.register(account,"test-password-123","AI test");long user=db.queryForObject("SELECT id FROM users WHERE account=?",Long.class,account);
  try {
   var input=new AiTaskService.Input("POSE","window","natural","phone");org.mockito.Mockito.when(gateway.generate(input)).thenReturn("Test pose suggestion");String key=UUID.randomUUID().toString();var pool=Executors.newFixedThreadPool(2);
   try{var a=pool.submit(()->service.reserve(user,key,input));var b=pool.submit(()->service.reserve(user,key,input));var first=a.get(15,TimeUnit.SECONDS);var second=b.get(15,TimeUnit.SECONDS);assertEquals(first.id(),second.id());assertNotEquals(first.created(),second.created());service.generate(first.id(),input);assertEquals("SUCCEEDED",service.get(user,first.id()).get("status"));service.settle(first.id(),"duplicate");var balance=db.queryForMap("SELECT available,reserved FROM ai_credit_accounts WHERE user_id=?",user);assertEquals(2,((Number)balance.get("available")).intValue());assertEquals(0,((Number)balance.get("reserved")).intValue());assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM ai_credit_ledger WHERE user_id=? AND event_type='CONSUME'",Integer.class,user));}finally{pool.shutdownNow();}
   db.update("UPDATE ai_credit_accounts SET available=1 WHERE user_id=?",user);
   var expired=service.reserve(user,UUID.randomUUID().toString(),input);db.update("UPDATE ai_tasks SET deadline=UTC_TIMESTAMP(6)-INTERVAL 1 SECOND WHERE id=?",expired.id());service.expire();service.settle(expired.id(),"late");assertEquals("TIMEOUT",service.get(user,expired.id()).get("status"));var balance=db.queryForMap("SELECT available,reserved FROM ai_credit_accounts WHERE user_id=?",user);assertEquals(1,((Number)balance.get("available")).intValue());assertEquals(0,((Number)balance.get("reserved")).intValue());assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM ai_credit_ledger WHERE user_id=? AND event_type='RELEASE' AND reference_key=?",Integer.class,user,Long.toString(expired.id())));
   var image=new AiTaskService.Input("ANALYSIS","","","","a".repeat(64));String imageKey=UUID.randomUUID().toString();var task=service.reserve(user,imageKey,image);
   assertEquals("KEY_CONFLICT",service.reserve(user,imageKey,new AiTaskService.Input("ANALYSIS","","","","b".repeat(64))).error());
   org.mockito.Mockito.when(gateway.analyze(org.mockito.Mockito.eq(image),org.mockito.Mockito.any())).thenReturn("看起来不错");
   service.generate(task.id(),image,new byte[]{1});assertEquals("FAILED",service.get(user,task.id()).get("status"));
   assertEquals(1,db.queryForObject("SELECT available FROM ai_credit_accounts WHERE user_id=?",Integer.class,user));
  }finally{db.update("UPDATE users SET status='DISABLED' WHERE id=?",user);}
 }
}
