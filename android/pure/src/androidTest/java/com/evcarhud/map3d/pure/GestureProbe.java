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
    boolean comparison;
    void capture(String label) throws Exception {
        // Lock the comparison principal point to the R14.6 baseline. Production FSD is filmed separately.
        runOnMainSync(()->{
            if(!app.sim)return;
            app.principalY=.67;
            app.map.getCamera().setPrincipalPoint(new com.here.sdk.core.Point2D(app.map.getWidth()*.5,app.map.getHeight()*.67));
            app.syncRear();
        });
        SystemClock.sleep(1450);
        runOnMainSync(()->{
            var c=app.map.getCamera().getState();
            Log.i("EVProbe",String.format(java.util.Locale.ROOT,
                "scene=%s lat=%.7f lng=%.7f bearing=%.2f tilt=%.2f range=%.2f panel=%dx%d",
                label,c.targetCoordinates.latitude,c.targetCoordinates.longitude,c.orientationAtTarget.bearing,
                c.orientationAtTarget.tilt,c.distanceToTargetInMeters,app.panel.getWidth(),app.panel.getHeight()));
        });
        var bitmap=getUiAutomation().takeScreenshot();
        try(var file=getTargetContext().openFileOutput("compare-"+label+".png",0)){
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,file);
        }
        bitmap.recycle();
    }
    void freeze(int mode){
        runOnMainSync(()->{
            app.paused=true;app.manualMode=mode;app.highway=mode==2;app.highwayBlend=app.highway?1:0;
            app.progress=Math.min(120,app.total*.35);
            app.pos=app.along(app.progress);
            app.heading=Drive.direction(app.along(app.progress-2),app.along(app.progress+5));
            // Apply a user zoom to hold the comparison range through automatic junction focus.
            app.rememberZoom(app.highway?420:195);app.pitch=74;app.nextSkyCheck=Long.MAX_VALUE;
            app.simButton.setText("▶ Tiếp");
            app.camera();app.nextSkyCheck=Long.MAX_VALUE;
        });
    }
    void compare() throws Exception {
        // Optional R14.8 run with HERE building shadows. Restores the saved preference afterwards.
        if(shadows!=app.scheme.shadows&&!SceneStyle.EMULATOR)runOnMainSync(()->app.shadowButton.performClick());
        runOnMainSync(()->{
            app.heading=221.1;app.targetHeading=221.1;app.zoom=1;app.pitch=74;
            app.camera();app.nextSkyCheck=Long.MAX_VALUE;
        });
        SystemClock.sleep(600);capture("idle");
        runOnMainSync(()->app.saved("Lịch sử",false));
        waitFor(()->app.points!=null,"recent destination");
        capture("routes");
        runOnMainSync(()->app.simulate());
        freeze(1);capture("night");
        freeze(2);capture("highway");
        runOnMainSync(()->app.tilt.performClick());
        capture("2d");
        runOnMainSync(()->{app.tilt.performClick();app.theme.performClick();});
        waitFor(()->!app.loading,"day");
        freeze(1);capture("day");
        freeze(2);capture("day-highway");
        runOnMainSync(()->app.tilt.performClick());
        capture("day-2d");
        runOnMainSync(()->{app.tilt.performClick();app.trafficButton.performClick();});
        freeze(1);capture("traffic");
        runOnMainSync(()->app.trafficButton.performClick());
        runOnMainSync(()->app.theme.performClick());
        waitFor(()->!app.loading,"night");
        freeze(1);
        runOnMainSync(()->{app.paused=false;app.manualMode=0;Log.i("EVProbe","benchmark begin");});
        long cpu=android.os.Process.getElapsedCpuTime(),wall=SystemClock.elapsedRealtime();
        SystemClock.sleep(8500);
        Log.i("EVProbe","cpuMs="+(android.os.Process.getElapsedCpuTime()-cpu)+" wallMs="+(SystemClock.elapsedRealtime()-wall)+" pssKB="+android.os.Debug.getPss());
        Log.i("EVProbe","benchmark end shadows="+app.scheme.shadows);
        if(shadows&&!SceneStyle.EMULATOR)runOnMainSync(()->app.shadowButton.performClick());
    }

    long down;
    boolean ok;
    double beforeRange, beforeBearing, beforeProgress;
    @Override public void onCreate(Bundle args) { super.onCreate(args); comparison=args!=null&&args.containsKey("compare"); shadows=args!=null&&args.containsKey("shadows"); start(); }
    boolean shadows;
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
            if(comparison){compare();summary.putString("result","DONE");finish(-1,summary);return;}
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
