package com.evcarhud.map3d.pure;

import android.location.*;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import android.util.Log;

/** Observes accepted fixes. No position, motion or map matching decisions here. */
final class SatellitePanel extends GnssStatus.Callback {
    final Drive a;
    final TextView badge, details;
    int used=-1, seen=-1, state=-1;
    long satellitesAt, next, lastPulse;
    boolean registered;
    static final String[] message={"Đang xác định vị trí của bạn…","Đã xác định vị trí",
        "Bạn đang ở khu vực tín hiệu GPS yếu. Vui lòng chờ trong giây lát…",
        "Mất tín hiệu GPS. Đang thử kết nối lại…"};
    static final int[] tint={0xff55a4ff,0xff43efb6,0xffffb643,0xffff575c};

    SatellitePanel(Drive a){
        this.a=a;
        badge=new TextView(a);
        a.background(badge,Drive.NAVY,24);
        badge.setElevation(a.dp(22));
        a.place(badge,Gravity.TOP|Gravity.END,a.dp(48),84,0);
        badge.getLayoutParams().height=a.dp(48);
        details=new TextView(a);
        details.setTextSize(14);details.setTextColor(0xffe6f5ff);
        details.setPadding(a.dp(15),a.dp(12),a.dp(15),a.dp(12));
        a.background(details,Drive.NAVY,18);details.setElevation(a.dp(23));
        a.place(details,Gravity.TOP|Gravity.END,a.dp(272),138,0);
        hide();
        badge.setOnClickListener(v->{a.toggle(details);next=0;tick(SystemClock.elapsedRealtime());});
        details.setOnClickListener(v->hide());
        tick(SystemClock.elapsedRealtime());
    }
    void hide(){details.setVisibility(View.GONE);}
    void watch(){
        if(!registered&&a.precise()&&a.gps!=null)try{
            registered=a.gps.registerGnssStatusCallback(this,a.ui);
        }catch(SecurityException|UnsupportedOperationException ignored){}
    }
    void stop(){
        if(registered)a.gps.unregisterGnssStatusCallback(this);
        registered=false;seen=used=-1;
    }
    @Override public void onSatelliteStatusChanged(GnssStatus s){
        seen=s.getSatelliteCount();used=0;
        for(int i=0;i<seen;i++)if(s.usedInFix(i))used++;
        satellitesAt=SystemClock.elapsedRealtime();
    }
    @Override public void onStopped(){seen=used=-1;}
    static int classify(boolean fix,long age,float accuracy,int used){
        if(!fix)return 0;
        if(age>=5000)return 3;
        return age>=2500||accuracy>20||used>=0&&used<4&&accuracy>12?2:1;
    }
    void tick(long now){
        if(now<next)return;
        next=now+250;
        // R15.0: on the waiting screen a stale fix from before a pause counts as searching,
        // matching the curtain text. During guidance it stays "lost" with the last position.
        boolean waiting=a.curtain!=null&&a.curtain.getVisibility()==View.VISIBLE&&!a.fresh();
        boolean fix=a.lastFix!=null&&!waiting,recent=seen>=0&&now-satellitesAt<4000;
        long age=now-a.fixTime;
        int current=classify(fix,age,a.accuracy,recent?used:-1);
        if(current!=state){
            int old=state;state=current;
            a.icon(badge,"satellite",tint[state],26);
            badge.setContentDescription("GPS · "+message[state]);
            if(a.curtain.getVisibility()==View.VISIBLE)a.waitingLabel();
            else if(!a.sim&&(state>=2||old>=2)&&now-lastPulse>2200){
                if(a.effects)a.highlight(badge);
                lastPulse=now;
                badge.announceForAccessibility(message[state]);
            }
            Log.i("EVPure","gpsStatus="+state+" age="+(fix?age:-1)+" accuracy="+a.accuracy+" used="+(recent?used:-1));
            // R17: visible notice on the map (never in simulation, never on the waiting screen).
            if(!a.sim&&a.curtain.getVisibility()!=View.VISIBLE){
                int event=a.nav.gps(old,state,now);
                if(event==2)a.announce("GPS yếu  ·  ±"+Math.round(a.accuracy)+" m  ·  Vị trí có thể lệch",true);
                else if(event==3)a.announce(a.inTunnel()?"Mất GPS trong hầm  ·  Đang dùng vị trí cuối":"Mất GPS  ·  Đang dùng vị trí cuối",true);
                else if(event==1)a.announce("✓  Đã khôi phục GPS",false);
                if(event!=0)Log.i("EVPure","event=gps state="+state);
            }
        }
        if(details.getVisibility()!=View.VISIBLE)return;
        String time=fix?android.text.format.DateFormat.format("HH:mm:ss",System.currentTimeMillis()-age)+" ("+age/1000+" s)":"—";
        String label=message[state]+"\nĐộ chính xác  "+(fix?Math.round(a.accuracy)+" m":"—")+
            "\nCập nhật  "+time+"\nVệ tinh dùng / thấy  "+(recent?used+" / "+seen:"—")+
            "\nNguồn  "+(a.sim?"Mô phỏng HERE · GPS riêng":a.precise()?"Android GPS":"Chưa có quyền");
        if(!android.text.TextUtils.equals(details.getText(),label))details.setText(label);
    }
}
