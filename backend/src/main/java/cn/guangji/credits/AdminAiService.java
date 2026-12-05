package cn.guangji.credits;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** Admin-only, read-only views over AI tasks, credit accounts and the credit ledger. No recharge or deduction operations are exposed here. */
@Service @Profile("mysql")
public class AdminAiService {
 private final JdbcTemplate db;
 public AdminAiService(JdbcTemplate db){this.db=db;}
 private List<Object> filters(StringBuilder where,String status,String kind,Long userId){
  var args=new ArrayList<Object>();
  if(status!=null){where.append(" AND t.status=?");args.add(status);}
  if(kind!=null){where.append(" AND t.kind=?");args.add(kind);}
  if(userId!=null){where.append(" AND t.user_id=?");args.add(userId);}
  return args;
 }
 public Map<String,Object> tasks(int page,int size,String status,String kind,Long userId){
  var where=new StringBuilder(" WHERE 1=1"); var args=filters(where,status,kind,userId);
  var items=db.queryForList("SELECT t.id,t.user_id AS userId,u.account,u.nickname,t.kind,t.scene,t.status,t.retry_count AS retryCount,t.trace_id AS traceId,t.prompt_version AS promptVersion,t.index_version AS indexVersion,t.retrieval_status AS retrievalStatus,t.citation_status AS citationStatus,t.contract_status AS contractStatus,t.created_at AS createdAt,t.deadline,t.completed_at AS completedAt FROM ai_tasks t LEFT JOIN users u ON u.id=t.user_id"+where+" ORDER BY t.id DESC LIMIT ? OFFSET ?",pageArgs(args,size,page));
  Long total=db.queryForObject("SELECT COUNT(*) FROM ai_tasks t"+where,Long.class,args.toArray());
  return Map.of("items",items,"page",page,"pageSize",size,"total",total==null?0:total);
 }
 public Map<String,Object> task(long id){
  var rows=db.queryForList("SELECT t.id,t.user_id AS userId,u.account,u.nickname,t.idempotency_key AS idempotencyKey,t.kind,t.scene,t.style,t.device,t.image_hash AS imageHash,t.status,t.retry_count AS retryCount,t.result_text AS resultText,t.error_message AS errorMessage,t.trace_id AS traceId,t.prompt_version AS promptVersion,t.index_version AS indexVersion,t.retrieval_status AS retrievalStatus,t.retrieval_detail AS retrievalDetail,t.citation_status AS citationStatus,t.contract_status AS contractStatus,t.created_at AS createdAt,t.deadline,t.completed_at AS completedAt FROM ai_tasks t LEFT JOIN users u ON u.id=t.user_id WHERE t.id=?",id);
  if(rows.isEmpty())return Map.of();
  var item=rows.get(0);item.put("references",db.queryForList("SELECT knowledge_id AS knowledgeId,knowledge_version AS knowledgeVersion,title FROM ai_task_references WHERE task_id=? ORDER BY knowledge_id",id));
  item.put("retrievals",db.queryForList("SELECT knowledge_id AS knowledgeId,knowledge_version AS knowledgeVersion,title,rank_no AS rank,fusion_score AS fusionScore,vector_rank AS vectorRank,es_rank AS esRank,rerank_score AS rerankScore,degraded FROM ai_task_retrievals WHERE task_id=? ORDER BY rank_no,id",id));
  item.put("stages",db.queryForList("SELECT stage,detail,created_at AS createdAt FROM ai_task_stage_events WHERE task_id=? ORDER BY id",id));
  return item;
 }
 public Map<String,Object> metrics(){
  var totals=db.queryForList("SELECT COUNT(*) AS sampleSize,COALESCE(AVG(e.relevance_score),0) AS relevance,COALESCE(AVG(e.executable_score),0) AS executable,COALESCE(AVG(e.citation_score),0) AS citation FROM ai_task_evaluations e").get(0);
  var task=db.queryForList("SELECT COUNT(*) AS taskCount,COALESCE(SUM(status IN ('FAILED','TIMEOUT'))/NULLIF(COUNT(*),0),0) AS failureRate,COALESCE(AVG(retry_count),0) AS retryRate,COALESCE(AVG(CASE WHEN completed_at IS NOT NULL THEN TIMESTAMPDIFF(MICROSECOND,created_at,completed_at)/1000 END),0) AS durationMs FROM ai_tasks").get(0);
  var usage=db.queryForList("SELECT COUNT(*) AS sampleSize,COALESCE(SUM(prompt_tokens),0) AS promptTokens,COALESCE(SUM(completion_tokens),0) AS completionTokens,COALESCE(SUM(total_tokens),0) AS totalTokens,COALESCE(SUM(estimated_cost_micros),0) AS estimatedCostMicros,COALESCE(AVG(provider_latency_ms),0) AS providerLatencyMs FROM ai_task_usage").get(0);
  var rag=db.queryForList("SELECT COUNT(*) AS sampleSize,COALESCE(SUM(retrieval_status IN ('OK','DEGRADED'))/NULLIF(SUM(retrieval_status IS NOT NULL AND retrieval_status<>'SKIPPED'),0),0) AS retrievalSuccessRate,COALESCE(SUM(retrieval_status='INSUFFICIENT')/NULLIF(SUM(retrieval_status IS NOT NULL AND retrieval_status<>'SKIPPED'),0),0) AS insufficientRate,COALESCE(SUM(citation_status='VALID')/NULLIF(SUM(citation_status IN ('VALID','FILTERED','INVALID')),0),0) AS citationValidRate,COALESCE(SUM(contract_status='VALID')/NULLIF(SUM(contract_status IN ('VALID','INVALID')),0),0) AS contractValidRate,COALESCE(AVG(trace_id IS NOT NULL),0) AS traceCoverage FROM ai_tasks").get(0);
  return Map.of("evaluation",totals,"tasks",task,"usage",usage,"rag",rag,"byKind",db.queryForList("SELECT kind,COUNT(*) AS sampleSize,COALESCE(SUM(status IN ('FAILED','TIMEOUT'))/NULLIF(COUNT(*),0),0) AS failureRate,COALESCE(AVG(retry_count),0) AS retryRate,COALESCE(AVG(CASE WHEN completed_at IS NOT NULL THEN TIMESTAMPDIFF(MICROSECOND,created_at,completed_at)/1000 END),0) AS durationMs FROM ai_tasks GROUP BY kind ORDER BY kind"));
 }
 public Map<String,Object> evaluations(int page,int size){
  var items=db.queryForList("SELECT e.id,e.task_id AS taskId,e.evaluator_id AS evaluatorId,u.account,t.kind,e.relevance_score AS relevance,e.executable_score AS executable,e.citation_score AS citation,e.notes,e.created_at AS createdAt FROM ai_task_evaluations e JOIN ai_tasks t ON t.id=e.task_id JOIN users u ON u.id=e.evaluator_id ORDER BY e.id DESC LIMIT ? OFFSET ?",size,(page-1)*size);Long total=db.queryForObject("SELECT COUNT(*) FROM ai_task_evaluations",Long.class);return Map.of("items",items,"page",page,"pageSize",size,"total",total==null?0:total);
 }
 public Map<String,Object> accounts(int page,int size){
  var items=db.queryForList("SELECT a.user_id AS userId,u.account,u.nickname,a.available,a.reserved,a.updated_at AS updatedAt FROM ai_credit_accounts a LEFT JOIN users u ON u.id=a.user_id ORDER BY a.user_id DESC LIMIT ? OFFSET ?",size,(page-1)*size);
  Long total=db.queryForObject("SELECT COUNT(*) FROM ai_credit_accounts",Long.class);
  return Map.of("items",items,"page",page,"pageSize",size,"total",total==null?0:total);
 }
 public Map<String,Object> ledger(int page,int size,Long userId,String eventType){
  var where=new StringBuilder(" WHERE 1=1"); var args=new ArrayList<Object>();
  if(userId!=null){where.append(" AND l.user_id=?");args.add(userId);}
  if(eventType!=null){where.append(" AND l.event_type=?");args.add(eventType);}
  var items=db.queryForList("SELECT l.id,l.user_id AS userId,u.account,l.event_type AS eventType,l.available_delta AS availableDelta,l.reserved_delta AS reservedDelta,l.reference_key AS referenceKey,l.created_at AS createdAt FROM ai_credit_ledger l LEFT JOIN users u ON u.id=l.user_id"+where+" ORDER BY l.id DESC LIMIT ? OFFSET ?",pageArgs(args,size,page));
  Long total=db.queryForObject("SELECT COUNT(*) FROM ai_credit_ledger l"+where,Long.class,args.toArray());
  return Map.of("items",items,"page",page,"pageSize",size,"total",total==null?0:total);
 }
 private Object[] pageArgs(List<Object> args,int size,int page){var paged=new ArrayList<>(args);paged.add(size);paged.add((page-1)*size);return paged.toArray();}
}
