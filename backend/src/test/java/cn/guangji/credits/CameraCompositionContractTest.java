package cn.guangji.credits;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CameraCompositionContractTest {
 private static final String OK="""
 {"version":2,"supported":true,"validForSeconds":30,"targetFrame":{"x":0.1,"y":0.1,"width":0.8,"height":0.8},"desiredSubjectBox":{"x":0.4,"y":0.2,"width":0.2,"height":0.6},"anchors":[{"id":"person","role":"PERSON","x":0.5,"y":0.5,"roi":{"x":0.4,"y":0.2,"width":0.2,"height":0.6},"required":true}],"qualityGates":{"minAlignment":0.82,"minSharpness":0.48,"minSubjectVisibility":0.75,"maxTiltDegrees":3,"stableMillis":600},"direction":"LEFT","cameraInstruction":"向左半步","readyInstruction":"构图已对准，可以拍摄。","fallbackInstruction":"靠近一点再试"}
 """;
 @Test void acceptsBoundedV2Guide(){assertTrue(AiTaskService.validContract("COMPOSITION",OK));}
 @Test void rejectsAnchorOutsideRoiAndSlowStability(){assertFalse(AiTaskService.validContract("COMPOSITION",OK.replace("\"x\":0.5,\"y\":0.5","\"x\":0.1,\"y\":0.5")));assertFalse(AiTaskService.validContract("COMPOSITION",OK.replace("\"stableMillis\":600","\"stableMillis\":400")));}
 @Test void acceptsExplicitUnsupportedV2Guide(){assertTrue(AiTaskService.validContract("COMPOSITION","{\"version\":2,\"supported\":false,\"anchors\":[],\"direction\":\"HOLD\",\"cameraInstruction\":\"请自由拍摄\"}"));}
 @Test void acceptsCompositionNoteAndRejectsOversizedNote(){
  assertTrue(AiTaskService.validContract("COMPOSITION",OK.replace("\"fallbackInstruction\"","\"compositionNote\":\"竖图中人物位于右三分线，保留墙面光影与前景呼应。\",\"fallbackInstruction\"")));
  assertFalse(AiTaskService.validContract("COMPOSITION",OK.replace("\"fallbackInstruction\"","\"compositionNote\":\""+"长".repeat(81)+"\",\"fallbackInstruction\"")));
 }
}
