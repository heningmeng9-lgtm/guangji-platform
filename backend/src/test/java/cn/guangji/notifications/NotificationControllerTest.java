package cn.guangji.notifications;

import cn.guangji.security.AuthenticatedUser;
import cn.guangji.security.AuthenticationFilter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class NotificationControllerTest {
 @SuppressWarnings("unchecked") @Test void readIsScopedToAuthenticatedOwner(){
  ObjectProvider<JdbcTemplate> providers=mock(ObjectProvider.class);var db=mock(JdbcTemplate.class);when(providers.getIfAvailable()).thenReturn(db);
  var request=new MockHttpServletRequest();request.setAttribute(AuthenticationFilter.USER,new AuthenticatedUser(2,AuthenticatedUser.Role.USER));
  when(db.queryForObject(anyString(),eq(Boolean.class),eq(10L),eq(2L))).thenReturn(false,true);
  var controller=new NotificationController(providers);
  assertEquals(404,controller.read(10,request).getStatusCode().value());verify(db,never()).update(anyString(),eq(10L),eq(2L));
  assertEquals(200,controller.read(10,request).getStatusCode().value());verify(db).update(contains("COALESCE"),eq(10L),eq(2L));
 }
}
