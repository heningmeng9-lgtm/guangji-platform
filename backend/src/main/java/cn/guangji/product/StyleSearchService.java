package cn.guangji.product;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** Optional ES keyword-search accelerator. SQL remains the source of truth. */
@Service
@org.springframework.context.annotation.Profile("mysql")
public class StyleSearchService {
 private static final org.slf4j.Logger log=org.slf4j.LoggerFactory.getLogger(StyleSearchService.class);
 private static final String INDEX="guangji-photo-styles-v1";
 private final JdbcTemplate db; private final ObjectMapper json; private final boolean enabled; private final String url;
 private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
 public StyleSearchService(JdbcTemplate db,ObjectMapper json,@Value("${guangji.style-search.enabled:false}") boolean enabled,@Value("${guangji.style-search.url:http://127.0.0.1:9200}") String url){this.db=db;this.json=json;this.enabled=enabled;this.url=url.replaceAll("/+$","");}
 static Map<String,Object> indexDefinition(){
  Map<String,Object> properties=new LinkedHashMap<>();
  for(String field:List.of("title","searchText"))properties.put(field,Map.of("type","text"));
  for(String field:List.of("scene","peopleCount","device","lightTime","theme","status"))properties.put(field,Map.of("type","keyword"));
  return Map.of("settings",Map.of("number_of_shards",1,"number_of_replicas",0),"mappings",Map.of("properties",properties));
 }
 @PostConstruct void start(){
  if(!enabled)return;
  try{call("PUT","/"+INDEX,json.writeValueAsString(indexDefinition()));}
  catch(Exception e){log.warn("Style search index initialization failed; checking existing index",e);try{call("GET","/"+INDEX,null);}catch(Exception unavailable){return;}}
  try{db.queryForList("SELECT id FROM photo_styles").forEach(row->sync(((Number)row.get("id")).longValue()));}
  catch(Exception e){log.warn("Style search initial synchronization failed",e);}
 }
 public List<Long> search(String keyword,String scene,String peopleCount,String device,String lightTime,String theme){if(!enabled||keyword==null||keyword.isBlank())return null;try{List<Map<String,Object>> filter=new ArrayList<>();filter.add(Map.of("term",Map.of("status","PUBLISHED")));add(filter,"scene",scene);add(filter,"peopleCount",peopleCount);add(filter,"device",device);add(filter,"lightTime",lightTime);add(filter,"theme",theme);Map<String,Object> body=Map.of("size",100,"_source",false,"query",Map.of("bool",Map.of("filter",filter,"must",List.of(Map.of("multi_match",Map.of("query",keyword.strip(),"fields",List.of("title^4","searchText")))))));Map<String,Object> result=json.readValue(call("POST","/"+INDEX+"/_search",json.writeValueAsString(body)),new TypeReference<>(){});List<Long> ids=new ArrayList<>();Object hits=((Map<?,?>)result.get("hits")).get("hits");if(hits instanceof List<?> list)for(Object hit:list)ids.add(Long.parseLong(((Map<?,?>)hit).get("_id").toString()));return ids;}catch(Exception ignored){return null;}}
 public void sync(long id){if(!enabled)return;try{var rows=db.queryForList("SELECT id,title,scene_type scene,people_count peopleCount,device,light_time lightTime,theme,subject_hint subjectHint,photographer_hint photographerHint,notes,status FROM photo_styles WHERE id=?",id);if(rows.isEmpty()){call("DELETE","/"+INDEX+"/_doc/"+id,null);return;}Map<String,Object> row=new LinkedHashMap<>(rows.get(0));row.put("searchText",row.get("title")+" "+row.get("subjectHint")+" "+row.get("photographerHint")+" "+row.get("notes")+" "+row.get("theme"));call("PUT","/"+INDEX+"/_doc/"+id,json.writeValueAsString(row));}catch(Exception ignored){}}
 private void add(List<Map<String,Object>> filters,String field,String value){if(value!=null&&!value.isBlank())filters.add(Map.of("term",Map.of(field,value.strip())));}
 private String call(String method,String path,String body)throws Exception{HttpRequest.Builder r=HttpRequest.newBuilder(URI.create(url+path)).timeout(Duration.ofSeconds(3)).header("Content-Type","application/json");r.method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofString(body));HttpResponse<String> response=http.send(r.build(),HttpResponse.BodyHandlers.ofString());if(response.statusCode()>=300&&response.statusCode()!=404)throw new IllegalStateException();return response.body();}
}
