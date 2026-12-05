package cn.guangji.knowledge;

import cn.guangji.common.TraceFilter;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpServletRequest;

/** Public semantic search. Every hit is re-checked against published entries so an archived
 *  document can never leak through a stale index. RRF ordering is not presented as confidence. */
@RestController @RequestMapping("/api/v1/knowledge")
public class KnowledgeSearchController {
 private final ObjectProvider<KnowledgeIndexService> services;
 private final ObjectProvider<JdbcTemplate> dbs;
 public KnowledgeSearchController(ObjectProvider<KnowledgeIndexService> services,ObjectProvider<JdbcTemplate> dbs){this.services=services;this.dbs=dbs;}
 ResponseEntity<?> search(String q,int limit){return search(q,limit,null);}
 @GetMapping("/search") public ResponseEntity<?> search(@RequestParam String q,@RequestParam(defaultValue="5") int limit,HttpServletRequest request){
  String query=q.strip();if(query.length()<2||query.length()>200)return ResponseEntity.badRequest().body(Map.of("message","检索词需在 2-200 字之间"));
  if(limit<1||limit>10)return ResponseEntity.badRequest().body(Map.of("message","检索数量需在 1-10 之间"));
  var service=services.getIfAvailable();var db=dbs.getIfAvailable();
  if(service==null||db==null)return ResponseEntity.status(503).body(Map.of("message","知识检索服务未配置"));
  KnowledgeIndexService.SearchResult result;
  try{result=service.searchDetailed(query,limit,request==null?null:(String)request.getAttribute(TraceFilter.TRACE_KEY));}
  catch(Exception error){return ResponseEntity.status(503).body(Map.of("message","知识检索服务不可用"));}
  List<Map<String,Object>> hits=result.items();
  List<Map<String,Object>> publishedItems=List.of();
  if(!hits.isEmpty()){
   List<Long> ids=hits.stream().map(item->((Number)item.getOrDefault("document_id",0)).longValue()).filter(id->id>0).distinct().toList();
   if(!ids.isEmpty()){
    Set<Long> published=new HashSet<>(db.queryForList("SELECT id FROM knowledge_entries WHERE status='PUBLISHED' AND id IN ("+String.join(",",java.util.Collections.nCopies(ids.size(),"?"))+")",Long.class,ids.toArray()));
    publishedItems=hits.stream().filter(item->published.contains(((Number)item.getOrDefault("document_id",0)).longValue())).toList();
   }
  }
  Map<String,Object> body=new LinkedHashMap<>();
  body.put("items",publishedItems);body.put("fusion","RRF");body.put("fusionIsConfidence",false);
  body.put("relevanceRated",result.relevanceRated());body.put("indexVersion",result.indexVersion());
  body.put("degraded",result.degraded());
  boolean insufficient=result.insufficient()||publishedItems.isEmpty();
  body.put("insufficient",insufficient);
  body.put("insufficientReason",insufficient?(result.insufficientReason()==null?(hits.isEmpty()?"NO_EVIDENCE":"NOT_ACCESSIBLE"):result.insufficientReason()):null);
  return ResponseEntity.ok(body);
 }
}
