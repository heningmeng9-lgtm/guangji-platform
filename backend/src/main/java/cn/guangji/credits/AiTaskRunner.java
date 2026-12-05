package cn.guangji.credits;

import jakarta.annotation.PreDestroy;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** 在请求线程之外执行慢速模型调用，任务创建后立即返回排队状态。 */
@Component @Profile("mysql")
public class AiTaskRunner {
 private static final Logger log=LoggerFactory.getLogger(AiTaskRunner.class);
 private final ThreadPoolExecutor executor; private final AiRuntimePolicy policy;
 public AiTaskRunner(AiRuntimePolicy policy){this.policy=policy;
  executor=new ThreadPoolExecutor(2,4,60,TimeUnit.SECONDS,new ArrayBlockingQueue<>(32),r->{var thread=new Thread(r,"ai-task");thread.setDaemon(true);return thread;});
 }
 /** @return false 表示队列已满，调用方需立即释放预留额度 */
 public boolean submit(Runnable work){
  if(executor.getActiveCount()>=policy.maxConcurrent())return false;try{executor.execute(work);return true;}
  catch(RejectedExecutionException ex){log.warn("AI task queue is full, rejecting work");return false;}
 }
 @PreDestroy void shutdown(){
  executor.shutdown();
  try{if(!executor.awaitTermination(15,TimeUnit.SECONDS))executor.shutdownNow();}
  catch(InterruptedException ex){Thread.currentThread().interrupt();executor.shutdownNow();}
 }
}
