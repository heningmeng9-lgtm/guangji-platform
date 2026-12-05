package cn.guangji.knowledge;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * Durable, serial dual-index queue. Java owns the state; the Python service only writes
 * the two search backends. Each backend reports independently so PARTIAL jobs retry only
 * the failed side. Generation rebuilds write a new index namespace and are never activated
 * until every published entry succeeded and was re-validated.
 */
@Service @Profile("mysql")
public class KnowledgeIndexService {
 private static final Logger log=LoggerFactory.getLogger(KnowledgeIndexService.class);
 private static final String LOCK_NAME="guangji_knowledge_index";
 private final JdbcTemplate db;private final TransactionTemplate tx;private final RestClient client;private final String token;
 public record Outcome(String status,String message,int segments){}
 public record SearchResult(List<Map<String,Object>> items,String degraded,boolean insufficient,
  String insufficientReason,boolean relevanceRated,int indexVersion,String traceJson){}
 public KnowledgeIndexService(JdbcTemplate db,TransactionTemplate tx,
  @Value("${guangji.ai-url:http://127.0.0.1:8000}") String url,@Value("${guangji.ai-token:}") String token){
  this.db=db;this.tx=tx;this.token=token;
  var factory=new SimpleClientHttpRequestFactory();factory.setConnectTimeout(Duration.ofSeconds(3));factory.setReadTimeout(Duration.ofSeconds(120));
  this.client=RestClient.builder().baseUrl(url).requestFactory(factory).build();
 }
 private String source(Map<String,Object> row){
  String name=row.get("source_name")==null?"":row.get("source_name").toString();
  String url=row.get("source_url")==null?"":row.get("source_url").toString();
  String author=row.get("author")==null?"":row.get("author").toString();
  return ("来源："+name+" 作者："+author+" 链接："+url).strip();
 }
 private int activeVersion(){
  try{Integer value=db.queryForObject("SELECT active_index_version FROM knowledge_index_control WHERE id=1",Integer.class);return value==null?0:value;}
  catch(Exception error){return 0;}
 }
 private boolean paused(){
  try{Boolean value=db.queryForObject("SELECT paused FROM knowledge_index_control WHERE id=1",Boolean.class);return Boolean.TRUE.equals(value);}
  catch(Exception error){return false;}
 }

 /** Enqueue an index job. Automatic callers (publish/update) ignore BAD_STATE for drafts. */
 public Outcome index(long id,long admin,String trace){
  var rows=db.queryForList("SELECT version,status FROM knowledge_entries WHERE id=?",id);
  if(rows.isEmpty())return new Outcome("NOT_FOUND","条目不存在",0);
  var row=rows.get(0);
  if(!"PUBLISHED".equals(row.get("status")))return new Outcome("BAD_STATE","仅已发布条目可以建立索引",0);
  long job=enqueue(id,((Number)row.get("version")).intValue(),activeVersion(),"INDEX","BOTH",admin,trace);
  return new Outcome("QUEUED",Long.toString(job),0);
 }
 public long enqueueIndexIfPublished(long id,long admin,String trace){
  var rows=db.queryForList("SELECT version,status FROM knowledge_entries WHERE id=?",id);
  if(rows.isEmpty()||!"PUBLISHED".equals(rows.get(0).get("status")))return 0;
  return enqueue(id,((Number)rows.get(0).get("version")).intValue(),activeVersion(),"INDEX","BOTH",admin,trace);
 }
 public long enqueueDelete(long id,long admin,String trace){
  var rows=db.queryForList("SELECT version FROM knowledge_entries WHERE id=?",id);
  if(rows.isEmpty())return 0;
  return enqueue(id,((Number)rows.get(0).get("version")).intValue(),activeVersion(),"DELETE","BOTH",admin,trace);
 }
 private long enqueue(long entryId,int entryVersion,int indexVersion,String action,String targets,long admin,String trace){
  return tx.execute(status->{
   var active=db.queryForList("SELECT id,action,status,entry_version FROM knowledge_index_jobs WHERE entry_id=? AND status IN ('QUEUED','RUNNING') ORDER BY id DESC LIMIT 1 FOR UPDATE",entryId);
   if(!active.isEmpty()){
    var current=active.get(0);
    int runningVersion=((Number)current.get("entry_version")).intValue();
    if(action.equals(String.valueOf(current.get("action")))&&runningVersion==entryVersion)
     return ((Number)current.get("id")).longValue();
    if("QUEUED".equals(String.valueOf(current.get("status"))))
     db.update("UPDATE knowledge_index_jobs SET status='CANCELLED',vector_status='CANCELLED',es_status='CANCELLED',finished_at=UTC_TIMESTAMP(6) WHERE id=?",current.get("id"));
   }
   db.update("INSERT INTO knowledge_index_jobs(entry_id,entry_version,index_version,action,targets,trace_id,requested_by) VALUES(?,?,?,?,?,?,?)",
    entryId,entryVersion,indexVersion,action,targets,trace,admin);
   long job=db.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
   db.update("UPDATE knowledge_entries SET index_status='PENDING',vector_error=NULL,es_error=NULL,index_error=NULL,updated_at=UTC_TIMESTAMP(6) WHERE id=? AND status='PUBLISHED'",entryId);
   db.update("INSERT INTO admin_audit_logs(actor_id,action,target_type,target_id,reason,trace_id) VALUES(?,?,?,?,?,?)",
    admin,"KNOWLEDGE_INDEX_QUEUED","KNOWLEDGE",Long.toString(entryId),action+" 已加入串行索引队列",trace);
   return job;
  });
 }

 /** Queue a rebuild into a fresh generation namespace; the active index keeps serving. */
 public Map<String,Object> startGeneration(long admin,String trace){
  return tx.execute(status->{
   var control=db.queryForList("SELECT active_index_version FROM knowledge_index_control WHERE id=1 FOR UPDATE");
   int active=control.isEmpty()?0:((Number)control.get(0).get("active_index_version")).intValue();
   Integer unfinished=db.queryForObject("SELECT COUNT(*) FROM knowledge_index_generations WHERE status IN ('BUILDING','READY')",Integer.class);
   if(unfinished!=null&&unfinished>0)return Map.<String,Object>of("error","已有未激活的索引版本，请先激活或处理失败任务");
   Integer max=db.queryForObject("SELECT COALESCE(MAX(version),0) FROM knowledge_index_generations",Integer.class);
   int version=Math.max(active,max==null?0:max)+1;
   var entries=db.queryForList("SELECT id,version FROM knowledge_entries WHERE status='PUBLISHED' ORDER BY id");
   db.update("INSERT INTO knowledge_index_generations(version,status,total_entries,created_by) VALUES(?,'BUILDING',?,?)",version,entries.size(),admin);
   for(var entry:entries){
    db.update("INSERT INTO knowledge_index_jobs(entry_id,entry_version,index_version,action,targets,trace_id,requested_by) VALUES(?,?,?,'INDEX','BOTH',?,?)",
     ((Number)entry.get("id")).longValue(),((Number)entry.get("version")).intValue(),version,trace,admin);
   }
   db.update("INSERT INTO admin_audit_logs(actor_id,action,target_type,target_id,reason,trace_id) VALUES(?,?,?,?,?,?)",
    admin,"KNOWLEDGE_INDEX_GENERATION","KNOWLEDGE",Integer.toString(version),"创建索引重建版本",trace);
   return Map.<String,Object>of("version",version,"total",entries.size());
  });
 }
 public Map<String,Object> generations(){
  Map<String,Object> result=new LinkedHashMap<>();
  result.put("items",db.queryForList("SELECT version,status,total_entries AS totalEntries,succeeded_entries AS succeededEntries,failed_entries AS failedEntries,created_at AS createdAt,finished_at AS finishedAt,activated_at AS activatedAt FROM knowledge_index_generations ORDER BY version DESC"));
  result.put("activeVersion",activeVersion());result.put("paused",paused());
  return result;
 }
 public Map<String,Object> activateGeneration(long version,long admin,String trace){
  return tx.execute(status->{
   var rows=db.queryForList("SELECT status,total_entries FROM knowledge_index_generations WHERE version=? FOR UPDATE",version);
   if(rows.isEmpty())return Map.<String,Object>of("error","索引版本不存在");
   if(!"READY".equals(rows.get(0).get("status")))return Map.<String,Object>of("error","索引版本尚未就绪");
   Integer stale=db.queryForObject("SELECT COUNT(*) FROM knowledge_entries e WHERE e.status='PUBLISHED' AND NOT EXISTS (SELECT 1 FROM knowledge_index_jobs j WHERE j.entry_id=e.id AND j.index_version=? AND j.status='SUCCEEDED' AND j.entry_version=e.version)",Integer.class,version);
   if(stale!=null&&stale>0)return Map.<String,Object>of("error","重建期间有知识条目更新，请重新创建索引版本");
   int previous=activeVersion();
   db.update("UPDATE knowledge_index_control SET active_index_version=?,updated_by=?,updated_at=UTC_TIMESTAMP(6) WHERE id=1",version,admin);
   if(previous>0)db.update("UPDATE knowledge_index_generations SET status='RETIRED' WHERE version=? AND status='ACTIVE'",previous);
   db.update("UPDATE knowledge_index_generations SET status='ACTIVE',activated_at=UTC_TIMESTAMP(6) WHERE version=?",version);
   db.update("UPDATE knowledge_entries e JOIN knowledge_index_jobs j ON j.entry_id=e.id AND j.index_version=? AND j.status='SUCCEEDED' "
    +"SET e.index_version=?,e.index_status='INDEXED',e.vector_status='INDEXED',e.es_status='INDEXED',e.segment_count=GREATEST(j.segments,1),e.indexed_at=UTC_TIMESTAMP(6),e.index_error=NULL,e.vector_error=NULL,e.es_error=NULL,e.updated_at=UTC_TIMESTAMP(6) WHERE e.status='PUBLISHED'",version,version);
   db.update("INSERT INTO admin_audit_logs(actor_id,action,target_type,target_id,reason,trace_id) VALUES(?,?,?,?,?,?)",
    admin,"KNOWLEDGE_INDEX_ACTIVATE","KNOWLEDGE",Long.toString(version),"切换检索索引版本",trace);
   return Map.<String,Object>of("activated",version,"previous",previous);
  });
 }
 public Map<String,Object> dropGeneration(long version,long admin,String trace){
  if(version<=0)return Map.<String,Object>of("error","基础索引版本不可删除");
  if(version==activeVersion())return Map.<String,Object>of("error","当前生效版本不可删除");
  var rows=db.queryForList("SELECT status FROM knowledge_index_generations WHERE version=?",version);
  if(rows.isEmpty())return Map.<String,Object>of("error","索引版本不存在");
  String status=String.valueOf(rows.get(0).get("status"));
  if(!"RETIRED".equals(status)&&!"READY".equals(status))return Map.<String,Object>of("error","仅已就绪或已退役版本可以删除");
  try{
   client.post().uri("/internal/knowledge/generation/delete").header("X-Internal-Token",token)
    .contentType(MediaType.APPLICATION_JSON).body(Map.of("index_version",version)).retrieve().body(Map.class);
   db.update("DELETE FROM knowledge_index_jobs WHERE index_version=?",version);
   db.update("DELETE FROM knowledge_index_generations WHERE version=?",version);
   db.update("INSERT INTO admin_audit_logs(actor_id,action,target_type,target_id,reason,trace_id) VALUES(?,?,?,?,?,?)",
    admin,"KNOWLEDGE_INDEX_DROP","KNOWLEDGE",Long.toString(version),"删除退役索引版本",trace);
   return Map.<String,Object>of("dropped",version);
  }catch(Exception error){
   return Map.<String,Object>of("error","索引版本删除失败："+shortMessage(error));
  }
 }
 public Map<String,Object> pause(boolean paused,long admin,String trace){
  db.update("UPDATE knowledge_index_control SET paused=?,updated_by=?,updated_at=UTC_TIMESTAMP(6) WHERE id=1",paused,admin);
  db.update("INSERT INTO admin_audit_logs(actor_id,action,target_type,target_id,reason,trace_id) VALUES(?,?,?,?,?,?)",
   admin,"KNOWLEDGE_INDEX_PAUSE","KNOWLEDGE","1",paused?"暂停索引队列":"恢复索引队列",trace);
  return Map.<String,Object>of("paused",paused);
 }
 public Map<String,Object> jobs(int page,int size,String status){
  var args=new ArrayList<Object>();
  var where=new StringBuilder(" FROM knowledge_index_jobs j LEFT JOIN knowledge_entries e ON e.id=j.entry_id WHERE 1=1");
  if(status!=null&&!status.isBlank()){where.append(" AND j.status=?");args.add(status);}
  String select="SELECT j.id,j.entry_id AS entryId,e.title,j.entry_version AS entryVersion,j.index_version AS indexVersion,j.action,j.targets,j.status,j.attempts,j.vector_status AS vectorStatus,j.es_status AS esStatus,j.vector_error AS vectorError,j.es_error AS esError,j.segments,j.created_at AS createdAt,j.started_at AS startedAt,j.finished_at AS finishedAt";
  var paged=new ArrayList<>(args);paged.add(size);paged.add((page-1)*size);
  var items=db.queryForList(select+where+" ORDER BY j.id DESC LIMIT ? OFFSET ?",paged.toArray());
  Long total=db.queryForObject("SELECT COUNT(*)"+where,Long.class,args.toArray());
  Map<String,Object> stats=new LinkedHashMap<>();
  for(var row:db.queryForList("SELECT status,COUNT(*) AS total FROM knowledge_index_jobs GROUP BY status"))stats.put(String.valueOf(row.get("status")),row.get("total"));
  Map<String,Object> result=new LinkedHashMap<>();
  result.put("items",items);result.put("page",page);result.put("pageSize",size);result.put("total",total==null?0:total);
  result.put("paused",paused());result.put("activeVersion",activeVersion());result.put("stats",stats);
  return result;
 }
 public Outcome retry(long jobId,long admin,String trace){
  var rows=db.queryForList("SELECT entry_id,entry_version,index_version,action,targets,status,vector_status,es_status FROM knowledge_index_jobs WHERE id=?",jobId);
  if(rows.isEmpty())return new Outcome("NOT_FOUND","索引任务不存在",0);
  var row=rows.get(0);String status=String.valueOf(row.get("status"));
  if(!"FAILED".equals(status)&&!"PARTIAL".equals(status)&&!"CANCELLED".equals(status))return new Outcome("BAD_STATE","仅失败或部分失败的任务可以重试",0);
  boolean vectorOk=sideOk(row.get("vector_status"));
  boolean esOk=sideOk(row.get("es_status"));
  String targets=vectorOk&&!esOk?"ES":esOk&&!vectorOk?"VECTOR":"BOTH";
  int indexVersion=((Number)row.get("index_version")).intValue();
  if(indexVersion>0&&"ACTIVE".equals(generationStatus(indexVersion)))return new Outcome("BAD_STATE","已激活版本的任务不可重试",0);
  tx.executeWithoutResult(state->{
   db.update("UPDATE knowledge_index_jobs SET status='QUEUED',targets=?,vector_status='PENDING',es_status='PENDING',vector_error=NULL,es_error=NULL,segments=0,finished_at=NULL WHERE id=?",targets,jobId);
   if(indexVersion>0)db.update("UPDATE knowledge_index_generations SET status='BUILDING',finished_at=NULL WHERE version=? AND status IN ('READY','FAILED')",indexVersion);
   db.update("INSERT INTO admin_audit_logs(actor_id,action,target_type,target_id,reason,trace_id) VALUES(?,?,?,?,?,?)",
    admin,"KNOWLEDGE_INDEX_RETRY","KNOWLEDGE",Long.toString(jobId),"重试索引任务，目标 "+targets,trace);
  });
  return new Outcome("QUEUED",targets,0);
 }
 public Map<String,Object> reindexPublished(long admin,String trace){
  var ids=db.queryForList("SELECT id FROM knowledge_entries WHERE status='PUBLISHED' ORDER BY id",Long.class);
  int queued=0;
  for(Long id:ids){if(enqueueIndexIfPublished(id,admin,trace)>0)queued++;}
  return Map.<String,Object>of("total",ids.size(),"queued",queued,"indexVersion",activeVersion());
 }

 /** Serial worker: GET_LOCK guarantees one runner even with multiple app instances. */
 @Scheduled(fixedDelayString="${guangji.index-worker-delay-ms:2000}",initialDelayString="${guangji.index-worker-initial-delay-ms:15000}")
 public void drain(){
  Integer lock=null;
  try{lock=db.queryForObject("SELECT GET_LOCK(?,0)",Integer.class,LOCK_NAME);}catch(Exception error){log.warn("Index queue lock unavailable: {}",error.getMessage());return;}
  if(lock==null||lock!=1)return;
  try{
   if(paused())return;
   // Recover jobs abandoned by a restart or a crashed worker; re-indexing is idempotent.
   db.update("UPDATE knowledge_index_jobs SET status='QUEUED',started_at=NULL,vector_status='PENDING',es_status='PENDING' WHERE status='RUNNING' AND (started_at IS NULL OR started_at < UTC_TIMESTAMP(6) - INTERVAL 10 MINUTE)");
   var jobs=db.queryForList("SELECT id FROM knowledge_index_jobs WHERE status='QUEUED' ORDER BY id LIMIT 1");
   if(jobs.isEmpty())return;
   long id=((Number)jobs.get(0).get("id")).longValue();
   int claimed=db.update("UPDATE knowledge_index_jobs SET status='RUNNING',attempts=attempts+1,started_at=UTC_TIMESTAMP(6) WHERE id=? AND status='QUEUED'",id);
   if(claimed==0)return;
   process(id);
  }catch(Exception error){
   log.error("Knowledge index worker failed",error);
  }finally{
   try{db.queryForObject("SELECT RELEASE_LOCK(?)",Integer.class,LOCK_NAME);}catch(Exception ignored){}
  }
 }
 private void process(long jobId){
  var rows=db.queryForList("SELECT entry_id,entry_version,index_version,action,targets,trace_id,requested_by FROM knowledge_index_jobs WHERE id=?",jobId);
  if(rows.isEmpty())return;
  var job=rows.get(0);long entryId=((Number)job.get("entry_id")).longValue();
  int entryVersion=((Number)job.get("entry_version")).intValue();int indexVersion=((Number)job.get("index_version")).intValue();
  String action=String.valueOf(job.get("action"));String targets=String.valueOf(job.get("targets"));
  String trace=job.get("trace_id")==null?null:job.get("trace_id").toString();
  Long admin=job.get("requested_by")==null?null:((Number)job.get("requested_by")).longValue();
  var entries=db.queryForList("SELECT title,category,content,source_name,source_url,author,version,status FROM knowledge_entries WHERE id=?",entryId);
  if(entries.isEmpty()){finish(jobId,"CANCELLED",null,null,null,null,"条目已不存在",0,entryId,action,indexVersion,admin,trace);return;}
  var entry=entries.get(0);
  int currentVersion=((Number)entry.get("version")).intValue();
  if("INDEX".equals(action)&&(!"PUBLISHED".equals(entry.get("status"))||currentVersion!=entryVersion)){
   finish(jobId,"CANCELLED",null,null,null,null,"条目版本或发布状态已变化，任务作废",0,entryId,action,indexVersion,admin,trace);
   return;
  }
  try{
   Map<String,Object> body=new LinkedHashMap<>();
   body.put("id",entryId);body.put("index_version",indexVersion);
   body.put("targets",targetList(targets));
   Map<String,Object> response;
   if("INDEX".equals(action)){
    body.put("version",entryVersion);body.put("title",entry.get("title"));body.put("category",entry.get("category"));
    body.put("content",entry.get("content"));body.put("source",source(entry));
    response=post("/internal/knowledge/index",body);
   }else{
    response=post("/internal/knowledge/delete",body);
   }
   Map<String,Object> vector=response==null?null:map(response.get("vector"));
   Map<String,Object> es=response==null?null:map(response.get("es"));
   boolean wantVector=!"ES".equals(targets);boolean wantEs=!"VECTOR".equals(targets);
   String vectorStatus=vector==null?"FAILED":String.valueOf(vector.get("status"));
   String esStatus=es==null?"FAILED":String.valueOf(es.get("status"));
   boolean vectorOk=!wantVector||sideOk(vectorStatus);boolean esOk=!wantEs||sideOk(esStatus);
   int segments=0;
   if(vector!=null&&vector.get("segments") instanceof Number number)segments=Math.max(segments,number.intValue());
   if(es!=null&&es.get("segments") instanceof Number number)segments=Math.max(segments,number.intValue());
   String vectorError=vector==null?"索引服务未返回向量状态":(sideOk(vectorStatus)?null:text(vector.get("error")));
   String esError=es==null?"索引服务未返回关键词状态":(sideOk(esStatus)?null:text(es.get("error")));
   String status=vectorOk&&esOk?"SUCCEEDED":(vectorOk||esOk?"PARTIAL":"FAILED");
   finish(jobId,status,vectorStatus,esStatus,vectorError,esError,errors(vectorError,esError),segments,entryId,action,indexVersion,admin,trace);
  }catch(Exception error){
   String message=shortMessage(error);
   finish(jobId,"FAILED","FAILED","FAILED",message,message,message,0,entryId,action,indexVersion,admin,trace);
  }
 }
 @SuppressWarnings("unchecked") private Map<String,Object> post(String uri,Map<String,Object> body){
  return client.post().uri(uri).header("X-Internal-Token",token).contentType(MediaType.APPLICATION_JSON)
   .body(body).retrieve().body(Map.class);
 }
 private void finish(long jobId,String status,String vectorStatus,String esStatus,String vectorError,String esError,String jobError,int segments,
  long entryId,String action,int indexVersion,Long admin,String trace){
  tx.executeWithoutResult(state->{
   db.update("UPDATE knowledge_index_jobs SET status=?,vector_status=?,es_status=?,vector_error=?,es_error=?,segments=?,finished_at=UTC_TIMESTAMP(6) WHERE id=?",
    status,vectorStatus==null?"PENDING":vectorStatus,esStatus==null?"PENDING":esStatus,vectorError,esError,segments,jobId);
   int active=activeVersion();
   if("CANCELLED".equals(status)){
    if(indexVersion==active)
     db.update("UPDATE knowledge_entries SET index_status='NOT_INDEXED',vector_status='NOT_INDEXED',es_status='NOT_INDEXED',segment_count=0,indexed_at=NULL,updated_at=UTC_TIMESTAMP(6) WHERE id=?",entryId);
   }else if(indexVersion==active){
    if("DELETE".equals(action)){
     String aggregate="SUCCEEDED".equals(status)?"NOT_INDEXED":"FAILED";
     db.update("UPDATE knowledge_entries SET index_status=?,vector_status=?,es_status=?,segment_count=CASE WHEN ?='SUCCEEDED' THEN 0 ELSE segment_count END,indexed_at=NULL,vector_error=?,es_error=?,index_error=?,updated_at=UTC_TIMESTAMP(6) WHERE id=?",
      aggregate,vectorStatus,esStatus,status,vectorError,esError,jobError,entryId);
    }else{
     String aggregate="SUCCEEDED".equals(status)?"INDEXED":("PARTIAL".equals(status)?"PARTIAL":"FAILED");
     db.update("UPDATE knowledge_entries SET index_status=?,vector_status=?,es_status=?,segment_count=?,vector_error=?,es_error=?,index_error=?,content_hash=?,index_version=?,indexed_at=UTC_TIMESTAMP(6),updated_at=UTC_TIMESTAMP(6) WHERE id=?",
      aggregate,vectorStatus,esStatus,segments,vectorError,esError,"SUCCEEDED".equals(status)?null:jobError,
      contentHash(entryId),indexVersion,entryId);
    }
   }
   if(indexVersion>0)refreshGeneration(indexVersion);
   if(admin!=null)db.update("INSERT INTO admin_audit_logs(actor_id,action,target_type,target_id,reason,trace_id) VALUES(?,?,?,?,?,?)",
    admin,"KNOWLEDGE_INDEX_JOB","KNOWLEDGE",Long.toString(entryId),action+" v"+indexVersion+" → "+status+(jobError==null?"":"："+jobError),trace);
  });
 }
 private String contentHash(long entryId){
  try{return db.queryForObject("SELECT SHA2(content,256) FROM knowledge_entries WHERE id=?",String.class,entryId);}
  catch(Exception error){return null;}
 }
 private void refreshGeneration(int version){
  int succeeded=count("SELECT COUNT(*) FROM knowledge_index_jobs WHERE index_version=? AND status='SUCCEEDED'",version);
  int failed=count("SELECT COUNT(*) FROM knowledge_index_jobs WHERE index_version=? AND status IN ('FAILED','PARTIAL','CANCELLED')",version);
  int total=count("SELECT COUNT(*) FROM knowledge_index_jobs WHERE index_version=?",version);
  String status=failed>0?(succeeded+failed>=total?"FAILED":"BUILDING"):(succeeded>=total?"READY":"BUILDING");
  db.update("UPDATE knowledge_index_generations SET succeeded_entries=?,failed_entries=?,status=?,finished_at=CASE WHEN ? IN ('READY','FAILED') THEN UTC_TIMESTAMP(6) ELSE NULL END WHERE version=?",
   succeeded,failed,status,status,version);
 }
 private int count(String sql,int version){
  Integer value=db.queryForObject(sql,Integer.class,version);return value==null?0:value;
 }
 private String generationStatus(int version){
  var rows=db.queryForList("SELECT status FROM knowledge_index_generations WHERE version=?",version);
  return rows.isEmpty()?"":String.valueOf(rows.get(0).get("status"));
 }
 private static boolean sideOk(Object value){
  String text=String.valueOf(value);return "OK".equals(text)||"SKIPPED".equals(text);
 }
 private List<String> targetList(String targets){
  if("VECTOR".equals(targets))return List.of("vector");
  if("ES".equals(targets))return List.of("es");
  return List.of("vector","es");
 }
 @SuppressWarnings("unchecked") private Map<String,Object> map(Object value){return value instanceof Map<?,?>?((Map<String,Object>)value):null;}
 private String text(Object value){return value==null?null:value.toString();}
 private String errors(String vector,String es){
  var parts=new ArrayList<String>();if(vector!=null)parts.add("vector: "+vector);if(es!=null)parts.add("es: "+es);
  String value=String.join("；",parts);return value.length()>500?value.substring(0,500):(value.isBlank()?null:value);
 }
 private String shortMessage(Exception error){
  String message=error.getMessage()==null?"索引服务不可用":error.getMessage();
  return message.length()>500?message.substring(0,500):message;
 }

 /** Detailed search keeps degradation flags so callers do not present RRF as confidence. */
 @SuppressWarnings("unchecked")
 public SearchResult searchDetailed(String query,int limit,String traceId){
  if(token.isBlank())throw new IllegalStateException("知识检索内部令牌未配置");
  int version=activeVersion();
  Map<String,Object> body=new LinkedHashMap<>();
  body.put("query",query);body.put("limit",limit);body.put("index_version",version);
  if(traceId!=null)body.put("trace_id",traceId);
  Map<String,Object> response;
  try{
   response=client.post().uri("/internal/knowledge/search").header("X-Internal-Token",token)
    .contentType(MediaType.APPLICATION_JSON).body(body).retrieve().body(Map.class);
  }catch(RestClientResponseException error){
   if(error.getStatusCode().value()==401)throw new IllegalStateException("知识检索内部认证失败；请确认 backend 与 ai-service 使用同一 AI_INTERNAL_TOKEN",error);
   throw error;
  }
  if(response==null)return new SearchResult(List.of(),"NO_RESPONSE",true,"NO_RESPONSE",false,version,null);
  List<Map<String,Object>> items=response.get("items") instanceof List<?> list?(List<Map<String,Object>>)list:List.of();
  Object degradedValue=response.get("degraded");
  String degraded=degradedValue instanceof List<?> list?String.join(",",list.stream().map(String::valueOf).toList()):"";
  boolean insufficient=Boolean.TRUE.equals(response.get("insufficient"));
  String reason=response.get("insufficientReason")==null?null:response.get("insufficientReason").toString();
  boolean rated=Boolean.TRUE.equals(response.get("relevanceRated"));
  Map<String,Object> trace=map(response.get("trace"));
  String traceJson=trace==null?null:toJson(trace);
  return new SearchResult(items,degraded,insufficient,reason,rated,version,traceJson);
 }
 private String toJson(Map<String,Object> value){
  try{return new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(value);}
  catch(Exception error){return null;}
 }
 public List<Map<String,Object>> search(String query,int limit){
  return searchDetailed(query,limit,null).items();
 }
}
