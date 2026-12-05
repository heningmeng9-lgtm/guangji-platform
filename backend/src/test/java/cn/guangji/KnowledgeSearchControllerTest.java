package cn.guangji;

import cn.guangji.knowledge.KnowledgeIndexService;
import cn.guangji.knowledge.KnowledgeSearchController;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class KnowledgeSearchControllerTest {
 @SuppressWarnings("unchecked") @Test void archivedDocumentsAreRemovedFromSearchHits(){
  ObjectProvider<KnowledgeIndexService> services=mock(ObjectProvider.class);
  var index=mock(KnowledgeIndexService.class);
  ObjectProvider<JdbcTemplate> dbs=mock(ObjectProvider.class);
  var db=mock(JdbcTemplate.class);
  when(services.getIfAvailable()).thenReturn(index);when(dbs.getIfAvailable()).thenReturn(db);
  when(index.searchDetailed(eq("光线"),eq(5),isNull())).thenReturn(new KnowledgeIndexService.SearchResult(
   List.of(Map.of("document_id",1,"content","已发布"),Map.of("document_id",2,"content","已归档")),"",false,null,false,0,null));
  when(db.queryForList(anyString(),eq(Long.class),eq(1L),eq(2L))).thenReturn(List.of(1L));
  var controller=new KnowledgeSearchController(services,dbs);
  var response=controller.search("光线",5,null);
  assertEquals(200,response.getStatusCode().value());
  @SuppressWarnings("unchecked") var body=(Map<String,Object>)response.getBody();
  @SuppressWarnings("unchecked") var items=(List<Map<String,Object>>)body.get("items");
  assertEquals(1,items.size());
  assertEquals(1,((Number)items.get(0).get("document_id")).intValue());
 }
 @SuppressWarnings("unchecked") @Test void searchRejectsShortOrMissingTerms(){
  ObjectProvider<KnowledgeIndexService> services=mock(ObjectProvider.class);
  ObjectProvider<JdbcTemplate> dbs=mock(ObjectProvider.class);
  var controller=new KnowledgeSearchController(services,dbs);
  assertEquals(400,controller.search("  ",5,null).getStatusCode().value());
  assertEquals(400,controller.search("光线",0,null).getStatusCode().value());
  verifyNoInteractions(services,dbs);
 }
}
