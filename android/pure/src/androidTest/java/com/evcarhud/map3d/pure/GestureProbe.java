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
    boolean resilience;
    void resilience() throws Exception {
        Log.i("EVProbe","phase=disconnect");
        waitFor(()->app.offline(),"network down");
        runOnMainSync(()->{
            app.destination=new com.here.sdk.core.GeoCoordinates(10.80001,106.71808);
            app.route(app.lastFix);
            check(app.routeRetry.isShown()&&app.routeCalls==0,"offline offers retry without network request");
        });
        SystemClock.sleep(400);shot("offline");
        Log.i("EVProbe","phase=reconnect");
        waitFor(()->!app.offline(),"network up");
        SystemClock.sleep(2200);
        runOnMainSync(()->{if(app.routes.isEmpty()&&app.routeRetry.isShown())app.routeRetry.performClick();});
        waitFor(()->!app.routes.isEmpty(),"HERE retry");
        runOnMainSync(()->{
            check(app.routeCalls==1&&!app.routeRetry.isShown(),"one retry (automatic on reconnect, or manual) restored preview");
            app.startGps();
        });
        SystemClock.sleep(800);shot("recovered");
        Log.i("EVProbe","phase=warm");
        waitFor(()->app.health.limited&&app.appliedCap==30&&app.offline(),"thermal limit and outage");
        runOnMainSync(()->check(app.drive&&app.follow&&app.fresh()&&!app.lines.isEmpty(),
            "guidance retained offline under thermal pressure"));
        Log.i("EVProbe","phase=cool");
        waitFor(()->!app.offline()&&app.health.thermal==0,"thermal reset");
        runOnMainSync(()->check(app.appliedCap==30,"no immediate bounce to 40"));
        SystemClock.sleep(7000);
        waitFor(()->!app.health.limited,"cooling complete");
        runOnMainSync(()->check(app.appliedCap==(app.eco?30:40)&&app.drive&&app.fresh()&&app.routeCalls==1,
            "original cap restored and route intact"));
    }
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
        // VF7 sometimes stalls its display; never fail a functional check because a screenshot is missing.
        for(int i=0;bitmap==null&&i<3;i++){SystemClock.sleep(2000);bitmap=getUiAutomation().takeScreenshot();}
        if(bitmap==null){Log.w("EVProbe","shot="+label+" unavailable (display stalled)");return;}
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
        // Instrumentation can exit before SharedPreferences.apply() is flushed.
        // Override only the live renderer, leaving disk preferences alone even on a timeout.
        boolean savedEco=app.eco, savedShadows=app.scheme.shadows;
        try{
            runOnMainSync(()->renderOptions(eco,shadows));
            measureScenes();
        }finally{
            runOnMainSync(()->renderOptions(savedEco,savedShadows));
        }
    }
    void renderOptions(boolean useEco,boolean useShadows){
        app.eco=useEco;app.frameRate();
        if(!SceneStyle.EMULATOR)app.scheme.shadows(app.map.getMapScene(),useShadows);
    }
    void measureScenes() throws Exception {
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
        Log.i("EVProbe","benchmark end shadows="+app.scheme.shadows+" eco="+app.eco);
    }

    void shot(String label) throws Exception {
        var bitmap=getUiAutomation().takeScreenshot();
        // VF7 sometimes stalls its display; never fail a functional check because a screenshot is missing.
        for(int i=0;bitmap==null&&i<3;i++){SystemClock.sleep(2000);bitmap=getUiAutomation().takeScreenshot();}
        if(bitmap==null){Log.w("EVProbe","shot="+label+" unavailable (display stalled)");return;}
        try(var file=getTargetContext().openFileOutput("compare-"+label+".png",0)){
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,file);
        }
        bitmap.recycle();
        Log.i("EVProbe","shot="+label);
    }
    /** R14.9 event run: 4x simulation over the HERE route, screenshots of the effects. */
    void events() throws Exception {
        runOnMainSync(()->app.saved("Lịch sử",false));
        waitFor(()->app.points!=null,"recent destination");
        runOnMainSync(()->{app.simulate();app.rateButton.performClick();app.rateButton.performClick();});
        SystemClock.sleep(1500);
        runOnMainSync(()->{
            // TEST INJECTION, simulation only: one congestion zone 260 m ahead to exercise the warning path.
            app.zoneStart=new double[]{app.progress+260};app.zoneJam=new double[]{8.5};
            app.routedAt=SystemClock.elapsedRealtime();app.nav.warnedZone=-1;
            Log.i("EVProbe","injected test congestion zone at "+Math.round(app.progress+260));
        });
        boolean pulsed=false,warned=false,done=false,arrowed=false,approach=false;
        long end=SystemClock.elapsedRealtime()+60000;
        while(SystemClock.elapsedRealtime()<end&&!done){
            boolean[] st=new boolean[5];
            runOnMainSync(()->{st[3]=app.arrow!=null&&app.arrow.getProgress()>.25;st[4]=app.arrow!=null;st[0]=app.pulse!=null;st[1]=app.notice.getVisibility()==android.view.View.VISIBLE&&app.notice.getText().toString().contains("phía trước");st[2]=app.arrived;});
            if(st[0]&&!pulsed){pulsed=true;SystemClock.sleep(350);shot("pulse");
                runOnMainSync(()->Log.i("EVProbe","pulse progress="+(app.pulse==null?-1:app.pulse.getProgress())+" points="+(app.pulse==null?0:app.pulse.getGeometry().vertices.size())));
                SystemClock.sleep(500);shot("pulse2");}
            if(st[1]&&!warned){warned=true;shot("congestion");}
            if(st[4]&&!approach){approach=true;shot("arrow");}
            if(st[3]&&!arrowed){arrowed=true;shot("arrow2");}
            if(st[2]){done=true;SystemClock.sleep(400);shot("arrive");}
            SystemClock.sleep(60);
        }
        check(pulsed,"turn pulse shown");
        check(warned,"congestion warning shown");
        // R18 lane pipeline, simulation only: a SIMULATED source is accepted in simulation.
        runOnMainSync(()->{
            app.arrived=false;app.progress=Math.min(app.total*.2,app.progress);
            // Timestamp the fixture before the HUD samples it, never after its freshness check begins.
            var sample=Lanes.Snapshot.of(4,0b0110,2,Lanes.Origin.SIMULATED,1,SystemClock.elapsedRealtime());
            app.laneSource=()->sample;
        });
        SystemClock.sleep(900);
        boolean[] lane={false,true};
        runOnMainSync(()->lane[0]=app.laneStrip.getVisibility()==android.view.View.VISIBLE);
        if(lane[0])shot("lanes");
        runOnMainSync(()->app.laneSource=Lanes.Source.NONE);
        SystemClock.sleep(900);
        runOnMainSync(()->lane[1]=app.laneStrip.getVisibility()==android.view.View.VISIBLE);
        check(lane[0],"lane strip shows a valid simulated snapshot in simulation");
        check(!lane[1],"lane strip hidden with the shipping source");
        check(arrowed,"manoeuvre arrow filling through the junction");
        check(done,"arrival event");
    }

    /** R20: real HERE route from District 1 across the Saigon river to Thu Thiem (tunnel or bridge on the
     * route as tagged by HERE). Simulation 4x; checks the structure notice. Does not touch saved history. */
    void structures() throws Exception {
        runOnMainSync(()->{String[] d=structureDest.split(",");app.destination=new com.here.sdk.core.GeoCoordinates(Double.parseDouble(d[0]),Double.parseDouble(d[1]));app.route(app.lastFix);});
        waitFor(()->app.points!=null&&!app.routes.isEmpty(),"HERE route to Thu Thiem");
        int[] n={0,0};
        runOnMainSync(()->{n[0]=app.structures.tunnels.size();n[1]=app.structures.bridges.size();
            Log.i("EVProbe","route lengthM="+Math.round(app.total)+" tunnels="+n[0]+" bridges="+n[1]);});
        check(n[0]+n[1]>0,"HERE route attributes contain a tunnel or bridge ("+n[0]+"/"+n[1]+")");
        // A route with a tunnel must announce the tunnel; otherwise a bridge.
        RoadSpans.Kind want=n[0]>0?RoadSpans.Kind.TUNNEL:RoadSpans.Kind.BRIDGE;
        Log.i("EVProbe","structure expected="+want);
        runOnMainSync(()->{app.simulate();app.rateButton.performClick();app.rateButton.performClick();});
        boolean noticed=false,inside=false;
        long end=SystemClock.elapsedRealtime()+150000;
        while(SystemClock.elapsedRealtime()<end&&!(noticed&&inside)){
            boolean[] st=new boolean[3];
            runOnMainSync(()->{String t=app.notice.getText().toString();
                st[0]=app.notice.getVisibility()==android.view.View.VISIBLE&&t.startsWith(want==RoadSpans.Kind.TUNNEL?"Hầm phía trước":"Cầu phía trước");
                st[1]=app.structures.inside(want,app.progress)>=0;
                st[2]=app.arrived;
                if(st[0])Log.i("EVProbe","structure notice: "+t);});
            if(st[0]&&!noticed){noticed=true;shot(want==RoadSpans.Kind.TUNNEL?"tunnel":"structure");}
            if(st[1]&&!inside){inside=true;SystemClock.sleep(300);shot(want==RoadSpans.Kind.TUNNEL?"tunnel-in":"structure-in");}
            if(st[2])break;
            SystemClock.sleep(80);
        }
        check(noticed,"tunnel/bridge notice shown before the structure");
        check(inside,"simulation reached the structure");
        check(!app.sim||!app.notice.getText().toString().contains("GPS có thể mất"),"no GPS hint in simulation");
    }


    /** R27: destination pin lifecycle. Preview, 3D and 2D navigation, high-rate simulation to arrival, cancel. */
    void destination() throws Exception {
        // Same call as tapping a search result: history, pin, HERE route. select() rewrites the saved
        // destination that other probes (compare, reroute) start from: restore it at the end.
        String[] history={null};
        runOnMainSync(()->history[0]=app.getPreferences(0).getString("Lịch sử",null));
        runOnMainSync(()->{String[] d=destTarget.split(",");app.select("Vũ Tông Phan",new com.here.sdk.core.GeoCoordinates(Double.parseDouble(d[0]),Double.parseDouble(d[1])));});
        runOnMainSync(()->check(app.pin!=null,"pin shown as soon as the destination is chosen"));
        waitFor(()->app.points!=null&&!app.routes.isEmpty(),"HERE route to the destination");
        SystemClock.sleep(2500);
        runOnMainSync(()->{
            var end=app.points.get(app.points.size()-1);
            Log.i("EVProbe",String.format(java.util.Locale.US,"route lengthM=%.0f endToPinM=%.1f approach=%s",app.total,Drive.distance(end,app.destination),app.approach!=null));
            check(app.pin!=null&&Drive.distance(app.pin.getCoordinates(),app.destination)<.5,"pin on the destination in preview");
        });
        shot("dest-preview");
        // Overview fitted to the route: the pin must project inside the map view, not under the bottom HUD.
        runOnMainSync(()->{
            var v=app.map.geoToViewCoordinates(app.destination);
            int[] at=new int[2];app.bottom.getLocationOnScreen(at);
            Log.i("EVProbe","pin view="+(v==null?"null":Math.round(v.x)+","+Math.round(v.y))+" bottomTop="+at[1]+" w="+app.map.getWidth()+" h="+app.map.getHeight());
            check(v!=null&&v.x>0&&v.x<app.map.getWidth()&&v.y>0&&v.y<at[1],"pin visible above the route panel in preview");
        });
        runOnMainSync(()->{app.simulate();});
        SystemClock.sleep(2500);
        shot("dest-nav3d");
        runOnMainSync(()->{app.tilt.performClick();check(!app.three&&app.pin!=null,"2D keeps the pin");});
        SystemClock.sleep(1500);
        runOnMainSync(()->{app.rate=16;app.rateButton.setText("16×");});
        long end=SystemClock.elapsedRealtime()+240000;boolean nearShot=false,flat=false;
        while(SystemClock.elapsedRealtime()<end){
            boolean[] st=new boolean[2];
            runOnMainSync(()->{st[0]=app.arrived;st[1]=app.total-app.progress<260;});
            if(st[1]&&!nearShot){
                nearShot=true;runOnMainSync(()->{app.rate=1;app.rateButton.setText("1×");});SystemClock.sleep(1200);shot("dest-near2d");
                runOnMainSync(()->app.tilt.performClick());SystemClock.sleep(1800);shot("dest-near3d");
                runOnMainSync(()->{check(app.three&&app.pin!=null,"3D near destination keeps the pin");
                    var v=app.map.geoToViewCoordinates(app.destination);
                    Log.i("EVProbe","near pin view="+(v==null?"null":Math.round(v.x)+","+Math.round(v.y))+" w="+app.map.getWidth()+" h="+app.map.getHeight());
                    app.rate=4;app.rateButton.setText("4×");});
                flat=true;
            }
            if(st[0])break;
            runOnMainSync(()->hudSample());
            SystemClock.sleep(100);
        }
        Log.i("EVProbe","pin hud samples="+hudSamples+" onScreen="+hudVisible+" underHud="+hudCovered+" where="+hudWhere);
        check(hudVisible==0||hudCovered*10<=hudVisible,"pin under a HUD panel in <=10% of on-screen samples ("+hudCovered+"/"+hudVisible+")");
        boolean[] done={false};
        runOnMainSync(()->{done[0]=app.arrived;Log.i("EVProbe","arrived="+app.arrived+" notice="+app.notice.getText());});
        check(flat,"simulation reached the last 260 m");
        check(done[0],"arrival event at the route end");
        SystemClock.sleep(600);
        shot("dest-arrived");
        runOnMainSync(()->check(app.pin!=null,"pin kept after arrival until cancel"));
        runOnMainSync(()->app.clear());
        SystemClock.sleep(1200);
        runOnMainSync(()->check(app.pin==null&&app.approach==null,"cancel removes pin and approach line"));
        shot("dest-cleared");
        runOnMainSync(()->{var e=app.getPreferences(0).edit();if(history[0]==null)e.remove("Lịch sử");else e.putString("Lịch sử",history[0]);e.commit();});
    }


    /** R30: long HERE route replayed at a fixed rate to the destination. Every junction maneuver must be crossed
     * in order by the replay clock and get its turn alert; the arrival fires and the simulation stops at the end. */
    void replayRun() throws Exception {
        String[] history={null};
        runOnMainSync(()->history[0]=app.getPreferences(0).getString("Lịch sử",null));
        runOnMainSync(()->{String[] d=replayDest.split(",");app.select("Thử dài",new com.here.sdk.core.GeoCoordinates(Double.parseDouble(d[0]),Double.parseDouble(d[1])));});
        waitFor(()->app.points!=null&&!app.routes.isEmpty(),"HERE long route");
        SystemClock.sleep(1500);
        int[] n={0};
        runOnMainSync(()->{n[0]=app.junctions.size();Log.i("EVProbe",String.format(java.util.Locale.US,"replay route lengthM=%.0f junctions=%d rate=%d",app.total,n[0],replayRate));
            app.simulate();app.rate=replayRate;app.rateButton.setText(replayRate+"×");});
        long cpu=android.os.Process.getElapsedCpuTime(),wall=SystemClock.elapsedRealtime();
        long end=SystemClock.elapsedRealtime()+Math.max(60000,(long)(app.total/(50/3.6)/replayRate*1000*2.5));
        boolean[] st=new boolean[2];
        while(SystemClock.elapsedRealtime()<end){
            runOnMainSync(()->{st[0]=app.arrived;st[1]=app.paused;});
            if(st[0]&&st[1])break;
            SystemClock.sleep(200);
        }
        long cpuMs=android.os.Process.getElapsedCpuTime()-cpu,wallMs=SystemClock.elapsedRealtime()-wall;
        Log.i("EVProbe","replay cpuMs="+cpuMs+" wallMs="+wallMs+" pssKB="+android.os.Debug.getPss());
        shot("replay-arrived");
        runOnMainSync(()->{
            var keys=new java.util.ArrayList<>(new java.util.TreeSet<>(app.junctions));
            boolean ordered=true;for(int i=1;i<app.alerted.size();i++)ordered&=app.alerted.get(i)>app.alerted.get(i-1);
            var missed=new java.util.ArrayList<Integer>();for(Integer k:keys)if(!app.alerted.contains(k))missed.add(k);
            Log.i("EVProbe","replay crossed="+app.crossed.size()+"/"+app.replay.events()+" alerted="+app.alerted.size()+"/"+keys.size()+" missed="+missed+" virtualS="+Math.round(app.replay.virtualSeconds()));
            boolean crossOrder=true;for(int i=0;i<app.crossed.size();i++)crossOrder&=app.crossed.get(i)==i;
            check(app.crossed.size()==app.replay.events()&&crossOrder,"replay clock crossed every junction and the arrival in order ("+app.crossed.size()+"/"+app.replay.events()+")");
            check(missed.isEmpty(),replayRate+"x turn alert for every junction maneuver ("+app.alerted.size()+"/"+keys.size()+")");
            check(ordered,"turn alerts in route order");
            check(app.arrived&&app.paused&&app.progress>=app.total,"arrival event and simulation stopped at the destination");
            check(app.pin!=null,"destination pin at arrival");
        });
        runOnMainSync(()->{app.clear();var e=app.getPreferences(0).edit();if(history[0]==null)e.remove("Lịch sử");else e.putString("Lịch sử",history[0]);e.commit();});
    }

    boolean abcRun,offlineRun,viewRun,coldRun;
    /** R34: cold start with GPS provider off and radios off (set by tools/probe.py). The map must open without a fix,
     *  show the last known position with its age, allow pan/zoom/recentre, then preview + replay a route at 16x
     *  from the last known position once the network is back, still without GPS. */
    void cold() throws Exception {
        long t0=SystemClock.elapsedRealtime();
        waitFor(()->app.curtain.getVisibility()!=android.view.View.VISIBLE,"map opened without GPS");
        SystemClock.sleep(1500);
        runOnMainSync(()->{
            Log.i("EVProbe","cold openMs="+(SystemClock.elapsedRealtime()-t0)+" chip="+app.gpsChip.getText()+" net="+app.netChip.getText());
            check(!app.fresh(),"no GPS fix during the test");
            check(app.curtain.getVisibility()!=android.view.View.VISIBLE,"UI not blocked waiting for a fix");
            check(app.gpsChip.isShown()&&app.gpsChip.getText().toString().contains("vị trí cuối")&&(app.gpsChip.getText().toString().contains("trước")||app.gpsChip.getText().toString().contains("vừa xong")),"GPS chip shows the last known position age: "+app.gpsChip.getText());
            check(app.netChip.isShown()&&app.netChip.getText().toString().startsWith("Mất mạng"),"network chip without Internet: "+app.netChip.getText());
            check(app.vehicle==null||app.vehicle.getOpacity()==0,"no car drawn at a stale position");
        });
        shot("cold-open");
        double[] r={0,0};
        runOnMainSync(()->{r[0]=app.map.getCamera().getState().distanceToTargetInMeters;app.scale(.5);});
        SystemClock.sleep(1500);
        runOnMainSync(()->{r[1]=app.map.getCamera().getState().distanceToTargetInMeters;check(Math.abs(r[1]-r[0])>r[0]*.2,"zoom works without GPS ("+Math.round(r[0])+" -> "+Math.round(r[1])+" m)");
            var t=app.map.getCamera().getState().targetCoordinates;
            app.map.getCamera().lookAt(new com.here.sdk.core.GeoCoordinates(t.latitude+.01,t.longitude+.01),new com.here.sdk.mapview.MapMeasure(com.here.sdk.mapview.MapMeasure.Kind.DISTANCE_IN_METERS,1800));});
        SystemClock.sleep(1200);
        runOnMainSync(()->app.followButton.performClick());
        SystemClock.sleep(1500);
        runOnMainSync(()->{
            var t=app.map.getCamera().getState().targetCoordinates;var o=app.origin();
            check(o!=null&&Drive.distance(t,o)<30,"recentre goes back to the last known position ("+(o==null?"none":Math.round(Drive.distance(t,o))+" m")+")");
        });
        shot("cold-recenter");
        radios(true);
        waitFor(()->!app.offline(),"network back");
        SystemClock.sleep(2000);
        runOnMainSync(()->app.saved("Lịch sử",false));
        waitFor(()->app.points!=null&&!app.routes.isEmpty(),"route from the last known position");
        SystemClock.sleep(1500);
        runOnMainSync(()->{
            check(!app.fresh()&&app.routes.size()>0,"HERE route preview without a GPS fix");
            app.go.performClick();
            check(!app.drive,"real guidance still refuses to start without GPS");
        });
        shot("cold-route");
        runOnMainSync(()->{app.simulate();app.rate=16;app.rateButton.setText("16×");});
        SystemClock.sleep(6000);
        runOnMainSync(()->{
            Log.i("EVProbe","cold sim progressM="+Math.round(app.progress)+" total="+Math.round(app.total));
            check(app.sim&&app.progress>50,"16x replay runs without GPS ("+Math.round(app.progress)+" m)");
            check(!app.gpsChip.isShown(),"GPS chip hidden during simulation");
        });
        shot("cold-sim");
        runOnMainSync(()->app.clear());
        SystemClock.sleep(1000);
        runOnMainSync(()->check(app.curtain.getVisibility()!=android.view.View.VISIBLE&&app.gpsChip.isShown(),"cancel keeps the map open, chip back"));
    }
    /** R33: guidance camera at fixed route positions with live sky tuning: pitch, horizon (sky share) and a
     *  screenshot per stop; tools/probe.py counts visible cyan route pixels (buildings hide less = more pixels). */
    void view() throws Exception {
        runOnMainSync(()->app.saved("Lịch sử",false));
        waitFor(()->app.points!=null&&!app.routes.isEmpty(),"recent destination route");
        SystemClock.sleep(1500);
        runOnMainSync(()->app.simulate());
        double[] len={0};runOnMainSync(()->len[0]=app.total);
        int k=0;
        for(double f:new double[]{.2,.5,.8}){
            final double d=len[0]*f;final int n=++k;
            runOnMainSync(()->{if(app.paused)app.simulate();app.replay.seek(d);});
            SystemClock.sleep(1200);
            runOnMainSync(()->{if(!app.paused)app.simulate();});
            SystemClock.sleep(7000);
            runOnMainSync(()->{
                Log.i("EVProbe",String.format(java.util.Locale.US,"view stop=%d progressM=%.0f pitch=%.1f skyPct=%.1f range=%.0f",n,app.progress,app.pitch,app.horizon*100,app.map.getCamera().getState().distanceToTargetInMeters));
                check(app.horizon<=.25+.02,"sky at most 25% at stop "+n+" ("+Math.round(app.horizon*1000)/10.+"%)");
            });
            shot("view-"+n);
        }
        // R33 metric car: drawn width must match a real 1.89 m VF7 (oversize ~1).
        runOnMainSync(()->{app.sizeChoice=Track.CAR_SIZES.length;app.lastScale=-1;app.preferences();app.camera();});
        SystemClock.sleep(2500);
        runOnMainSync(()->{
            String m=app.metric();Log.i("EVProbe","view metricCar"+m);
            java.util.regex.Matcher x=java.util.regex.Pattern.compile("oversize=([0-9.]+)").matcher(m);
            check(x.find()&&Math.abs(Double.parseDouble(x.group(1))-1)<.15,"metric car width = 1.89 m ("+m.trim()+")");
            check(app.sizeButton.getText().toString().contains("theo mét"),"menu label 'Cỡ xe · theo mét'");
        });
        shot("view-metric");
        runOnMainSync(()->{app.sizeChoice=0;app.lastScale=-1;app.preferences();app.camera();});
        runOnMainSync(()->app.clear());
    }
    void radios(boolean on){
        for(String svc:new String[]{"wifi","data"}){
            try{getUiAutomation().executeShellCommand("svc "+svc+(on?" enable":" disable")).close();}catch(Exception e){Log.w("EVProbe","svc "+e);}
        }
    }
    String dialogText(){
        var tv=app.offlineDialog==null?null:(android.widget.TextView)app.offlineDialog.findViewById(android.R.id.message);
        return tv==null?"":tv.getText().toString();
    }
    /** R32: offline map management within HERE Explore limits (cache, cache-only mode, clear on restart, network chip). */
    void offlineMap() throws Exception {
        runOnMainSync(()->{app.setCacheOnly(false);app.menu.performClick();});
        SystemClock.sleep(800);
        runOnMainSync(()->check(app.offlineButton.isShown()&&app.offlineButton.getText().toString().startsWith("Bản đồ offline"),"menu item 'Bản đồ offline'"));
        runOnMainSync(()->app.offlineButton.performClick());
        for(int i=0;i<40&&!dialogText().contains("MB");i++)SystemClock.sleep(250);
        SystemClock.sleep(500);
        shot("offline-panel");
        runOnMainSync(()->{
            String t=dialogText();Log.i("EVProbe","offline panel="+t.replace('\n',' '));
            check(app.offlineDialog.isShowing()&&t.contains("MB"),"panel shows cache size");
            check(t.contains("không có tải vùng")&&t.contains("BLOCKER"),"panel states the Explore blocker (no region download)");
            check(!t.contains("0.0 MB /"),"cache size measured from the real HERE cache folder");
            app.offlineDialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick();
        });
        SystemClock.sleep(1500);
        int[] calls={0};
        runOnMainSync(()->{
            var e=com.here.sdk.core.engine.SDKNativeEngine.getSharedInstance();
            check(app.cacheOnly&&e.isOfflineMode(),"cache-only switches the HERE SDK to offline mode");
            check(app.netChip.isShown()&&app.netChip.getText().toString().startsWith("OFFLINE"),"OFFLINE chip visible: "+app.netChip.getText());
            calls[0]=app.routeCalls;
            app.saved("Lịch sử",false);
        });
        SystemClock.sleep(2000);
        runOnMainSync(()->check(app.routeCalls==calls[0]&&app.routeRetry.isShown()&&app.status.getText().toString().contains("không định tuyến offline"),"no online routing in cache-only mode, retry offered: "+app.status.getText()));
        shot("offline-cacheonly");
        runOnMainSync(()->{app.clear();app.setCacheOnly(false);});
        SystemClock.sleep(1500);
        runOnMainSync(()->{
            var e=com.here.sdk.core.engine.SDKNativeEngine.getSharedInstance();
            check(!app.cacheOnly&&!e.isOfflineMode()&&!app.netChip.isShown(),"online again, chip hidden");
        });
        radios(false);
        waitFor(()->app.offline(),"network down");
        SystemClock.sleep(1200);
        runOnMainSync(()->check(app.netChip.isShown()&&app.netChip.getText().toString().startsWith("Mất mạng"),"network-loss chip: "+app.netChip.getText()));
        shot("offline-network");
        radios(true);
        waitFor(()->!app.offline(),"network up");
        SystemClock.sleep(1500);
        runOnMainSync(()->check(!app.netChip.isShown(),"chip hidden after reconnect"));
        // Clear is applied at the next start (the HERE engine holds the cache while running).
        runOnMainSync(()->{app.offlineButton.performClick();});
        SystemClock.sleep(1500);
        runOnMainSync(()->app.offlineDialog.getButton(android.content.DialogInterface.BUTTON_NEUTRAL).performClick());
        SystemClock.sleep(1000); // AlertDialog delivers button clicks through a Handler message
        runOnMainSync(()->check(app.getPreferences(0).getBoolean("clearCache",false),"clear requested for the next start"));
    }

    /** R31: A/B/C comparison from the main menu. Real button clicks: menu, "So sánh 3D", A, B, C, back. */
    void abc() throws Exception {
        runOnMainSync(()->app.saved("Lịch sử",false));
        waitFor(()->app.points!=null&&!app.routes.isEmpty(),"recent destination route");
        SystemClock.sleep(2500);
        shot("abc-drive-route");
        runOnMainSync(()->app.menu.performClick());
        SystemClock.sleep(1200);
        runOnMainSync(()->{
            int[] at=new int[2];app.labButton.getLocationOnScreen(at);
            check(app.labButton.getVisibility()==android.view.View.VISIBLE&&"So sánh 3D · A/B/C".contentEquals(app.labButton.getText()),"menu item 'So sánh 3D · A/B/C'");
            check(at[1]+app.labButton.getHeight()<=app.root.getHeight()&&at[1]>=0,"menu item inside the screen (y="+at[1]+")");
        });
        shot("abc-menu");
        var monitor=addMonitor(Lab3D.class.getName(),null,false);
        double[] driveLen={0};
        runOnMainSync(()->{driveLen[0]=app.total;app.labButton.performClick();});
        Lab3D lab=(Lab3D)waitForMonitorWithTimeout(monitor,30000);
        check(lab!=null,"Lab opened from the menu");
        if(lab==null)return;
        for(int i=0;i<120;i++){boolean[] r={false};runOnMainSync(()->r[0]=lab.clock!=null);if(r[0])break;SystemClock.sleep(500);}
        runOnMainSync(()->{
            check(lab.clock!=null,"Lab has the HERE route");
            if(lab.clock==null)return;
            Log.i("EVProbe",String.format(java.util.Locale.US,"abc driveLengthM=%.0f labLengthM=%.0f",driveLen[0],lab.total));
            check(Math.abs(lab.total-driveLen[0])<=Math.max(30,driveLen[0]*.02),"Lab uses the Drive route ("+Math.round(driveLen[0])+" / "+Math.round(lab.total)+" m)");
            check(lab.fromDrive&&lab.back.getText().toString().contains("Lái xe"),"back button '← Lái xe'");
            for(int i=0;i<3;i++)check(lab.modeButtons[i].getText().toString().equals(Lab3D.NAMES[i])&&lab.modeButtons[i].getLayout()!=null&&lab.modeButtons[i].getLayout().getEllipsisCount(0)==0,"mode name fully visible: "+Lab3D.NAMES[i]);
            lab.clock.paused=true;lab.refresh();
        });
        SystemClock.sleep(1500);
        double[] progress=new double[3];
        for(int m=0;m<3;m++){
            final int k=m;
            runOnMainSync(()->lab.modeButtons[k].performClick());
            SystemClock.sleep(7000);
            shot("abc-"+(char)('A'+m));
            runOnMainSync(()->{
                char c=(char)('A'+k);
                check(lab.mode==c&&lab.title.getText().toString().contains(Lab3D.NAMES[k]),"title names "+Lab3D.NAMES[k]+": "+lab.title.getText());
                boolean demo=lab.demo.getVisibility()==android.view.View.VISIBLE&&lab.demo.getText().toString().contains("KHÔNG phải dữ liệu thật");
                check(demo==(c=='C'),"DEMO warning only in C (mode "+c+" demo="+demo+")");
                progress[k]=lab.clock.progress();
                Log.i("EVProbe","abc mode="+c+" progressM="+Math.round(progress[k])+" filamentRendered="+lab.rendered);
                if(c!='A')check(lab.rendered,"Filament layer drawn in "+c);
            });
        }
        check(progress[0]==progress[1]&&progress[1]==progress[2],"same replay position in A/B/C ("+Math.round(progress[0])+" m)");
        runOnMainSync(()->lab.back.performClick());
        for(int i=0;i<40;i++){boolean[] r={false};runOnMainSync(()->r[0]=lab.isDestroyed()&&app.resumed);if(r[0])break;SystemClock.sleep(250);}
        SystemClock.sleep(2500);
        runOnMainSync(()->{
            check(lab.isDestroyed(),"back closes the Lab");
            // Window focus can be taken by a system dialog (VF7 launcher ANR): log it, judge on the activity state.
            Log.i("EVProbe","abc back driveFocus="+app.hasWindowFocus());
            check(app.resumed&&!app.isFinishing(),"Drive is back in front (resumed)");
            check(app.points!=null&&!app.routes.isEmpty()&&Math.abs(app.total-driveLen[0])<1,"Drive route preview kept");
        });
        shot("abc-back");
    }

    int hudSamples,hudVisible,hudCovered;String hudWhere="";
    /** Pin anchor (ground point) and head (about 50 dp above on screen) against visible HUD panels. */
    void hudSample(){
        hudSamples++;
        var v=app.map.geoToViewCoordinates(app.destination);
        if(v==null||v.x<0||v.y<0||v.x>app.map.getWidth()||v.y>app.map.getHeight())return;
        hudVisible++;
        float head=(float)(v.y-app.getResources().getDisplayMetrics().density*50);
        for(android.view.View h:new android.view.View[]{app.guidance,app.bottom,app.gauges,app.notice}){
            if(h==null||h.getVisibility()!=android.view.View.VISIBLE||h.getAlpha()<.1f)continue;
            int[] at=new int[2];h.getLocationOnScreen(at);
            boolean in=v.x>=at[0]&&v.x<=at[0]+h.getWidth()&&head>=at[1]&&head<=at[1]+h.getHeight();
            if(in){hudCovered++;if(!hudWhere.contains(h.getClass().getSimpleName()+"@"))hudWhere+=h.getClass().getSimpleName()+"@"+at[1]+" ";return;}
        }
    }
    /** R23: real HERE route from the current (test) GPS fix to Pearl Plaza's HERE access point. Checks the
     * route cards explain each route (main road, alleys) and that the off-graph notice matches expectSnap. */
    void routing() throws Exception {
        String[] p=expectedOrigin==null?null:expectedOrigin.split(",");
        var origin=p==null?null:new com.here.sdk.core.GeoCoordinates(Double.parseDouble(p[0]),Double.parseDouble(p[1]));
        if(origin!=null)waitFor(()->app.fresh()&&Drive.distance(app.lastFix,origin)<1,"requested mock origin");
        runOnMainSync(()->{String[] d=routingDest.split(",");app.destination=new com.here.sdk.core.GeoCoordinates(Double.parseDouble(d[0]),Double.parseDouble(d[1]));app.route(app.lastFix);});
        waitFor(()->app.points!=null&&!app.routes.isEmpty(),"HERE route to Pearl Plaza");
        SystemClock.sleep(1500);
        String[] cards={"",""};boolean[] seen={false};
        runOnMainSync(()->{
            for(int i=0;i<app.choices.getChildCount();i++)cards[0]+=((android.widget.TextView)app.choices.getChildAt(i)).getText().toString().replace('\n',' ')+" | ";
            cards[1]=app.notice.getText().toString();
            seen[0]=app.notice.getVisibility()==android.view.View.VISIBLE&&cards[1].contains("chưa có trong dữ liệu HERE");
            Log.i("EVProbe","routes="+app.routes.size()+" cards: "+cards[0]);
            var source=app.routes.get(app.selected).getGeometry().vertices;
            var dep=app.routes.get(app.selected).getSections().get(0).getDeparturePlace();
            if(origin!=null){
                check(dep.originalCoordinates!=null&&Drive.distance(dep.originalCoordinates,origin)<1,"requested departure used by HERE");
            }
            check(Drive.audit(app.routes.get(app.selected)).snapped()==expectSnap,"origin snap independent of current banner");
            var drawn=app.lines.get(app.selected).getGeometry().vertices;
            double error=0;
            if(drawn.size()!=source.size()||app.cumulative.length!=source.size())error=Double.POSITIVE_INFINITY;
            else for(int i=0;i<source.size();i++){
                error=Math.max(error,Drive.distance(source.get(i),drawn.get(i)));
                error=Math.max(error,Drive.distance(source.get(i),app.along(app.cumulative[i])));
            }
            check(error<.01,"HERE vertices vs polyline and progress n="+source.size()+" maxM="+error);
            Log.i("EVProbe","notice visible="+(app.notice.getVisibility()==android.view.View.VISIBLE)+" text="+cards[1]);
        });
        shot(expectSnap?"route-offgraph":"route-ongraph");
        check(cards[0].contains(" km")&&cards[0].contains("qua "),"route cards show length and main road");
        check(seen[0]==expectSnap,expectSnap?"off-graph origin notice shown":"no off-graph notice on a HERE road");
        check(app.routes.size()>=1,"HERE route kept (not forced)");
    }

    /** R18 soak: 4x simulation looped over the HERE route for soakMinutes, day/night every lap.
     * Logs PSS, Java heap, threads and CPU every 30 s; the host reads FPS from the app's own log. */
    void soak() throws Exception {
        runOnMainSync(()->app.saved("Lịch sử",false));
        waitFor(()->app.points!=null,"recent destination");
        runOnMainSync(()->{app.simulate();app.rateButton.performClick();app.rateButton.performClick();});
        long start=SystemClock.elapsedRealtime(),end=start+(long)(soakMinutes*60000),next=start;
        long cpu0=android.os.Process.getElapsedCpuTime();
        int laps=0;long firstPss=-1,maxPss=0,lastPss=0;
        while(SystemClock.elapsedRealtime()<end){
            int[] lap={0};
            runOnMainSync(()->{
                if(app.progress>=app.total){
                    // New lap: restart from the origin and switch the theme to exercise scene reloads.
                    app.simulate();if(app.paused)app.simulate();
                    app.theme.performClick();lap[0]=1;
                }
            });
            laps+=lap[0];
            long now=SystemClock.elapsedRealtime();
            if(now>=next){
                Runtime rt=Runtime.getRuntime();
                long pss=android.os.Debug.getPss();
                if(firstPss<0&&now-start>60000)firstPss=pss;
                maxPss=Math.max(maxPss,pss);lastPss=pss;
                Log.i("EVProbe",String.format(java.util.Locale.ROOT,"soak t=%d laps=%d pssKB=%d heapKB=%d threads=%d cpuMs=%d",
                    (now-start)/1000,laps,pss,(rt.totalMemory()-rt.freeMemory())/1024,Thread.activeCount(),android.os.Process.getElapsedCpuTime()-cpu0));
                next=now+30000;
            }
            SystemClock.sleep(500);
        }
        check(laps>=1,"soak completed "+laps+" laps");
        // Growth after the first minute (caches warm up) must stay bounded.
        check(firstPss<0||lastPss-firstPss<60*1024,"PSS growth "+(lastPss-firstPss)/1024+" MB (max "+maxPss/1024+" MB)");
    }

    /** R14.9 GPS deviation run. Host feeds off-route fixes (tools/probe.py reroute). */
    void rerouteRun() throws Exception {
        runOnMainSync(()->app.saved("Lịch sử",false));
        waitFor(()->app.points!=null,"recent destination");
        runOnMainSync(()->app.startGps());
        boolean[] st=new boolean[2];
        runOnMainSync(()->{st[0]=app.drive;st[1]=app.onRoute;});
        check(st[0]&&st[1],"GPS guidance starts on route");
        boolean seen=false,done=false;
        int[] calls={0};
        runOnMainSync(()->calls[0]=app.routeCalls);
        long end=SystemClock.elapsedRealtime()+45000;
        while(SystemClock.elapsedRealtime()<end&&!done){
            // A fast HERE answer can start and finish between two samples: a new route call also counts.
            runOnMainSync(()->{st[0]=app.routing||app.routeCalls>calls[0];calls[0]=Math.max(calls[0],app.routing?app.routeCalls-1:app.routeCalls);st[1]=app.notice.getVisibility()==android.view.View.VISIBLE;});
            if(st[0]&&!seen){seen=true;SystemClock.sleep(200);shot("reroute");}
            if(seen&&!st[0])done=true;
            SystemClock.sleep(80);
        }
        runOnMainSync(()->Log.i("EVProbe","pin after reroute="+(app.pin!=null)));
        check(seen,"deviation triggers HERE reroute");
        check(done,"reroute response received");
        SystemClock.sleep(1800);shot("rerouted");
        runOnMainSync(()->{st[0]=app.drive&&!app.lines.isEmpty();st[1]=app.reroutePulse==null;});
        check(st[0],"guidance keeps a route");
        check(st[1],"reroute animation stopped");
        runOnMainSync(()->check(app.pin!=null&&app.destination!=null&&Drive.distance(app.pin.getCoordinates(),app.destination)<.5,"destination pin kept through reroute"));
    }

    long down;
    boolean ok;
    double beforeRange, beforeBearing, beforeProgress;
    @Override public void onCreate(Bundle args) { super.onCreate(args); resilience=args!=null&&args.containsKey("resilience"); expectedOrigin=args==null?null:args.getString("origin"); comparison=args!=null&&args.containsKey("compare"); shadows=args!=null&&args.containsKey("shadows"); eco=args!=null&&args.containsKey("eco"); eventRun=args!=null&&args.containsKey("events"); rerouteMode=args!=null&&args.containsKey("reroute"); structureRun=args!=null&&args.containsKey("structures"); if(structureRun&&args.getString("structures").contains(","))structureDest=args.getString("structures"); replayMode=args!=null&&args.containsKey("replay");if(replayMode)replayRate=Integer.parseInt(args.getString("replay"));if(args!=null&&args.getString("replaydest")!=null)replayDest=args.getString("replaydest");destRun=args!=null&&args.containsKey("dest");if(destRun&&args.getString("dest").contains(","))destTarget=args.getString("dest");routingRun=args!=null&&args.containsKey("routing");if(routingRun&&args.getString("routing").contains(","))routingDest=args.getString("routing");expectSnap=args!=null&&"yes".equals(args.getString("snap"));abcRun=args!=null&&args.containsKey("abc");offlineRun=args!=null&&args.containsKey("offline");viewRun=args!=null&&args.containsKey("view");coldRun=args!=null&&args.containsKey("cold");soakMinutes=args!=null&&args.containsKey("soak")?Double.parseDouble(args.getString("soak")):0; start(); }
    double soakMinutes;
    boolean rerouteMode;
    String expectedOrigin;
    boolean eventRun;
    boolean shadows, eco, structureRun;
    String structureDest="10.7745,106.7255";
    boolean routingRun,expectSnap;
    String routingDest="10.80001,106.71808";
    boolean destRun,replayMode;
    String replayDest="10.8490,106.7720";int replayRate=16;
    String destTarget="10.7983,106.74416";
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
            if(coldRun){waitFor(()->app.ready,"scene without GPS");try{cold();}finally{radios(true);}summary.putString("result",ok?"PASS":"FAIL");finish(ok?-1:0,summary);return;}
            waitFor(()->app.ready&&app.fresh(),"GPS or scene");
            if(resilience){resilience();summary.putString("result",ok?"PASS":"FAIL");finish(ok?-1:0,summary);return;}
            if(comparison){compare();summary.putString("result","DONE");finish(-1,summary);return;}
            if(rerouteMode){rerouteRun();summary.putString("result",ok?"PASS":"FAIL");finish(ok?-1:0,summary);return;}
            if(soakMinutes>0){soak();summary.putString("result",ok?"PASS":"FAIL");finish(ok?-1:0,summary);return;}
            if(replayMode){replayRun();summary.putString("result",ok?"PASS":"FAIL");finish(ok?-1:0,summary);return;}
            if(destRun){destination();summary.putString("result",ok?"PASS":"FAIL");finish(ok?-1:0,summary);return;}
            if(routingRun){routing();summary.putString("result",ok?"PASS":"FAIL");finish(ok?-1:0,summary);return;}
            if(structureRun){structures();summary.putString("result",ok?"PASS":"FAIL");finish(ok?-1:0,summary);return;}
            if(offlineRun){try{offlineMap();}finally{radios(true);runOnMainSync(()->app.setCacheOnly(false));}summary.putString("result",ok?"PASS":"FAIL");finish(ok?-1:0,summary);return;}
            if(viewRun){view();summary.putString("result",ok?"PASS":"FAIL");finish(ok?-1:0,summary);return;}
            if(abcRun){abc();summary.putString("result",ok?"PASS":"FAIL");finish(ok?-1:0,summary);return;}
            if(eventRun){events();summary.putString("result",ok?"PASS":"FAIL");finish(ok?-1:0,summary);return;}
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
        }catch(Throwable e){ok=false;Log.e("EVProbe","probe failed",e);summary.putString("failure",e.getClass().getSimpleName());}
        summary.putString("result",ok?"PASS":"FAIL");finish(ok?-1:0,summary);
    }
}
