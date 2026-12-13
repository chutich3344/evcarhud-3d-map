package com.evcarhud.map3d.pure;

import android.app.Instrumentation;
import android.content.Intent;
import android.os.*;
import android.view.MotionEvent;
import android.view.InputDevice;
import android.util.Log;

/** VF7 regression probe. Start with an emulator GPS fix and a recent destination. */
public final class GestureProbe extends Instrumentation {
    Drive app;
    long down;
    boolean ok;
    double beforeRange, beforeBearing, beforeProgress;
    @Override public void onCreate(Bundle args) { super.onCreate(args); start(); }
    void check(boolean pass, String label) {
        Log.i("EVProbe",(pass?"PASS ":"FAIL ")+label);
        if(!pass)ok=false;
    }
    void waitFor(java.util.function.BooleanSupplier condition,String reason) {
        for(int i=0;i<120;i++){
            boolean[] found={false};
            runOnMainSync(()->found[0]=condition.getAsBoolean());
            if(found[0])return;
            SystemClock.sleep(150);
        }
        throw new IllegalStateException(reason);
    }
    void send(int action,int count,double angle,double span) {
        MotionEvent.PointerProperties[] props=new MotionEvent.PointerProperties[count];
        MotionEvent.PointerCoords[] coords=new MotionEvent.PointerCoords[count];
        for(int i=0;i<count;i++){
            props[i]=new MotionEvent.PointerProperties();
            props[i].id=i; props[i].toolType=MotionEvent.TOOL_TYPE_FINGER;
            coords[i]=new MotionEvent.PointerCoords();
            double sign=i==0?-1:1;
            coords[i].x=(float)(app.map.getWidth()*.5+sign*Math.cos(angle)*span);
            coords[i].y=(float)(app.map.getHeight()*.53+sign*Math.sin(angle)*span);
            coords[i].pressure=1;coords[i].size=.1f;
        }
        long t=SystemClock.uptimeMillis();
        MotionEvent event=MotionEvent.obtain(down,t,action,count,props,coords,0,0,1,1,0,0,InputDevice.SOURCE_TOUCHSCREEN,0);
        runOnMainSync(()->app.map.dispatchTouchEvent(event));
        event.recycle();
    }
    void pinchRotate(){
        down=SystemClock.uptimeMillis();
        send(MotionEvent.ACTION_DOWN,1,0,130);
        send(MotionEvent.ACTION_POINTER_DOWN|256,2,0,130);
        for(int i=1;i<=22;i++){
            SystemClock.sleep(24);
            send(MotionEvent.ACTION_MOVE,2,i*.032,130+i*5);
        }
        send(MotionEvent.ACTION_POINTER_UP|256,2,.704,240);
        send(MotionEvent.ACTION_UP,1,.704,240);
    }
    @Override public void onStart(){
        ok=true;
        Bundle summary=new Bundle();
        try{
            app=(Drive)startActivitySync(new Intent(getTargetContext(),Drive.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            waitFor(()->app.ready&&app.fresh(),"GPS or scene");
            runOnMainSync(()->app.saved("Lịch sử",false));
            waitFor(()->app.points!=null,"recent destination");
            SystemClock.sleep(8400);
            runOnMainSync(()->{
                check(!app.follow,"no auto return on preview");
                app.simulate();
            });
            SystemClock.sleep(1800);
            runOnMainSync(()->{
                var state=app.map.getCamera().getState();
                beforeRange=state.distanceToTargetInMeters;
                beforeBearing=state.orientationAtTarget.bearing;
                beforeProgress=app.progress;
            });
            pinchRotate();
            SystemClock.sleep(900);
            runOnMainSync(()->{
                var state=app.map.getCamera().getState();
                check(!app.follow&&!app.rearVisible,"touch suspends camera only");
                check(Math.abs(state.distanceToTargetInMeters-beforeRange)>10,"pinch changed distance");
                check(Math.abs((state.orientationAtTarget.bearing-beforeBearing+540)%360-180)>10,"rotation changed bearing");
                beforeRange=state.distanceToTargetInMeters;
            });
            SystemClock.sleep(6700);
            runOnMainSync(()->{
                check(!app.follow,"no early return");
                check(app.progress>beforeProgress+60&&app.vehicle!=null,"vehicle progressed");
            });
            SystemClock.sleep(2000);
            runOnMainSync(()->{
                check(app.follow&&!app.controller.returning()&&app.rearVisible,"auto follow restored");
                double range=app.map.getCamera().getState().distanceToTargetInMeters;
                check(Math.abs(range-beforeRange)<beforeRange*.15,"preserved scale "+beforeRange+" to "+range);
                app.tilt.performClick();
                check(!app.three&&app.sim&&!app.lines.isEmpty(),"2D keeps route");
                app.rateButton.performClick();
            });
            SystemClock.sleep(900);
            runOnMainSync(()->{
                app.tilt.performClick();
                check(app.three&&app.sim&&app.rate==2&&!app.lines.isEmpty(),"3D keeps 2x");
            });
            pinchRotate();
            runOnMainSync(()->{
                app.followButton.performClick();
                check(app.follow,"manual follow immediate");
                app.rateButton.performClick();
                beforeProgress=app.progress;
            });
            SystemClock.sleep(1200);
            runOnMainSync(()->check(app.follow&&!app.controller.returning()&&app.rate==4&&app.progress-beforeProgress>35,"4x moving after return"));
        }catch(Throwable e){ok=false;summary.putString("failure",e.getClass().getSimpleName());}
        summary.putString("result",ok?"PASS":"FAIL");finish(ok?-1:0,summary);
    }
}