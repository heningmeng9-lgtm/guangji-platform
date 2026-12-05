package cn.guangji.knowledge;

import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** Public, read-only views over published knowledge base entries. Anonymous visitors may browse them. */
@Service @Profile("mysql")
public class KnowledgeService {
 private final JdbcTemplate db;
 public KnowledgeService(JdbcTemplate db){this.db=db;}
 public Map<String,Object> list(String category,String keyword,int page,int size){
  String cat=category==null?"":category;
  String kw=keyword==null?"":keyword;
  String pattern="%"+kw.replace("\\","\\\\").replace("%","\\%").replace("_","\\_")+"%";
  String where=" FROM knowledge_entries WHERE status='PUBLISHED' AND (?='' OR category=?) AND (?='' OR title LIKE ? OR summary LIKE ?)";
  Long total=db.queryForObject("SELECT COUNT(*)"+where,Long.class,cat,cat,kw,pattern,pattern);
  var items=db.queryForList("SELECT id,title,category,summary,source_name AS sourceName,author,license_note AS licenseNote,version,published_at AS publishedAt"+where+" ORDER BY published_at DESC,id DESC LIMIT ? OFFSET ?",cat,cat,kw,pattern,pattern,size,(page-1)*size);
  return Map.of("items",items,"page",page,"pageSize",size,"total",total==null?0:total);
 }
 public Map<String,Object> detail(long id){
  var rows=db.queryForList("SELECT id,title,category,summary,content,source_name AS sourceName,source_url AS sourceUrl,author,license_note AS licenseNote,version,published_at AS publishedAt,updated_at AS updatedAt FROM knowledge_entries WHERE id=? AND status='PUBLISHED'",id);
  return rows.isEmpty()?Map.of():rows.get(0);
 }
}