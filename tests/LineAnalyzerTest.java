import com.drawcoach.coach.LineAnalyzer;
import java.util.Arrays;
public class LineAnalyzerTest {
 static final int W=240,H=160;
 static int[] blank(){int[] a=new int[W*H];Arrays.fill(a,255);return a;}
 static void dot(int[] a,int x,int y){for(int dy=-1;dy<=1;dy++)for(int dx=-1;dx<=1;dx++)if(x+dx>=0&&x+dx<W&&y+dy>=0&&y+dy<H)a[(y+dy)*W+x+dx]=0;}
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+m);}
 public static void main(String[] args){int[] b=blank(),a=b.clone();for(int x=30;x<210;x++)dot(a,x,80);var r=LineAnalyzer.analyze(b,a,W,H,1);check(r.valid&&r.error<.5&&r.angle<1,"horizontal");
 a=b.clone();for(int y=25;y<135;y++)dot(a,120,y);r=LineAnalyzer.analyze(b,a,W,H,1);check(r.valid&&r.angle>89&&r.message.contains("方向"),"wrong direction");
 a=b.clone();for(int x=30;x<210;x++)dot(a,x,(int)(80+13*Math.sin((x-30)*.08)));r=LineAnalyzer.analyze(b,a,W,H,0);check(r.valid&&r.error>2,"wave deviation");
 check(!LineAnalyzer.analyze(b,b,W,H,0).valid,"empty");
 a=b.clone();for(int x=30;x<210;x++){dot(a,x,50);dot(a,x,100);}check(!LineAnalyzer.analyze(b,a,W,H,0).valid,"multiple strokes");
 a=b.clone();Arrays.fill(a,0);check(!LineAnalyzer.analyze(b,a,W,H,0).valid,"large change");
 a=b.clone();for(int x=30;x<38;x++)dot(a,x,80);check(!LineAnalyzer.analyze(b,a,W,H,0).valid,"short stroke");
 a=b.clone();for(int x=30;x<130;x++)dot(a,x,x-10);r=LineAnalyzer.analyze(b,a,W,H,3);check(r.valid&&Math.abs(r.angle-45)<1&&r.error<.5,"diagonal");
 }
}
