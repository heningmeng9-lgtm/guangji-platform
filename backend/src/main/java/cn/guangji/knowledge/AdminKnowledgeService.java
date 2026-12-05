package cn.guangji.knowledge;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Admin curation of knowledge base entries. Every mutation writes an audit trail.
 *  Index status stays honest: entries remain NOT_INDEXED until the real Milvus
 *  ingestion pipeline is connected; nothing here pretends embeddings were built. */
@Service @Profile("mysql")
public class AdminKnowledgeService {
 private final JdbcTemplate db;
 public AdminKnowledgeService(JdbcTemplate db){this.db=db;}
 public Map<String,Object> list(String status,String category,String keyword,int page,int size){
  var where=new StringBuilder(" FROM knowledge_entries WHERE 1=1");var args=new ArrayList<Object>();
  if(status!=null){where.append(" AND status=?");args.add(status);}
  if(category!=null){where.append(" AND category=?");args.add(category);}
  if(keyword!=null){String p="%"+keyword.replace("\\","\\\\").replace("%","\\%").replace("_","\\_")+"%";where.append(" AND (title LIKE ? OR summary LIKE ?)");args.add(p);args.add(p);}
  String columns="id,title,category,summary,status,index_status AS indexStatus,segment_count AS segmentCount,vector_status AS vectorStatus,es_status AS esStatus,vector_error AS vectorError,es_error AS esError,content_hash AS contentHash,index_version AS indexVersion,version,source_name AS sourceName,author,license_note AS licenseNote,published_at AS publishedAt,created_at AS createdAt,updated_at AS updatedAt";
  var items=db.queryForList("SELECT "+columns+where+" ORDER BY id DESC LIMIT ? OFFSET ?",pageArgs(args,size,page));
  Long total=db.queryForObject("SELECT COUNT(*)"+where,Long.class,args.toArray());
  return Map.of("items",items,"page",page,"pageSize",size,"total",total==null?0:total);
 }
 public Map<String,Object> detail(long id){
  var rows=db.queryForList("SELECT id,title,category,summary,content,status,index_status AS indexStatus,segment_count AS segmentCount,vector_status AS vectorStatus,es_status AS esStatus,vector_error AS vectorError,es_error AS esError,content_hash AS contentHash,index_version AS indexVersion,version,source_name AS sourceName,source_url AS sourceUrl,author,license_note AS licenseNote,published_at AS publishedAt,created_by AS createdBy,created_at AS createdAt,updated_at AS updatedAt FROM knowledge_entries WHERE id=?",id);
  return rows.isEmpty()?Map.of():rows.get(0);
 }
 @Transactional public long create(long actor,AdminKnowledgeController.Brief input,String trace){
  db.update("INSERT INTO knowledge_entries(title,category,summary,content,source_name,source_url,author,license_note,created_by) VALUES(?,?,?,?,?,?,?,?,?)",
   input.title().strip(),input.category().strip(),blank(input.summary()),input.content().strip(),blank(input.sourceName()),blank(input.sourceUrl()),blank(input.author()),input.licenseNote().strip(),actor);
  long id=db.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
  audit(actor,"KNOWLEDGE_CREATED",id,"管理员创建知识条目",trace);
  return id;
 }
 @Transactional public String update(long actor,long id,AdminKnowledgeController.Brief input,String trace){
  var rows=db.queryForList("SELECT status FROM knowledge_entries WHERE id=? FOR UPDATE",id);
  if(rows.isEmpty())return "NOT_FOUND";
  if("ARCHIVED".equals(rows.get(0).get("status")))return "IMMUTABLE";
  db.update("UPDATE knowledge_entries SET title=?,category=?,summary=?,content=?,source_name=?,source_url=?,author=?,license_note=?,version=version+1,index_status='NOT_INDEXED',vector_status='NOT_INDEXED',es_status='NOT_INDEXED',vector_error=NULL,es_error=NULL,index_error=NULL,content_hash=NULL WHERE id=?",
   input.title().strip(),input.category().strip(),blank(input.summary()),input.content().strip(),blank(input.sourceName()),blank(input.sourceUrl()),blank(input.author()),input.licenseNote().strip(),id);
  audit(actor,"KNOWLEDGE_UPDATED",id,"管理员更新知识条目，版本递增",trace);
  return "OK";
 }
 @Transactional public String publish(long actor,long id,String reason,String trace){
  int updated=db.update("UPDATE knowledge_entries SET status='PUBLISHED',published_at=IFNULL(published_at,UTC_TIMESTAMP(6)) WHERE id=? AND status='DRAFT'",id);
  if(updated==0)return currentState(id,"NOT_FOUND","BAD_STATE");
  audit(actor,"KNOWLEDGE_PUBLISHED",id,reason,trace);
  return "OK";
 }
 @Transactional public String archive(long actor,long id,String reason,String trace){
  int updated=db.update("UPDATE knowledge_entries SET status='ARCHIVED' WHERE id=? AND status='PUBLISHED'",id);
  if(updated==0)return currentState(id,"NOT_FOUND","BAD_STATE");
  audit(actor,"KNOWLEDGE_ARCHIVED",id,reason,trace);
  return "OK";
 }
 private String currentState(long id,String missing,String conflict){var rows=db.queryForList("SELECT status FROM knowledge_entries WHERE id=?",id);return rows.isEmpty()?missing:conflict;}
 private void audit(long actor,String action,long target,String reason,String trace){db.update("INSERT INTO admin_audit_logs(actor_id,action,target_type,target_id,reason,trace_id) VALUES(?,?,?,?,?,?)",actor,action,"KNOWLEDGE",Long.toString(target),reason,trace);}
 private String blank(String value){return value==null||value.isBlank()?null:value.strip();}
 private Object[] pageArgs(List<Object> args,int size,int page){var paged=new ArrayList<>(args);paged.add(size);paged.add((page-1)*size);return paged.toArray();}
}
