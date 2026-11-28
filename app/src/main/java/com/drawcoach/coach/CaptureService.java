package com.drawcoach.coach;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.hardware.display.*;
import android.media.*;
import android.media.projection.*;
import android.os.*;
import android.speech.tts.*;
import android.view.*;
import android.widget.*;
import java.nio.ByteBuffer;

public class CaptureService extends Service {
    public static volatile boolean active=false;
    private final Handler main=new Handler(Looper.getMainLooper());
    private HandlerThread thread; private Handler worker;
    private MediaProjection projection; private VirtualDisplay display; private ImageReader reader;
    private CoachSession coach; private LinearLayout answers;
    private WindowManager windows; private LinearLayout panel; private TextView feedback; private TextToSpeech tts;
    private volatile boolean voiceReady=false; private boolean voiceRequested=false; private volatile boolean closing=false;
    private volatile boolean visible=true;
    private int direction, density, width,height; private long armAt, rebaseAt, lastMovementAt;
    private int[] base, previous, latest; private int latestW,latestH; private boolean armed; private int ink;
    private static final long QUIET_MS = 450;
    private static final long REBASE_MS = 250;
    private static final String CHANNEL="drawcoach_capture";
    private final MediaProjection.Callback callback=new MediaProjection.Callback(){
        @Override public void onStop(){main.post(()->stopSelf());}
        @Override public void onCapturedContentResize(int w,int h){if(worker!=null)worker.post(()->{if(display!=null)try{resize(w,h);}catch(RuntimeException e){fail("画面尺寸更新失败");}});}
        @Override public void onCapturedContentVisibilityChanged(boolean shown){visible=shown;if(!shown&&worker!=null)worker.post(()->{latest=null;reset();say("Krita 不可见，请返回后重新准备。",false);});}
    };
    @Override public IBinder onBind(Intent i){return null;}
    private int dp(float n){return (int)(getResources().getDisplayMetrics().density*n+.5f);}
    @Override public int onStartCommand(Intent intent,int flags,int id){
        if(intent==null||"STOP".equals(intent.getAction())){stopSelf();return START_NOT_STICKY;}if(active)return START_NOT_STICKY;
        direction=intent.getIntExtra("direction",0);
        android.content.SharedPreferences prefs=getSharedPreferences("coach",MODE_PRIVATE);
        coach=new CoachSession(intent.getIntExtra("mode",0),prefs.getInt("seen_"+direction,0),prefs.getInt("matched_"+direction,0));voiceRequested=intent.getBooleanExtra("voice",false);
        Intent permission=intent.getParcelableExtra("data");if(permission==null){stopSelf();return START_NOT_STICKY;}
        try{
            NotificationManager nm=getSystemService(NotificationManager.class);nm.createNotificationChannel(new NotificationChannel(CHANNEL,"绘画观察",NotificationManager.IMPORTANCE_LOW));
            PendingIntent halt=PendingIntent.getService(this,1,new Intent(this,CaptureService.class).setAction("STOP"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            Notification n=new Notification.Builder(this,CHANNEL).setContentTitle("DrawCoach · 本机观察").setContentText("画面仅在设备内处理；点击停止结束捕获").setSmallIcon(android.R.drawable.ic_menu_view).setOngoing(true).addAction(new Notification.Action.Builder(null,"停止",halt).build()).build();
            if(Build.VERSION.SDK_INT>=29)startForeground(1,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);else startForeground(1,n);
            thread=new HandlerThread("DrawCoachCapture");thread.start();worker=new Handler(thread.getLooper());
            projection=getSystemService(MediaProjectionManager.class).getMediaProjection(intent.getIntExtra("code",0),permission);
            if(projection==null)throw new IllegalStateException("projection missing");
            projection.registerCallback(callback,main);windows=getSystemService(WindowManager.class);
            android.util.DisplayMetrics metrics=new android.util.DisplayMetrics();windows.getDefaultDisplay().getRealMetrics(metrics);density=metrics.densityDpi;
            if(Build.VERSION.SDK_INT>=30){android.graphics.Rect b=windows.getMaximumWindowMetrics().getBounds();width=b.width();height=b.height();}else{width=metrics.widthPixels;height=metrics.heightPixels;}
            int[] size=scaled(width,height);width=size[0];height=size[1];reader=makeReader(width,height);
            display=projection.createVirtualDisplay("DrawCoachLocal",width,height,density,DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,reader.getSurface(),null,worker);
            if(display==null)throw new IllegalStateException("virtual display missing");
            createPanel();if(voiceRequested)initVoice();active=true;
        }catch(RuntimeException e){fail("启动失败："+e.getClass().getSimpleName());}
        return START_NOT_STICKY;
    }
    private int[] scaled(int w,int h){float scale=Math.min(1f,720f/Math.max(w,h));return new int[]{Math.max(1,Math.round(w*scale)),Math.max(1,Math.round(h*scale))};}
    private ImageReader makeReader(int w,int h){ImageReader r=ImageReader.newInstance(w,h,PixelFormat.RGBA_8888,2);r.setOnImageAvailableListener(this::onFrame,worker);return r;}
    private void resize(int w,int h){if(w<1||h<1||display==null)return;int[] s=scaled(w,h);if(s[0]==width&&s[1]==height)return;ImageReader old=reader;ImageReader next=makeReader(s[0],s[1]);display.setSurface(null);display.resize(s[0],s[1],density);display.setSurface(next.getSurface());reader=next;width=s[0];height=s[1];old.close();latest=null;reset();say("画面尺寸已变化，请重新准备。",false);}
    private void createPanel(){
        panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(9),dp(6),dp(9),dp(6));GradientDrawable bg=new GradientDrawable();bg.setColor(Color.rgb(24,47,45));bg.setCornerRadius(dp(12));panel.setBackground(bg);
        TextView heading=new TextView(this);heading.setText("DrawCoach  ·  本机观察");heading.setTextColor(Color.WHITE);heading.setTextSize(13);panel.addView(heading);
        feedback=new TextView(this);feedback.setText("打开 Krita，点击准备。\n白底黑笔，只画一条直线。");feedback.setTextSize(13);feedback.setTextColor(Color.WHITE);panel.addView(feedback);
        Spinner modes=new Spinner(this);modes.setBackgroundColor(Color.WHITE);modes.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,CoachSession.MODES));modes.setSelection(coach.mode());modes.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> a){}public void onItemSelected(AdapterView<?> a,View v,int pos,long id){worker.post(()->coach.mode(pos));}});panel.addView(modes);
        answers=new LinearLayout(this);answers.setVisibility(View.GONE);
        String[] choices={"稳定","弯曲","方向"};for(int k=0;k<3;k++){final int guess=k;Button a=new Button(this);a.setText(choices[k]);a.setTextSize(11);a.setOnClickListener(v->worker.post(()->{if(!coach.waiting())return;String text=coach.answer(guess);getSharedPreferences("coach",MODE_PRIVATE).edit().putInt("seen_"+direction,coach.observations()).putInt("matched_"+direction,coach.matches()).apply();main.post(()->answers.setVisibility(View.GONE));say(text+"\n"+coach.recommendation(),true);}));answers.addView(a,new LinearLayout.LayoutParams(0,dp(44),1));}panel.addView(answers);
        LinearLayout row=new LinearLayout(this);Button arm=new Button(this);arm.setText("准备");arm.setTextSize(12);arm.setAllCaps(false);arm.setOnClickListener(v->{if(worker!=null)worker.post(()->{reset();coach.cancel();main.post(()->answers.setVisibility(View.GONE));if(!visible){say("请先打开 Krita。",false);return;}armAt=SystemClock.elapsedRealtime();say("正在读取 Krita 画面…",false);evaluate();});});row.addView(arm,new LinearLayout.LayoutParams(0,dp(44),1));
        Button stop=new Button(this);stop.setText("停止");stop.setTextSize(12);stop.setOnClickListener(v->stopSelf());row.addView(stop,new LinearLayout.LayoutParams(0,dp(44),1));panel.addView(row);
        WindowManager.LayoutParams p=new WindowManager.LayoutParams(dp(280),WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);p.gravity=Gravity.TOP|Gravity.END;p.x=dp(8);p.y=dp(24);heading.setText("DrawCoach · 拖动标题移动");heading.setOnTouchListener(new View.OnTouchListener(){int px,py;float sx,sy;public boolean onTouch(View v,android.view.MotionEvent e){if(e.getAction()==MotionEvent.ACTION_DOWN){px=p.x;py=p.y;sx=e.getRawX();sy=e.getRawY();return true;}if(e.getAction()==MotionEvent.ACTION_MOVE){p.x=px-(int)(e.getRawX()-sx);p.y=Math.max(0,py+(int)(e.getRawY()-sy));windows.updateViewLayout(panel,p);return true;}return true;}});windows.addView(panel,p);
    }
    private void initVoice(){tts=new TextToSpeech(this,status->{if(status!=TextToSpeech.SUCCESS||tts==null)return;try{for(Voice v:tts.getVoices())if(v.getLocale().getLanguage().equals("zh")&&!v.isNetworkConnectionRequired()){voiceReady=tts.setVoice(v)==TextToSpeech.SUCCESS;break;}if(!voiceReady)say("没有可用的离线中文语音，继续使用文字提示。",false);}catch(RuntimeException ignored){}});}
    private void say(String s,boolean speak){main.post(()->{if(closing)return;if(feedback!=null)feedback.setText(s);if(speak&&voiceReady&&tts!=null)tts.speak(s,TextToSpeech.QUEUE_FLUSH,null,"feedback");});}
    private void fail(String s){main.post(()->{Toast.makeText(this,s,Toast.LENGTH_LONG).show();stopSelf();});}
    private void reset(){if(coach!=null)coach.cancel();main.post(()->{if(answers!=null)answers.setVisibility(View.GONE);});base=null;previous=null;ink=0;armed=false;armAt=0;rebaseAt=0;worker.removeCallbacks(tick);}
    private void onFrame(ImageReader source){
        try(Image image=source.acquireLatestImage()){
            if(image==null||source!=reader||!visible||closing)return;
            int w=image.getWidth(),h=image.getHeight();int x0=w/5,y0=h/4,rw=w-2*x0,rh=h-2*y0;if(rw<20||rh<20)return;
            Image.Plane plane=image.getPlanes()[0];ByteBuffer b=plane.getBuffer();int rs=plane.getRowStride(),ps=plane.getPixelStride();if(ps<3)return;int[] frame=new int[rw*rh];
            for(int y=0;y<rh;y++)for(int x=0;x<rw;x++){int at=(y+y0)*rs+(x+x0)*ps;int r=b.get(at)&255,g=b.get(at+1)&255,bl=b.get(at+2)&255;frame[y*rw+x]=(77*r+150*g+29*bl)>>8;}
            latest=frame;latestW=rw;latestH=rh;
            evaluate();
        }catch(RuntimeException e){latest=null;reset();say("无法读取当前画面，请重新准备。",false);}
    }
    private final Runnable tick = () -> {
        try {
            evaluate();
        } catch (RuntimeException e) {
            reset();
            say("分析失败，请重新准备。", false);
        }
    };

    private void schedule(long delay) {
        worker.removeCallbacks(tick);
        worker.postDelayed(tick, delay);
    }

    private void evaluate() {
        if (closing || !visible || (!armed && armAt == 0)) return;
        long now = SystemClock.elapsedRealtime();
        if (!armed) {
            if (latest == null) {
                long remaining = 3000 - (now - armAt);
                if (remaining > 0) {
                    schedule(remaining);
                } else {
                    reset();
                    say("没有收到 Krita 画面。请停止观察，重新授权并选择 Krita。", false);
                }
                return;
            }
            setBaseline(now);
            armed = true;
            armAt = 0;
            say("开始观察。在画面中央画线，停笔后自动分析。", false);
            return;
        }

        if (latest != previous) {
            int movement = latest.length == previous.length
                    ? LineAnalyzer.change(previous, latest) : latest.length;
            int changed = latest.length == base.length
                    ? LineAnalyzer.change(base, latest) : latest.length;
            previous = latest;
            if (rebaseAt != 0 || changed > latest.length * .12) {
                if (rebaseAt == 0 || movement > 3) rebaseAt = now + REBASE_MS;
            } else {
                int nextInk = LineAnalyzer.inkCount(base, latest);
                if ((ink < 35 && nextInk >= 35) || movement > Math.max(3, nextInk * .015)) {
                    lastMovementAt = now;
                }
                ink = nextInk;
            }
        }
        if (rebaseAt != 0) {
            if (now < rebaseAt) schedule(rebaseAt - now);
            else setBaseline(now);
            return;
        }
        if (ink < 35) {
            worker.removeCallbacks(tick);
            return;
        }
        long remaining = QUIET_MS - (now - lastMovementAt);
        if (remaining > 0) {
            schedule(remaining);
            return;
        }
        LineAnalyzer.Result result = LineAnalyzer.analyze(base, latest, latestW, latestH, direction);
        setBaseline(now);
        if (!result.valid) {
            if (!coach.waiting()) say(result.message, false);
            return;
        }
        String message = coach.begin(result, direction);
        main.post(() -> answers.setVisibility(View.VISIBLE));
        say(message, true);
    }

    private void setBaseline(long now) {
        worker.removeCallbacks(tick);
        base = previous = latest;
        lastMovementAt = now;
        rebaseAt = 0;
        ink = 0;
    }
    @Override public void onDestroy(){closing=true;active=false;if(panel!=null&&windows!=null)try{windows.removeView(panel);}catch(RuntimeException ignored){}if(tts!=null){tts.stop();tts.shutdown();}if(worker!=null){worker.removeCallbacksAndMessages(null);worker.post(()->{if(display!=null){display.release();display=null;}if(reader!=null){reader.close();reader=null;}latest=null;reset();thread.quitSafely();});}if(projection!=null){projection.unregisterCallback(callback);projection.stop();}stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
}
