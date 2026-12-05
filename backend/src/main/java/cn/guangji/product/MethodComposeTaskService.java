package cn.guangji.product;

import cn.guangji.credits.AiTaskService;
import cn.guangji.credits.AiModelGateway;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.core.JsonProcessingException;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** Builds a safe structured draft from the immutable task snapshots.  The task is
 * still billed/settled by AiTaskService and never writes a method by itself. */
@Service @Profile("mysql")
public class MethodComposeTaskService {
 private final JdbcTemplate db; private final ObjectMapper json; private final AiTaskService tasks; private final MethodDraftValidator validator; private final ObjectProvider<AiModelGateway> gateways;
 public MethodComposeTaskService(JdbcTemplate db,ObjectMapper json,AiTaskService tasks,MethodDraftValidator validator,ObjectProvider<AiModelGateway> gateways){this.db=db;this.json=json;this.tasks=tasks;this.validator=validator;this.gateways=gateways;}
 public void run(long taskId){
  if(!tasks.start(taskId))return;
  try{
   db.update("INSERT INTO ai_task_stage_events(task_id,stage,detail) VALUES(?,'ORGANIZING','正在整理已选择的私有灵感')",taskId);
   var rows=db.queryForList("SELECT inspiration_id,snapshot_json FROM ai_method_task_inspirations WHERE task_id=? ORDER BY position",taskId);
   if(rows.isEmpty())throw new IllegalArgumentException("任务缺少灵感快照");
   List<Long> ids=rows.stream().map(r->((Number)r.get("inspiration_id")).longValue()).toList();
   AiModelGateway gateway=gateways.getIfAvailable();if(gateway==null)throw new IllegalStateException("AI 模型未配置");
   StringBuilder material=new StringBuilder();for(var row:rows)material.append("<inspiration>").append(row.get("snapshot_json")).append("</inspiration>\n");
   // Provenance belongs to the server: the model should not be able to lose a
   // selected source merely by formatting its response differently.
   material.append("<selected-inspiration-ids>").append(ids).append("</selected-inspiration-ids>\n");
   var answers=db.queryForList("SELECT question_id,answer_text FROM ai_method_task_questions WHERE task_id=? AND answer_text IS NOT NULL ORDER BY position",taskId);for(var answer:answers)material.append("<user-answer key=\"").append(answer.get("question_id")).append("\">").append(answer.get("answer_text")).append("</user-answer>\n");
   String kind=String.valueOf(db.queryForObject("SELECT kind FROM ai_tasks WHERE id=?",Object.class,taskId));
   Exception invalid=null;
   for(int attempt=1;attempt<=2;attempt++){
    try{
     JsonNode draft=withSelectedSources(json.readTree(gateway.generate(new AiTaskService.Input(kind,material.toString(),"","")).strip()),ids);
     validator.validate(draft,ids);
     db.update("INSERT INTO ai_task_stage_events(task_id,stage,detail) VALUES(?,'VALIDATING_RESULT','结构化拍法草稿已通过服务端校验')",taskId);
     tasks.settle(taskId,json.writeValueAsString(draft));
     return;
    }catch(Exception error){
     invalid=error;
     if(attempt<2)db.update("INSERT INTO ai_task_stage_events(task_id,stage,detail) VALUES(?,'VALIDATING_RESULT',?)",taskId,"草稿未通过校验（"+reason(error)+"），正在重新整理");
    }
   }
   throw invalid==null?new IllegalArgumentException("拍法草稿无效"):invalid;
  }catch(Exception e){tasks.settle(taskId,null,"拍法草稿校验失败（"+reason(e)+"），额度已释放");}
 }
 private static JsonNode withSelectedSources(JsonNode draft,List<Long> ids){
  if(!draft.isObject())return draft;
  ObjectNode normalized=((ObjectNode)draft).deepCopy();
  ArrayNode sources=normalized.putArray("sourceInspirationIds");
  for(Long id:ids)sources.add(id);
  return normalized;
 }
 private static String reason(Exception error){
  if(error instanceof JsonProcessingException)return "AI 返回的内容不是合法 JSON";
  if(error instanceof IllegalArgumentException&&error.getMessage()!=null)return error.getMessage();
  return "AI 模型响应不可用";
 }
}
