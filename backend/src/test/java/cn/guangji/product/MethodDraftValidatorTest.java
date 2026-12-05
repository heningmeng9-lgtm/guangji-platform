package cn.guangji.product;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MethodDraftValidatorTest {
 private final ObjectMapper json=new ObjectMapper();
 private final MethodDraftValidator validator=new MethodDraftValidator(json);
 private String valid(){return """
  {"title":"公园朋友照","goal":"自然互动","conditions":["公园"],"assumptions":[],"subjectHints":["边走边聊"],"photographerHints":["斜后方跟拍"],"frameIdeas":[{"title":"散步","description":"保留环境"}],"notes":[],"sourceInspirationIds":[11,12]}
  """;}
 @Test void acceptsOnlyExpectedSourceIds() throws Exception {assertDoesNotThrow(()->validator.validate(json.readTree(valid()),List.of(11L,12L)));}
 @Test void rejectsUnknownFields() throws Exception {var node=json.readTree(valid());((com.fasterxml.jackson.databind.node.ObjectNode)node).put("unexpected","x");assertThrows(IllegalArgumentException.class,()->validator.validate(node,List.of(11L,12L)));}
 @Test void rejectsMismatchedSources() throws Exception {var node=json.readTree(valid());((com.fasterxml.jackson.databind.node.ArrayNode)node.get("sourceInspirationIds")).set(1,json.getNodeFactory().numberNode(13));assertThrows(IllegalArgumentException.class,()->validator.validate(node,List.of(11L,12L)));}
}
