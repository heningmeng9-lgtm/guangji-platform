package cn.guangji;
import cn.guangji.credits.CreditService;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.mockito.Mockito.*;
class CreditServiceTest {
 @Test void initialGrantIsWrittenOnlyWhenAccountIsCreated(){var db=mock(JdbcTemplate.class);var service=new CreditService(db);when(db.update(contains("INSERT IGNORE INTO ai_credit_accounts"),eq(5L),eq(3L))).thenReturn(1,0);service.ensureAccount(5);service.ensureAccount(5);verify(db,times(1)).update(contains("INSERT INTO ai_credit_ledger"),eq(5L),eq(3L));}
}
