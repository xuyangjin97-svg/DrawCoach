package com.drawcoach.coach;
import java.util.Arrays;

/** Pure Java, intentionally limited to isolated dark strokes on a fixed light canvas. */
public final class LineAnalyzer {
    public static final class Result {
        public final String message; public final double error, angle; public final boolean valid;
        Result(String m,double e,double a,boolean v){message=m;error=e;angle=a;valid=v;}
    }
    public static boolean ink(int old,int now){return old>=175 && old-now>=48 && now<=175;}
    public static int change(int[] a,int[] b){int n=0;for(int i=0;i<a.length;i++)if(Math.abs(a[i]-b[i])>=30)n++;return n;}
    public static int inkCount(int[] a,int[] b){int n=0;for(int i=0;i<a.length;i++)if(ink(a[i],b[i]))n++;return n;}
    public static Result analyze(int[] base,int[] now,int w,int h,int direction){
        if(w<=0||h<=0||base.length!=w*h||now.length!=w*h)throw new IllegalArgumentException("frame dimensions");
        int n=0;double sx=0,sy=0;int[] mask=new int[w*h];int[] queue=new int[w*h];
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){int k=y*w+x;if(ink(base[k],now[k])){mask[k]=1;n++;sx+=x;sy+=y;}}
        if(n<35)return new Result("笔迹太少，请画一条较长的黑色细线。",0,0,false);
        if(n>w*h*.08)return new Result("画面变化过大。请不要缩放、移动画布或改变工具。",0,0,false);
        // Reject multiple substantial disconnected marks (8-connectivity).
        int largest=0,components=0;
        for(int k=0;k<mask.length;k++)if(mask[k]==1){int head=0,tail=0;queue[tail++]=k;mask[k]=2;while(head<tail){int q=queue[head++],x=q%w,y=q/w;for(int dy=-1;dy<=1;dy++)for(int dx=-1;dx<=1;dx++){int xx=x+dx,yy=y+dy;if(xx<0||xx>=w||yy<0||yy>=h)continue;int j=yy*w+xx;if(mask[j]==1){mask[j]=2;queue[tail++]=j;}}}largest=Math.max(largest,tail);if(tail>=12)components++;}
        if(components>1||largest<n*.88)return new Result("出现多段笔迹或画面干扰，请重新准备，只画一条连续线。",0,0,false);
        double mx=sx/n,my=sy/n,xx=0,yy=0,xy=0;
        for(int k=0;k<mask.length;k++)if(mask[k]!=0){double x=k%w-mx,y=k/w-my;xx+=x*x;yy+=y*y;xy+=x*y;}
        double theta=.5*Math.atan2(2*xy,xx-yy),ux=Math.cos(theta),uy=Math.sin(theta),lo=Double.POSITIVE_INFINITY,hi=Double.NEGATIVE_INFINITY;
        for(int k=0;k<mask.length;k++)if(mask[k]!=0){double x=k%w-mx,y=k/w-my,t=x*ux+y*uy;lo=Math.min(lo,t);hi=Math.max(hi,t);}
        double len=hi-lo;if(len<Math.min(w,h)*.18)return new Result("线条太短。请在画面中央画得更长。",0,0,false);
        double[] sum=new double[16];int[] count=new int[16];
        for(int k=0;k<mask.length;k++)if(mask[k]!=0){double x=k%w-mx,y=k/w-my,t=x*ux+y*uy,p=-x*uy+y*ux;int bin=Math.min(15,Math.max(0,(int)((t-lo)/len*16)));sum[bin]+=p;count[bin]++;}
        double e=0;int bins=0;for(int i=0;i<16;i++)if(count[i]>0){e+=Math.pow(sum[i]/count[i],2);bins++;}
        double error=Math.sqrt(e/Math.max(1,bins))/len*100,angle=Math.abs(Math.toDegrees(theta));double angular=direction==1?angle:direction==2?Math.abs(90-angle):direction==3?Math.abs(45-angle):0;
        String m;if(error>2.0)m="线条偏离参考轴较大。下一笔先练慢速、连续的一笔。";else if(angular>8)m="方向偏差较大。先对准起点和终点，再一笔连接。";else m="这条线达到当前几何标准。再画一条验证稳定性。";
        return new Result(m,error,angle,true);
    }
}
