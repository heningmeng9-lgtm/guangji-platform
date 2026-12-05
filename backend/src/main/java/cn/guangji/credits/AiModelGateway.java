package cn.guangji.credits;
public interface AiModelGateway {
 record Usage(String model,long promptTokens,long completionTokens,long totalTokens,long latencyMs) {}
 String generate(AiTaskService.Input input);
 String analyze(AiTaskService.Input input, byte[] image);
 default Usage lastUsage(){return null;}
}
