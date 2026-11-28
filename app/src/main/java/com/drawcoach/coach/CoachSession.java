package com.drawcoach.coach;

/** Offline, per-skill guidance. Geometry is evidence, never a claim of artistic mastery. */
public final class CoachSession {
    public static final String[] MODES={"AI 带领","共同思考","自主思考","自然应用"};
    private int mode;
    private LineAnalyzer.Result pending;
    private int expected;
    private int observations, matches;
    public CoachSession(int mode,int observations,int matches){
        this.mode=Math.max(0,Math.min(3,mode));this.observations=Math.max(0,observations);
        this.matches=Math.max(0,Math.min(this.observations,matches));
    }
    public void mode(int m){mode=Math.max(0,Math.min(3,m));}
    public int mode(){return mode;}
    public int observations(){return observations;}
    public int matches(){return matches;}
    public boolean waiting(){return pending!=null;}
    public void cancel(){pending=null;}
    public static int classify(LineAnalyzer.Result r,int direction){
        if(!r.valid)return -1;
        double angular=direction==1?r.angle:direction==2?Math.abs(90-r.angle):direction==3?Math.abs(45-r.angle):0;
        return r.error>2?1:angular>8?2:0;
    }
    public String begin(LineAnalyzer.Result r,int direction){
        cancel();if(!r.valid)return r.message;
        pending=r;expected=classify(r,direction);
        String question="问：这条线主要是稳定、弯曲，还是方向偏差？\n猜：先点下方判断，再对照测量。";
        if(mode==0)question="先认识：弯曲是偏离自身主轴；方向偏差是整条线偏离练习方向。\n"+question;
        if(mode==2)question="请独立判断，并口头解释你的依据。\n"+question;
        if(mode==3)question="把这次观察用到草图中的一条直线。\n"+question;
        return MODES[mode]+" · 只练一个知识点\n"+question;
    }
    public String answer(int guess){
        if(pending==null)return "请先准备并画一条线。";
        if(guess<0||guess>2)throw new IllegalArgumentException("guess");
        LineAnalyzer.Result r=pending;pending=null;observations++;boolean correct=guess==expected;if(correct)matches++;
        String verdict=correct?"你的判断与本次几何测量一致。":"本次判断与测量不一致，请检查依据。";
        String evidence=String.format(java.util.Locale.ROOT,"证：轴偏离 %.1f%%，角度 %.0f°。",r.error,r.angle);
        String challenge=expected==2?"杠：一条很直的线，方向一定正确吗？":expected==1?"杠：转动画布能消除线本身的弯曲吗？":"杠：只画对一次，能说明以后都稳定吗？";
        return verdict+"\n"+challenge+"\n"+evidence+"\n"+r.message+"\n讲：请口头说明依据和下一笔只改哪一点。需要提示可随时切换 AI 带领。";
    }
    public String recommendation(){
        if(observations<4)return "证据还少，按需要选择帮助；一次对错不改变模式。";
        double rate=(double)matches/observations;
        return rate>=.8?"多次判断与测量一致，可尝试减少提示；原理、反例和长期记忆仍需自己验证。":"部分判断需再对照证据，可请求更多提示；所有模式仍可选。";
    }
}
