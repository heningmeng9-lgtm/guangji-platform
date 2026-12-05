package cn.guangji.credits;

import cn.guangji.security.*;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** Durable task SSE: reconnecting clients query the task; no access token is ever placed in the URL.
 *  Stages come from ai_task_stage_events written by the real pipeline, never from frontend copy. */
@RestController @RequestMapping("/api/v1/ai/tasks") @Profile("mysql") public class AiTaskSseController {
 private static final ExecutorService EVENTS=Executors.newCachedThreadPool(r->{Thread t=new Thread(r,"ai-task-events");t.setDaemon(true);return t;});
 private final AiTaskService tasks; private final JdbcTemplate db;
 public AiTaskSseController(AiTaskService tasks,JdbcTemplate db){this.tasks=tasks;this.db=db;}
 private long user(HttpServletRequest r){return ((AuthenticatedUser)r.getAttribute(AuthenticationFilter.USER)).id();}
 @GetMapping(value="/{id}/events",produces=MediaType.TEXT_EVENT_STREAM_VALUE) public SseEmitter events(@PathVariable long id,HttpServletRequest request){long owner=user(request);SseEmitter emitter=new SseEmitter(125_000L);EVENTS.execute(()->send(owner,id,emitter));return emitter;}
 private void send(long owner,long id,SseEmitter emitter){
  try{
   String priorStatus="";long lastStage=0;
   for(int i=0;i<300;i++){
    var task=tasks.get(owner,id);
    if(task.isEmpty()){emitter.send(SseEmitter.event().name("error").data(Map.of("message","任务不存在")));break;}
    String status=String.valueOf(task.get("status"));
    if(!status.equals(priorStatus)){
     emitter.send(SseEmitter.event().name("status").data(Map.of("taskId",id,"status",status)));
     if("NEEDS_INPUT".equals(status))emitter.send(SseEmitter.event().name("questions").data(Map.of("taskId",id,"questions",task.getOrDefault("questions",List.of()))));
     priorStatus=status;
    }
    var stages=db.queryForList("SELECT id,stage,detail,created_at AS createdAt FROM ai_task_stage_events WHERE task_id=? AND id>? ORDER BY id",id,lastStage);
    for(var stage:stages){
     lastStage=((Number)stage.get("id")).longValue();
     Map<String,Object> payload=new LinkedHashMap<>();
     payload.put("taskId",id);payload.put("stage",stage.get("stage"));payload.put("detail",stage.get("detail"));
     payload.put("createdAt",stage.get("createdAt"));
     emitter.send(SseEmitter.event().name("stage").data(payload));
    }
    if("SUCCEEDED".equals(status)){
     if("METHOD_COMPOSE".equals(task.get("kind"))||"METHOD_REVISE".equals(task.get("kind")))emitter.send(SseEmitter.event().name("draft").data(Map.of("taskId",id,"draft",task.get("resultText"))));
     var refs=db.queryForList("SELECT knowledge_id knowledgeId,knowledge_version knowledgeVersion,title FROM ai_task_references WHERE task_id=?",id);
     emitter.send(SseEmitter.event().name("sources").data(refs));
     emitter.send(SseEmitter.event().name("done").data(task));
     break;
    }
    if("FAILED".equals(status)||"TIMEOUT".equals(status)||"CANCELLED".equals(status)){
     Map<String,Object> payload=new LinkedHashMap<>();
     payload.put("taskId",id);payload.put("status",status);
     payload.put("message",task.get("errorMessage")==null?"任务失败":task.get("errorMessage").toString());
     emitter.send(SseEmitter.event().name("error").data(payload));
     break;
    }
    Thread.sleep(400);
   }
  }catch(IOException ignored){}catch(Exception error){try{emitter.send(SseEmitter.event().name("error").data(Map.of("message","任务事件暂不可用")));}catch(IOException ignored){}}finally{emitter.complete();}
 }
}
