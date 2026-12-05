package cn.guangji.security;
import org.slf4j.Logger; import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider; import org.springframework.core.env.Environment; import org.springframework.mail.SimpleMailMessage; import org.springframework.mail.javamail.JavaMailSender; import org.springframework.stereotype.Service;
/** Sends verification codes when SMTP is configured; otherwise writes them to the log for local development. */
@Service public class VerificationMailSender {
 private static final Logger log=LoggerFactory.getLogger(VerificationMailSender.class);
 private final ObjectProvider<JavaMailSender> mail; private final Environment environment;
 public VerificationMailSender(ObjectProvider<JavaMailSender> mail,Environment environment){this.mail=mail;this.environment=environment;}
 public void send(String email,String purpose,String code){
  String host=environment.getProperty("spring.mail.host");
  String text="光迹验证码："+code+"。10 分钟内有效，仅可使用一次；如非本人操作请忽略本邮件。";
  if(host==null||host.isBlank()){if(environment.getProperty("guangji.email-log-fallback",Boolean.class,false)){log.info("SMTP 未配置，邮箱验证码 purpose={} email={} code={}",purpose,email,code);return;}throw new IllegalStateException("邮件服务未配置");}
  var sender=mail.getIfAvailable();if(sender==null){throw new IllegalStateException("邮件服务未配置");}
  try{var message=new SimpleMailMessage();message.setTo(email);message.setSubject("光迹邮箱验证码");message.setText(text);String from=environment.getProperty("spring.mail.from");if(from==null||from.isBlank())from=environment.getProperty("spring.mail.username");if(from!=null&&!from.isBlank())message.setFrom(from);sender.send(message);}
  catch(Exception ex){log.warn("邮箱验证码发送失败 email={} purpose={}",email,purpose,ex);throw new IllegalStateException("验证码发送失败，请稍后重试");}
 }
}
