package cn.guangji.product;

import cn.guangji.security.AuthenticatedUser;
import cn.guangji.security.AuthenticationFilter;
import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Historical plans are retained solely for authenticated read-only deep links. */
@RestController @RequestMapping("/api/v1/plans") @Profile("mysql")
public class LegacyPlanReadController {
 private final JdbcTemplate db;
 public LegacyPlanReadController(JdbcTemplate db){this.db=db;}
 @GetMapping("/{id}") public ResponseEntity<?> detail(@PathVariable long id,HttpServletRequest request){
  long user=((AuthenticatedUser)request.getAttribute(AuthenticationFilter.USER)).id();
  var plans=db.queryForList("SELECT id,title,scene_type sceneType,people_count peopleCount,device,constraints_note constraintsNote,location_note locationNote,people_relation peopleRelation,equipment_detail equipmentDetail,shoot_at shootAt,version FROM light_plans WHERE id=? AND user_id=?",id,user);
  if(plans.isEmpty())return ResponseEntity.notFound().build();
  var result=new LinkedHashMap<>(plans.get(0));
  result.put("steps",db.queryForList("SELECT position,title,subject_hint subjectHint,photographer_hint photographerHint,notes FROM light_plan_steps WHERE plan_id=? ORDER BY position",id));
  result.put("readOnly",true);
  return ResponseEntity.ok(result);
 }
}
