package cn.guangji.knowledge;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** Admin-triggered retrieval evaluation. No result is fabricated: every metric is computed
 *  from a real searchDetailed response and every citation is checked against published rows. */
@Service @Profile("mysql")
public class RagEvaluationService {
 private static final Logger log=LoggerFactory.getLogger(RagEvaluationService.class);
 private final JdbcTemplate db;private final TransactionTemplate tx;private final ObjectProvider<KnowledgeIndexService> searches;
 private final ExecutorService runner=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"rag-eval");t.setDaemon(true);return t;});
 private final AtomicBoolean running=new AtomicBoolean(false);
 public RagEvaluationService(JdbcTemplate db,TransactionTemplate tx,ObjectProvider<KnowledgeIndexService> searches){this.db=db;this.tx=tx;this.searches=searches;}
 public Map<String,Object> sets(long actor){
  Integer count=db.queryForObject("SELECT COUNT(*) FROM rag_eval_sets",Integer.class);
  if(count==null||count==0)db.update("INSERT INTO rag_eval_sets(name,description,created_by) VALUES('默认检索评估集','用于验证召回、引用与无答案处理',?)",actor);
  return Map.of("items",db.queryForList("SELECT s.id,s.name,s.description,s.status,s.created_at AS createdAt,COUNT(c.id) AS caseCount FROM rag_eval_sets s LEFT JOIN rag_eval_cases c ON c.set_id=s.id GROUP BY s.id ORDER BY s.id"));
 }
 public long createSet(String name,String description,long actor){
  db.update("INSERT INTO rag_eval_sets(name,description,created_by) VALUES(?,?,?)",name,description,actor);
  return db.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
 }
 public Map<String,Object> cases(long setId){
  var set=db.queryForList("SELECT id,name FROM rag_eval_sets WHERE id=?",setId);
  if(set.isEmpty())return Map.of();
  return Map.of("set",set.get(0),"items",db.queryForList("SELECT id,question,expected_keywords AS expectedKeywords,no_answer AS noAnswer,created_at AS createdAt FROM rag_eval_cases WHERE set_id=? ORDER BY id",setId));
 }
 public long addCase(long setId,String question,String keywords,boolean noAnswer){
  Integer exists=db.queryForObject("SELECT COUNT(*) FROM rag_eval_sets WHERE id=?",Integer.class,setId);
  if(exists==null||exists==0)return 0;
  db.update("INSERT INTO rag_eval_cases(set_id,question,expected_keywords,no_answer) VALUES(?,?,?,?)",setId,question,keywords,noAnswer?1:0);
  return db.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
 }
 public boolean deleteCase(long caseId){return db.update("DELETE FROM rag_eval_cases WHERE id=?",caseId)>0;}
 public Map<String,Object> runs(int page,int size){
  Long total=db.queryForObject("SELECT COUNT(*) FROM rag_eval_runs",Long.class);
  return Map.of("items",db.queryForList("SELECT r.id,r.set_id AS setId,s.name,r.index_version AS indexVersion,r.status,r.k_value AS kValue,r.case_count AS caseCount,r.recall_at_k AS recallAtK,r.mrr,r.no_answer_rate AS noAnswerRate,r.citation_valid_rate AS citationValidRate,r.degraded_count AS degradedCount,r.avg_latency_ms AS avgLatencyMs,r.note,r.created_at AS createdAt,r.finished_at AS finishedAt FROM rag_eval_runs r JOIN rag_eval_sets s ON s.id=r.set_id ORDER BY r.id DESC LIMIT ? OFFSET ?",size,(page-1)*size),
   "page",page,"pageSize",size,"total",total==null?0:total,"running",running.get());
 }
 public Map<String,Object> run(long runId){
  var rows=db.queryForList("SELECT r.id,r.set_id AS setId,s.name,r.index_version AS indexVersion,r.status,r.k_value AS kValue,r.case_count AS caseCount,r.recall_at_k AS recallAtK,r.mrr,r.no_answer_rate AS noAnswerRate,r.citation_valid_rate AS citationValidRate,r.degraded_count AS degradedCount,r.avg_latency_ms AS avgLatencyMs,r.note,r.created_at AS createdAt,r.finished_at AS finishedAt FROM rag_eval_runs r JOIN rag_eval_sets s ON s.id=r.set_id WHERE r.id=?",runId);
  if(rows.isEmpty())return Map.of();
  Map<String,Object> result=new LinkedHashMap<>();result.put("run",rows.get(0));
  result.put("items",db.queryForList("SELECT r.id,c.question,c.expected_keywords AS expectedKeywords,c.no_answer AS noAnswer,r.retrieved_documents AS retrievedDocuments,r.hit,r.reciprocal_rank AS reciprocalRank,r.no_answer_handled AS noAnswerHandled,r.latency_ms AS latencyMs,r.degraded,r.error,r.created_at AS createdAt FROM rag_eval_results r JOIN rag_eval_cases c ON c.id=r.case_id WHERE r.run_id=? ORDER BY r.id",runId));
  return result;
 }
 public Map<String,Object> start(long setId,int k,long actor,String trace){
  Integer cases=db.queryForObject("SELECT COUNT(*) FROM rag_eval_cases WHERE set_id=?",Integer.class,setId);
  if(cases==null||cases==0)return Map.of("error","评估集还没有用例");
  if(!running.compareAndSet(false,true))return Map.of("error","已有评估任务在运行，请稍后再试");
  try{
   db.update("INSERT INTO rag_eval_runs(set_id,status,k_value,case_count,created_by) VALUES(?,'RUNNING',?,?,?)",setId,k,cases,actor);
   long runId=db.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
   db.update("INSERT INTO admin_audit_logs(actor_id,action,target_type,target_id,reason,trace_id) VALUES(?,?,?,?,?,?)",actor,"RAG_EVALUATION","RAG",Long.toString(runId),"启动检索评估，K="+k,trace);
   runner.execute(()->execute(runId,setId,k));
   return Map.of("runId",runId,"status","RUNNING");
  }catch(Exception error){
   running.set(false);
   return Map.of("error","评估启动失败");
  }
 }
 private void execute(long runId,long setId,int k){
  int cases=0,errors=0,answerable=0,noAnswerCases=0,noAnswerHandled=0,hitCount=0,citationChecked=0,citationValid=0,degradedCount=0,totalLatency=0;
  double reciprocalSum=0;int indexVersion=0;Set<Long> published;
  try{published=new HashSet<>(db.queryForList("SELECT id FROM knowledge_entries WHERE status='PUBLISHED'",Long.class));}
  catch(Exception error){published=Set.of();}
  var service=searches.getIfAvailable();
  try{
   for(var item:db.queryForList("SELECT id,question,expected_keywords,no_answer FROM rag_eval_cases WHERE set_id=? ORDER BY id",setId)){
    cases++;
    long caseId=((Number)item.get("id")).longValue();
    String question=String.valueOf(item.get("question"));
    boolean noAnswer=((Number)item.get("no_answer")).intValue()!=0;
    if(noAnswer)noAnswerCases++;else answerable++;
    long started=System.nanoTime();KnowledgeIndexService.SearchResult result=null;String error=null;
    try{
     if(service==null)throw new IllegalStateException("检索服务未配置");
     result=service.searchDetailed(question,k,null);
     indexVersion=result.indexVersion();
    }catch(Exception failure){
     errors++;error=cut(failure.getClass().getSimpleName()+": "+failure.getMessage(),300);
    }
    int latency=(int)((System.nanoTime()-started)/1_000_000);totalLatency+=latency;
    List<String> retrieved=new ArrayList<>();List<String> contents=new ArrayList<>();boolean allPublished=true;int firstHitRank=0;
    if(result!=null){
     if(!result.degraded().isBlank())degradedCount++;
     int rank=0;
     for(var hit:result.items()){
      rank++;
      Object raw=hit.get("document_id");
      if(!(raw instanceof Number)){allPublished=false;continue;}
      long documentId=((Number)raw).longValue();
      if(!published.contains(documentId)){allPublished=false;continue;}
      retrieved.add(documentId+":"+hit.getOrDefault("title",""));
      contents.add(String.valueOf(hit.getOrDefault("title",""))+" "+String.valueOf(hit.getOrDefault("content","")));
      if(firstHitRank==0&&matches(contents.get(contents.size()-1),item.get("expected_keywords")))firstHitRank=rank;
     }
     if(!result.items().isEmpty()){citationChecked++;if(allPublished)citationValid++;}
    }
    boolean hit=firstHitRank>0;boolean handled=noAnswer&&(result==null||result.insufficient()||result.items().isEmpty());
    if(!noAnswer&&hit){hitCount++;reciprocalSum+=1.0/firstHitRank;}
    if(noAnswer&&handled)noAnswerHandled++;
    if(error==null&&result==null)error="检索无响应";
    db.update("INSERT INTO rag_eval_results(run_id,case_id,retrieved_documents,hit,reciprocal_rank,no_answer_handled,latency_ms,degraded,error) VALUES(?,?,?,?,?,?,?,?,?)",
     runId,caseId,cut(String.join(" | ",retrieved),1000),hit?1:0,hit?1.0/firstHitRank:0,noAnswer?(handled?1:0):null,latency,cut(result==null?"":result.degraded(),160),error);
   }
   double recall=answerable==0?0:(double)hitCount/answerable;
   double mrr=answerable==0?0:reciprocalSum/answerable;
   Double noAnswerRate=noAnswerCases==0?null:(double)noAnswerHandled/noAnswerCases;
   Double citationRate=citationChecked==0?null:(double)citationValid/citationChecked;
   String status=errors==0?"SUCCEEDED":(errors>=cases?"FAILED":"PARTIAL");
   db.update("UPDATE rag_eval_runs SET status=?,index_version=?,recall_at_k=?,mrr=?,no_answer_rate=?,citation_valid_rate=?,degraded_count=?,avg_latency_ms=?,note=?,finished_at=UTC_TIMESTAMP(6) WHERE id=?",
    status,indexVersion,recall,mrr,noAnswerRate,citationRate,degradedCount,cases==0?0:totalLatency/cases,cut("errors="+errors+", cases="+cases,500),runId);
  }catch(Exception failure){
   log.warn("RAG evaluation {} failed",runId,failure);
   db.update("UPDATE rag_eval_runs SET status='FAILED',note=?,finished_at=UTC_TIMESTAMP(6) WHERE id=?",cut("评估执行失败："+failure.getMessage(),500),runId);
  }finally{
   running.set(false);
  }
 }
 private static boolean matches(String text,Object keywords){
  String value=text.toLowerCase();
  for(String keyword:split(keywords)){
   if(value.contains(keyword.toLowerCase()))return true;
  }
  return false;
 }
 private static List<String> split(Object keywords){
  if(keywords==null)return List.of();
  List<String> result=new ArrayList<>();
  for(String value:String.valueOf(keywords).split("[,，、;；\\n]")){if(!value.isBlank())result.add(value.strip());}
  return result;
 }
 private static String cut(String value,int max){if(value==null)return null;return value.length()<=max?value:value.substring(0,max);}
}
