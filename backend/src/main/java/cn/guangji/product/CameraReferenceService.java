package cn.guangji.product;

import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

/** Resolve references against authoritative publication and ownership state. */
@Service @Profile("mysql")
public class CameraReferenceService {
 private final JdbcTemplate db;
 public CameraReferenceService(JdbcTemplate db){this.db=db;}
 public String context(long user, Map<String,Object> session){
  var result=snapshot(user,session);
  return result.isEmpty()?"":result.toString();
 }
 private static final com.fasterxml.jackson.databind.ObjectMapper JSON=new com.fasterxml.jackson.databind.ObjectMapper();
 public com.fasterxml.jackson.databind.node.ObjectNode snapshot(long user, Map<String,Object> session){
  Object type=session.get("reference_type"), id=session.get("reference_id");
  if(type==null)return JSON.createObjectNode();
  List<Map<String,Object>> rows=switch(type.toString()){
   case "STYLE" -> db.queryForList("SELECT title,scene_type,people_count,device,subject_hint,photographer_hint,notes,version FROM photo_styles WHERE id=? AND status='PUBLISHED'",id);
   case "INSPIRATION" -> db.queryForList("SELECT title,note,place_note FROM inspirations WHERE id=? AND user_id=?",id,user);
   case "AI_PLAN" -> db.queryForList("SELECT m.content_json content FROM photo_assistant_messages m JOIN photo_assistant_conversations c ON c.id=m.conversation_id WHERE m.id=? AND c.user_id=? AND c.deleted_at IS NULL AND m.role='ASSISTANT' AND m.status='SUCCEEDED'",id,user);
   case "METHOD_DRAFT" -> db.queryForList("SELECT result_text content,1 version FROM ai_tasks WHERE id=? AND user_id=? AND kind IN ('METHOD_COMPOSE','METHOD_REVISE') AND status='SUCCEEDED'",id,user);
   case "PERSONAL_METHOD" -> db.queryForList("SELECT m.title,m.goal,v.content_json content,v.version FROM personal_photo_methods m JOIN personal_photo_method_versions v ON v.method_id=m.id AND v.version=COALESCE(?,m.current_version) WHERE m.id=? AND m.owner_id=? AND m.deleted_at IS NULL",session.get("reference_version"),id,user);
   default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"参考类型无效");
  };
  if(rows.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"拍摄参考不存在或不可访问");
  Map<String,Object> row=rows.get(0);
  Object expected=session.get("reference_version"), current=row.get("version");
  if(expected instanceof Number a && current instanceof Number b && a.longValue()!=b.longValue())throw new ResponseStatusException(HttpStatus.CONFLICT,"拍摄参考已更新，请从详情重新进入");
  if(row.containsKey("content")){
   try{
    var content=JSON.readTree(String.valueOf(row.get("content")));
    if("AI_PLAN".equals(type)){
     int index=expected instanceof Number n ? n.intValue()-1 : -1;
     var tip=content.path("tips").path(index);
     if(!tip.path("photographer").isTextual()||!tip.path("subject").isTextual())throw new IllegalArgumentException();
     var plan=JSON.createObjectNode();
     plan.put("title",PhotoPlan.select(content,index+1).title());
     if(tip.path("shots").isArray())plan.set("shots",tip.get("shots"));
     plan.set("preparation",content.path("preparation"));
     plan.set("photographer_hint",tip.path("photographer"));
     plan.set("subject_hint",tip.path("subject"));
     plan.put("version",index+1);
     return plan;
    }
    var plan=(com.fasterxml.jackson.databind.node.ObjectNode)content;
    if(session.get("plan") instanceof Number number) {
     if(session.get("draftTitle") instanceof String title)plan.put("title",title);
     if(session.get("draftGoal") instanceof String goal)plan.put("goal",goal);
     var selected=PhotoPlan.select(plan,number.intValue());
     var focus=JSON.createObjectNode();
     focus.put("title",selected.title());
     focus.put("goal",plan.path("goal").asText());
     focus.put("subject_hint",selected.subject());
     focus.put("photographer_hint",(selected.description()+" "+selected.photographer()).strip());
     if(selected.shots()!=null && selected.shots().isArray())focus.set("shots",selected.shots());
     focus.put("version",((Number)current).intValue());
     return focus;
    }
    if(plan.path("subjectHints").path(0).isObject()){
     var subjects=JSON.createArrayNode();
     var photographers=JSON.createArrayNode();
     for(var hint:plan.path("subjectHints")){
      subjects.add(hint.path("subject").asText());
      photographers.add(hint.path("photographer").asText());
     }
     plan.set("subjectHints",subjects);
     plan.set("photographerHints",photographers);
    }
    plan.put("version",((Number)current).intValue());
    return plan;
   }catch(Exception e){throw new ResponseStatusException(HttpStatus.CONFLICT,"方案已失效，请重新选择");}
  }
  return JSON.valueToTree(row);
 }
}
