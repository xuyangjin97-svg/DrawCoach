import com.drawcoach.coach.*;
import java.util.Arrays;
public class CoachSessionTest {
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+m);}
 public static void main(String[] args){
  int[] base=new int[240*160];Arrays.fill(base,255);int[] line=base.clone();for(int x=20;x<220;x++)for(int y=79;y<82;y++)line[y*240+x]=0;
  var valid=LineAnalyzer.analyze(base,line,240,160,1);var invalid=LineAnalyzer.analyze(base,base,240,160,1);
  var c=new CoachSession(0,0,0);
  check(!c.begin(invalid,1).isEmpty()&&!c.waiting()&&c.observations()==0,"invalid capture does not count as learning");
  check(c.begin(valid,1).contains("猜")&&c.waiting(),"question precedes evidence");
  check(c.answer(0).contains("一致")&&c.observations()==1&&c.matches()==1,"matched self judgment recorded");
  check(c.mode()==0&&c.recommendation().contains("证据还少"),"one success never promotes");
  c.answer(0);check(c.observations()==1,"duplicate answer ignored");
  c.begin(valid,1);c.answer(1);check(c.mode()==0&&c.matches()==1,"one error never demotes");
  for(int m=0;m<4;m++){c.mode(m);check(c.mode()==m,"all modes remain open "+m);}
  c.begin(valid,1);c.cancel();check(!c.waiting(),"new round cancels pending question");
  var restored=new CoachSession(3,12,10);check(restored.recommendation().contains("长期记忆"),"recommendation does not claim mastery");
  check(CoachSession.classify(valid,2)==2,"wrong direction is distinct from curved stroke");
 }
}
