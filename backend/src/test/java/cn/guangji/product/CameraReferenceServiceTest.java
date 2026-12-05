package cn.guangji.product;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CameraReferenceServiceTest {
 @Test void freeShootingNeedsNoReference(){
  var db=mock(JdbcTemplate.class);
  assertEquals("",new CameraReferenceService(db).context(1,Map.of()));verifyNoInteractions(db);
 }
 @Test void privateInspirationMustBelongToUser(){
  var db=mock(JdbcTemplate.class);
  when(db.queryForList("SELECT title,note,place_note FROM inspirations WHERE id=? AND user_id=?",9L,2L)).thenReturn(List.of());
  var error=assertThrows(ResponseStatusException.class,()->new CameraReferenceService(db).context(2,Map.of("reference_type","INSPIRATION","reference_id",9L)));
  assertEquals(404,error.getStatusCode().value());
  verify(db).queryForList("SELECT title,note,place_note FROM inspirations WHERE id=? AND user_id=?",9L,2L);
 }
 @Test void actualHintsAreIncludedAndStaleVersionRejected(){
  var db=mock(JdbcTemplate.class);
  String sql="SELECT title,scene_type,people_count,device,subject_hint,photographer_hint,notes,version FROM photo_styles WHERE id=? AND status='PUBLISHED'";
  when(db.queryForList(sql,9L)).thenReturn(List.of(Map.of("title","窗边人像","photographer_hint","侧面取景","version",3)));
  var service=new CameraReferenceService(db);
  assertTrue(service.context(2,Map.of("reference_type","STYLE","reference_id",9L,"reference_version",3)).contains("侧面取景"));
  var error=assertThrows(ResponseStatusException.class,()->service.context(2,Map.of("reference_type","STYLE","reference_id",9L,"reference_version",2)));
  assertEquals(409,error.getStatusCode().value());
 }
 @Test void assistantPlanBelongsToSelectedReplyAndTip(){
  var db=mock(JdbcTemplate.class);
  var service=new CameraReferenceService(db);
  String sql="SELECT m.content_json content FROM photo_assistant_messages m JOIN photo_assistant_conversations c ON c.id=m.conversation_id WHERE m.id=? AND c.user_id=? AND c.deleted_at IS NULL AND m.role='ASSISTANT' AND m.status='SUCCEEDED'";
  var card="""
   {"recommendation":"咖啡店双人互动","tips":[{"subject":"递甜点","photographer":"固定1×"},{"subject":"碰杯","photographer":"桌边平拍"}]}
   """;
  when(db.queryForList(sql,11L,2L)).thenReturn(List.of(Map.of("content",card)));
  var ref=Map.<String,Object>of("reference_type","AI_PLAN","reference_id",11L,"reference_version",2);
  assertEquals("碰杯",service.snapshot(2,ref).path("subject_hint").asText());
  assertFalse(service.context(2,ref).contains("递甜点"));
  assertThrows(ResponseStatusException.class,()->service.snapshot(9,ref));
  var stale=new java.util.HashMap<>(ref);stale.put("reference_version",3);
  assertThrows(ResponseStatusException.class,()->service.snapshot(2,stale));
 }
}
