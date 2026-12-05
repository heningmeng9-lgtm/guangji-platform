package cn.guangji;

import cn.guangji.security.AuthService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@EnabledIfEnvironmentVariable(named="GUANGJI_MYSQL_TEST",matches="true")
@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("mysql")
@TestPropertySource(properties={"guangji.sandbox-payments-enabled=true","guangji.storage-dir=./target/core-flow-uploads"})
class CoreFlowMySqlTest {
 @Autowired AuthService auth; @Autowired JdbcTemplate db; @Autowired MockMvc mvc; @Autowired ObjectMapper json;
 String body(Object value)throws Exception{return json.writeValueAsString(value);}
 long id(MvcResult result)throws Exception{return json.readTree(result.getResponse().getContentAsByteArray()).path("data").path("id").asLong();}
 String token(AuthService.Session session){return "Bearer "+session.accessToken();}
 @Test void legacyMarketplaceEndpointsAreRetired() throws Exception {
  mvc.perform(post("/api/v1/bookings").contentType(MediaType.APPLICATION_JSON).content("{}"))
   .andExpect(status().isGone()).andExpect(jsonPath("$.code").value("GONE"));
 }
}
