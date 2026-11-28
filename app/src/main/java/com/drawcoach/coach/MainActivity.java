package com.drawcoach.coach;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.*;

public class MainActivity extends Activity {
    private static final int CAPTURE = 100;
    private TextView status;
    private Spinner direction,mode;
    private Switch voice;
    private int dp(float n) { return (int)(n * getResources().getDisplayMetrics().density + .5f); }
    private TextView label(String s, int size) { TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(Color.rgb(29,48,46));t.setPadding(0,dp(8),0,dp(8));return t; }
    private void button(LinearLayout l,String s,View.OnClickListener cb){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setOnClickListener(cb);l.addView(b);}
    @Override public void onCreate(Bundle state){super.onCreate(state);
        ScrollView sc=new ScrollView(this);LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(dp(24),dp(28),dp(24),dp(24));l.setBackgroundColor(Color.rgb(243,247,245));sc.addView(l);setContentView(sc);
        l.addView(label("DrawCoach  /  0.3 实验版",30));l.addView(label("本机观察 · 单笔直线训练",19));
        l.addView(label("在 Krita 中使用白色画布、黑色细笔刷。选定方向后，启动观察，授权指定 Krita 窗口。打开 Krita 后点击悬浮窗「准备」，在画面中心绘制一条直线。停笔约 1 秒后自动给出建议。",16));
        l.addView(label("训练方向",14));direction=new Spinner(this);direction.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"任意直线","水平线","垂直线","45° 斜线"}));l.addView(direction);
        l.addView(label("引导方式（全部开放，可随时切换）",14));mode=new Spinner(this);mode.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,CoachSession.MODES));l.addView(mode);
        voice=new Switch(this);voice.setText("中文语音反馈（需系统中文语音包）");voice.setChecked(false);l.addView(voice);
        button(l,"1 · 授权悬浮窗口",v->startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName()))));
        button(l,"2 · 启动本机观察",v->{if(CaptureService.active){status.setText("已有观察会话，请先停止。");return;}if(!Settings.canDrawOverlays(this)){status.setText("请先授权悬浮窗口。");return;}MediaProjectionManager m=getSystemService(MediaProjectionManager.class);startActivityForResult(m.createScreenCaptureIntent(),CAPTURE);});
        button(l,"停止观察",v->{stopService(new Intent(this,CaptureService.class));status.setText("已请求停止。");});
        status=label("未启动",15);l.addView(status);
        l.addView(label("隐私：没有网络权限、不保存画面。仅在授权会话中计算像素变化。系统语音引擎另行运行，请选用离线语音。仅支持实验性直线练习，不判断人体、透视或自由曲线。",14));
    }
    @Override protected void onResume(){super.onResume();if(status!=null)status.setText(CaptureService.active?"观察会话运行中":(Settings.canDrawOverlays(this)?"悬浮权限已授权，尚未观察":"等待悬浮权限"));}
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req!=CAPTURE)return;if(result!=RESULT_OK||data==null){status.setText("未授权画面捕获。");return;}Intent i=new Intent(this,CaptureService.class).putExtra("code",result).putExtra("data",data).putExtra("direction",direction.getSelectedItemPosition()).putExtra("voice",voice.isChecked()).putExtra("mode",mode.getSelectedItemPosition());try{startForegroundService(i);status.setText("正在启动。请打开 Krita 并点击准备。");}catch(RuntimeException e){status.setText("启动失败："+e.getClass().getSimpleName());}}
}
