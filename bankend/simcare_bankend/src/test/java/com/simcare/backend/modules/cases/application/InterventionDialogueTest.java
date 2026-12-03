package com.simcare.backend.modules.cases.application;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class InterventionDialogueTest {
 final ObjectMapper json=new ObjectMapper();final InterventionDialogue dialogue=new InterventionDialogue(null,json,"test");
 String decision(String speech,String topic,boolean end,boolean important,String...resolved)throws Exception{
  Map<String,Object> node=new LinkedHashMap<>();node.put("speech",speech);node.put("topic",topic);node.put("end",end);node.put("newImportantInformation",important);node.put("resolved",Arrays.asList(resolved));node.put("notRelevant",Collections.emptyList());node.put("openingTopic","necessity");return json.writeValueAsString(node);
 }
 @Test void respectsProactiveExplanationAndNeverAsksResolvedConcern()throws Exception{
  InterventionDialogue.State state=new InterventionDialogue.State();
  assertEquals("治疗会疼吗？",dialogue.apply(state,decision("治疗会疼吗？","experience",false,false,"necessity","risk"),1));
  assertEquals("医生，之后还需要做哪些检查或复查？",dialogue.apply(state,decision("有什么风险？","risk",false,false),2));assertFalse(state.ended);
 }
 @Test void permitsOnlyOneFollowUpForOpeningConcern()throws Exception{
  InterventionDialogue.State state=new InterventionDialogue.State();
  assertEquals("能解释治疗的原因吗？",dialogue.apply(state,decision("能解释治疗的原因吗？","necessity",false,false),1));
  assertEquals("医生，之后还需要做哪些检查或复查？",dialogue.apply(state,decision("为什么需要治疗？","necessity",false,false),2));assertFalse(state.ended);
 }
 @Test void endsEarlyAndDoesNotRestartAfterRoutineDoctorResponse()throws Exception{
  InterventionDialogue.State state=new InterventionDialogue.State();
  assertEquals("医生，我明白了，没有其他问题了。",dialogue.apply(state,decision("医生，我明白了，没有其他问题了。",null,true,false,"necessity","risk","arrangements"),1));
  assertEquals(InterventionDialogue.CLOSING,dialogue.apply(state,decision("恢复要多久？","recovery",false,false),2));
  assertEquals("好的，我会配合。",dialogue.apply(state,decision("好的，我会配合。",null,false,false),3));assertTrue(state.ended);
 }
 @Test void onlyOneImportantChangeCanReopenAndRoundsAreBounded()throws Exception{
  InterventionDialogue.State state=new InterventionDialogue.State();state.ended=true;
  assertEquals("新方案的风险是什么？",dialogue.apply(state,decision("新方案的风险是什么？","risk",false,true),1));assertTrue(state.reopened);assertFalse(state.ended);
  state.ended=true;assertEquals(InterventionDialogue.CLOSING,dialogue.apply(state,decision("恢复要多久？","recovery",false,true),2));
  state=new InterventionDialogue.State();state.rounds=7;
  assertEquals(InterventionDialogue.CLOSING,dialogue.apply(state,decision("接下来如何安排？","arrangements",false,false),8));
 }
 @Test void rejectsMalformedDecisionsAndUnclassifiedQuestions()throws Exception{
  assertThrows(Exception.class,()->dialogue.apply(new InterventionDialogue.State(),"不是JSON",1));
  assertThrows(Exception.class,()->dialogue.apply(new InterventionDialogue.State(),decision("为什么？",null,false,false),1));
  assertThrows(Exception.class,()->dialogue.apply(new InterventionDialogue.State(),decision("其他问题？","unknown",false,false),1));
 }
 @Test void keepsFirstCompleteQuestionInsteadOfRejectingSuccessfulReply()throws Exception{
  InterventionDialogue.State state=new InterventionDialogue.State();
  assertEquals("医生，那我现在还不舒服，是不是说明问题还没解决？",dialogue.apply(state,decision("医生，那我现在还不舒服，是不是说明问题还没解决？接下来打算怎么处理？","necessity",false,false),1));
  assertEquals(1,state.rounds);assertFalse(state.ended);
  assertEquals("医生，有什么风险?",InterventionDialogue.oneQuestion("医生，有什么风险?会疼吗？"));
  assertEquals("会疼吗？好的，我在听。",InterventionDialogue.oneQuestion("会疼吗？好的，我在听。"));
  assertEquals("我明白了。",InterventionDialogue.oneQuestion("我明白了。"));
 }
 @Test void vagueReassuranceDoesNotEndAfterOneQuestion()throws Exception{
  InterventionDialogue.State state=new InterventionDialogue.State();
  String answer=dialogue.apply(state,decision("我没有问题了。",null,true,false),1);
  assertEquals("医生，之后还需要做哪些检查或复查？",answer);assertFalse(state.ended);
 }
 @Test void isolatesUsersCasesAndAttempts(){
  assertNotEquals(dialogue.key(1,2,0,"a"),dialogue.key(2,2,0,"a"));assertNotEquals(dialogue.key(1,2,0,"a"),dialogue.key(1,2,0,"b"));assertNotEquals(dialogue.key(1,2,0,"a"),dialogue.key(1,2,1,"a"));
 }
}
