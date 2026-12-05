package cn.guangji.credits;

import cn.guangji.security.AuthenticatedUser;
import cn.guangji.security.AuthenticationFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

/** User-owned post-task evaluation; it never changes the generated plan automatically. */
@RestController @RequestMapping("/api/v1/ai/tasks") @Profile("mysql")
public class AiTaskEvaluationController {
 private final JdbcTemplate db; public AiTaskEvaluationController(JdbcTemplate db){this.db=db;}
 public record Evaluation(@Min(1) @Max(5) Integer relevance,@Min(1) @Max(5) Integer executable,@Min(1) @Max(5) Integer citation,@Size(max=2000) String notes){}
 @PutMapping("/{id}/evaluation") public ResponseEntity<?> save(@PathVariable long id,@Valid @RequestBody Evaluation value,HttpServletRequest request){
  long user=((AuthenticatedUser)request.getAttribute(AuthenticationFilter.USER)).id();
  Integer exists=db.query("SELECT 1 FROM ai_tasks WHERE id=? AND user_id=? AND status='SUCCEEDED'",rs->rs.next()?1:null,id,user);
  if(exists==null)return ResponseEntity.status(404).body(Map.of("message","只能评价自己的已完成任务"));
  db.update("INSERT INTO ai_task_evaluations(task_id,evaluator_id,relevance_score,executable_score,citation_score,notes) VALUES(?,?,?,?,?,?) ON DUPLICATE KEY UPDATE relevance_score=VALUES(relevance_score),executable_score=VALUES(executable_score),citation_score=VALUES(citation_score),notes=VALUES(notes)",id,user,value.relevance(),value.executable(),value.citation(),value.notes()==null?null:value.notes().strip());
  return ResponseEntity.ok(Map.of("saved",true));
 }
}
