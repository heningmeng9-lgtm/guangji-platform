package cn.guangji.product;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** Strict allow-list validator for model/user drafts before persistence. */
@Component
public class MethodDraftValidator {
 private static final Set<String> FIELDS=Set.of("title","goal","conditions","assumptions","subjectHints","photographerHints","frameIdeas","notes","sourceInspirationIds");
 private static final Pattern META_INSTRUCTION=Pattern.compile("(?is).*(json|markdown|提示词|系统提示|系统指令|严格遵循|原始文本|输出格式).*" );
 private final ObjectMapper json;
 public MethodDraftValidator(ObjectMapper json){this.json=json;}
 public JsonNode validate(JsonNode value,List<Long> expected){
  if(value==null||!value.isObject())throw new IllegalArgumentException("拍法草稿必须为对象");
  Set<String> found=new HashSet<>();value.fieldNames().forEachRemaining(found::add);
  if(!FIELDS.equals(found))throw new IllegalArgumentException("拍法草稿字段无效");
  text(value,"title",32,true);text(value,"goal",500,true);
  for(String name:List.of("conditions","assumptions","notes")) array(value,name,10,500,false);
  array(value,"subjectHints",6,500,true);array(value,"photographerHints",6,500,true);
  JsonNode frames=value.path("frameIdeas");if(!frames.isArray()||frames.size()<1||frames.size()>3)throw new IllegalArgumentException("推荐画面格式无效");
  Set<String> hints=new HashSet<>();for(String name:List.of("subjectHints","photographerHints"))for(JsonNode hint:value.path(name))hints.add(hint.asText().strip());
  for(JsonNode frame:frames){if(!frame.isObject()||frame.size()!=2||!frame.has("title")||!frame.has("description"))throw new IllegalArgumentException("推荐画面格式无效");text(frame,"title",160,true);text(frame,"description",1000,true);String title=frame.path("title").asText().strip(),description=frame.path("description").asText().strip();if(title.length()<2||description.length()<4||hints.contains(description))throw new IllegalArgumentException("推荐画面内容不足");}
  JsonNode ids=value.path("sourceInspirationIds");if(!ids.isArray()||ids.size()!=expected.size())throw new IllegalArgumentException("灵感来源不一致");
  Set<Long> actual=new HashSet<>();for(JsonNode id:ids){if(!id.canConvertToLong()||!actual.add(id.longValue()))throw new IllegalArgumentException("灵感来源无效");}if(!actual.equals(new HashSet<>(expected)))throw new IllegalArgumentException("灵感来源不一致");
  return value;
 }
 private void array(JsonNode root,String name,int max,int textMax,boolean required){JsonNode a=root.path(name);if(!a.isArray()||a.size()>max||(required&&a.isEmpty()))throw new IllegalArgumentException(name+" 格式无效");for(JsonNode n:a){if(!n.isTextual())throw new IllegalArgumentException(name+" 格式无效");clean(n.asText(),textMax,true);}}
 private void text(JsonNode root,String name,int max,boolean required){JsonNode n=root.path(name);if(!n.isTextual()||(required&&n.asText().isBlank()))throw new IllegalArgumentException(name+" 不能为空");clean(n.asText(),max,required);}
 private void clean(String value,int max,boolean required){String v=value==null?"":value.strip();if((required&&v.isBlank())||v.length()>max||v.matches("(?is).*<(script|html|iframe)[^>]*>.*")||META_INSTRUCTION.matcher(v).matches())throw new IllegalArgumentException("文本内容无效");}
}
