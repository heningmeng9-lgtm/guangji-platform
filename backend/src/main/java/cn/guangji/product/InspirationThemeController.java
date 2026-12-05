package cn.guangji.product;

import cn.guangji.security.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** Themes are a private, optional view over inspirations.  They never own data. */
@RestController @RequestMapping("/api/v1") @Profile("mysql")
public class InspirationThemeController {
 private final JdbcTemplate db; public InspirationThemeController(JdbcTemplate db){this.db=db;}
 private long user(HttpServletRequest r){return ((AuthenticatedUser)r.getAttribute(AuthenticationFilter.USER)).id();}
 record Theme(@NotBlank @Size(max=160) String name,@Size(max=1000) String aiSummary,List<Long> inspirationIds){}
 record Link(@NotNull @Positive Long inspirationId,@Size(max=16) String source){}
 @GetMapping("/inspiration-themes") public Object list(HttpServletRequest r){long u=user(r);var rows=db.queryForList("SELECT t.id,t.name,t.ai_summary aiSummary,t.created_at createdAt,t.updated_at updatedAt,COUNT(x.inspiration_id) inspirationCount FROM inspiration_themes t LEFT JOIN inspiration_theme_inspirations x ON x.theme_id=t.id WHERE t.user_id=? GROUP BY t.id ORDER BY t.updated_at DESC,t.id DESC",u);for(var row:rows)row.put("inspirations",items(((Number)row.get("id")).longValue(),u));return rows;}
 @GetMapping("/inspiration-themes/{id}") public ResponseEntity<?> one(@PathVariable long id,HttpServletRequest r){long u=user(r);var rows=db.queryForList("SELECT id,name,ai_summary aiSummary,created_at createdAt,updated_at updatedAt FROM inspiration_themes WHERE id=? AND user_id=?",id,u);if(rows.isEmpty())return ResponseEntity.notFound().build();rows.get(0).put("inspirations",items(id,u));return ResponseEntity.ok(rows.get(0));}
 @PostMapping("/inspiration-themes") @Transactional public ResponseEntity<?> create(@Valid @RequestBody Theme input,HttpServletRequest r){long u=user(r);List<Long> ids=clean(input.inspirationIds());if(ids.size()>10)return ResponseEntity.badRequest().body(Map.of("message","一个主题一次最多关联 10 条灵感"));if(!owned(u,ids))return ResponseEntity.status(404).body(Map.of("message","部分灵感不存在或无权访问"));db.update("INSERT INTO inspiration_themes(user_id,name,ai_summary) VALUES(?,?,?)",u,input.name().strip(),blank(input.aiSummary()));long id=db.queryForObject("SELECT LAST_INSERT_ID()",Long.class);link(id,u,ids,"MANUAL");return ResponseEntity.status(201).body(Map.of("id",id));}
 @PutMapping("/inspiration-themes/{id}") public ResponseEntity<?> update(@PathVariable long id,@Valid @RequestBody Theme input,HttpServletRequest r){int n=db.update("UPDATE inspiration_themes SET name=?,ai_summary=? WHERE id=? AND user_id=?",input.name().strip(),blank(input.aiSummary()),id,user(r));return n==0?ResponseEntity.notFound().build():ResponseEntity.ok(Map.of("updated",true));}
 @DeleteMapping("/inspiration-themes/{id}") public ResponseEntity<?> delete(@PathVariable long id,HttpServletRequest r){return db.update("DELETE FROM inspiration_themes WHERE id=? AND user_id=?",id,user(r))==0?ResponseEntity.notFound().build():ResponseEntity.noContent().build();}
 @PostMapping("/inspiration-themes/{id}/inspirations") public ResponseEntity<?> add(@PathVariable long id,@Valid @RequestBody Link input,HttpServletRequest r){long u=user(r);if(!theme(u,id)||!owned(u,List.of(input.inspirationId())))return ResponseEntity.notFound().build();db.update("INSERT IGNORE INTO inspiration_theme_inspirations(theme_id,inspiration_id,position,source) VALUES(?,?,(SELECT COALESCE(MAX(position),-1)+1 FROM (SELECT position FROM inspiration_theme_inspirations q WHERE q.theme_id=?) q),?)",id,input.inspirationId(),id,source(input.source()));return ResponseEntity.status(201).body(Map.of("linked",true));}
 @DeleteMapping("/inspiration-themes/{id}/inspirations/{inspirationId}") public ResponseEntity<?> remove(@PathVariable long id,@PathVariable long inspirationId,HttpServletRequest r){long u=user(r);if(!theme(u,id))return ResponseEntity.notFound().build();db.update("DELETE x FROM inspiration_theme_inspirations x JOIN inspiration_themes t ON t.id=x.theme_id AND t.user_id=? WHERE x.theme_id=? AND x.inspiration_id=?",u,id,inspirationId);return ResponseEntity.noContent().build();}
 @GetMapping("/inspiration-theme-suggestions") public Object suggestions(HttpServletRequest r){long u=user(r);var rows=db.queryForList("SELECT i.id,i.title,i.note,i.source_type sourceType FROM inspirations i WHERE i.user_id=? ORDER BY i.created_at DESC LIMIT 10",u);if(rows.size()<2)return Map.of("items",List.of());Map<String,List<Map<String,Object>>> grouped=new LinkedHashMap<>();for(var x:rows){String seed=(x.get("title")==null?String.valueOf(x.get("note")):String.valueOf(x.get("title"))).strip();if(seed.length()>=2)grouped.computeIfAbsent(seed.substring(0,Math.min(2,seed.length())),k->new ArrayList<>()).add(x);}var out=new ArrayList<Map<String,Object>>();for(var e:grouped.entrySet())if(e.getValue().size()>=2){out.add(Map.of("key","local-"+e.getKey(),"name",e.getKey()+"相关灵感","inspirations",e.getValue().stream().limit(10).toList()));}return Map.of("items",out);}
 private List<Map<String,Object>> items(long theme,long u){return db.queryForList("SELECT i.id,i.title,i.note,i.source_url sourceUrl,i.source_type sourceType,x.position,x.source FROM inspiration_theme_inspirations x JOIN inspirations i ON i.id=x.inspiration_id WHERE x.theme_id=? AND i.user_id=? ORDER BY x.position,x.created_at",theme,u);}
 private boolean theme(long u,long id){return db.queryForObject("SELECT COUNT(*) FROM inspiration_themes WHERE id=? AND user_id=?",Integer.class,id,u)>0;}
 private boolean owned(long u,List<Long> ids){if(ids.isEmpty())return true;String q=String.join(",",Collections.nCopies(ids.size(),"?"));List<Object>a=new ArrayList<>();a.add(u);a.addAll(ids);return db.queryForObject("SELECT COUNT(*) FROM inspirations WHERE user_id=? AND id IN ("+q+")",Integer.class,a.toArray())==ids.size();}
 private void link(long theme,long u,List<Long> ids,String source){int p=0;for(Long id:ids)db.update("INSERT INTO inspiration_theme_inspirations(theme_id,inspiration_id,position,source) VALUES(?,?,?,?)",theme,id,p++,source);}
 private static List<Long> clean(List<Long> xs){return xs==null?List.of():xs.stream().filter(Objects::nonNull).filter(x->x>0).distinct().toList();} private static String blank(String x){return x==null||x.isBlank()?null:x.strip();} private static String source(String x){return "AI".equals(x)?"AI":"MANUAL";}
}
