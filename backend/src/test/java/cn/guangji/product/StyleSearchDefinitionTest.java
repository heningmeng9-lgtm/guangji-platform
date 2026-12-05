package cn.guangji.product;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StyleSearchDefinitionTest {
 @Test void indexDefinitionSerializesWithExactFiltersAndSingleShard() throws Exception {
  var json=new ObjectMapper();
  var node=json.readTree(json.writeValueAsString(StyleSearchService.indexDefinition()));
  assertEquals(1,node.at("/settings/number_of_shards").asInt());
  assertEquals(0,node.at("/settings/number_of_replicas").asInt());
  assertEquals("keyword",node.at("/mappings/properties/status/type").asText());
  assertEquals("text",node.at("/mappings/properties/title/type").asText());
 }
}
