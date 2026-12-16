package com.evcarhud.map3d.pure;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.util.Log;
import android.view.*;
import android.view.View;
import android.widget.*;
import com.google.android.filament.*;
import com.google.android.filament.android.UiHelper;
import com.google.android.filament.gltfio.*;
import com.here.sdk.core.GeoCoordinates;
import com.here.sdk.core.GeoOrientationUpdate;
import com.here.sdk.core.Point2D;
import com.here.sdk.core.engine.*;
import com.here.sdk.mapview.*;
import com.here.sdk.routing.*;
import java.io.*;
import java.nio.*;
import java.util.*;

/**
 * R27 3D Lab (prototype, separate launcher entry, never opened by the driving app).
 * One HERE route (pilot Nguyen Huu Canh -> Vu Tong Phan), one replay clock, one HERE camera; three renderings:
 *  A  HERE native only: HERE route polyline + HERE 3D marker (baseline, nothing added).
 *  B  HERE map/routing/camera + Filament PBR layer: route band built from the HERE route centreline
 *     (band width is a display choice, NOT road width) and the metric PBR SUV (touring.glb, 1:1 metres).
 *  C  B + SYNTHETIC lane lines (fixed 3.5 m lanes, demo only, clearly labelled). No LANE AI recording
 *     exists in this repo, so nothing is claimed as observed or live.
 * Filament sits in a translucent media-overlay SurfaceView above HERE. HERE exposes no depth buffer, so Filament
 * geometry is never hidden by HERE buildings: this is the main limitation the Lab measures.
 * The Filament camera is rebuilt from the HERE camera every frame (CameraSync); the error against
 * MapView.geoToViewCoordinates is logged ("EVLab sync") and shown on screen.
 */
public final class Lab3D extends Activity implements Choreographer.FrameCallback {
    static final String TAG="EVLab";
    static boolean filamentLoaded;
    /** R31: route handed over by Drive.openLab(); consumed once. */
    static Route shared;
    static final int CYAN=0xff22d3ee,NAVY=0xee0b1626;
    MapView map;
    boolean ready, day=true, follow=true, rendered;
    char mode='B';
    long followAt, lastNanos, statAt;
    // Route
    List<GeoCoordinates> pts;double[] cum;double total;
    CameraSync sync;double[] lx,lz;
    ReplayClock clock;String[] eventText;int[] eventIndex;
    double heading=Double.NaN;
    RoadSpans structures=new RoadSpans();
    final List<double[]> jams=new ArrayList<>();
    // Created after the HERE SDK is initialised (GeoCoordinates is native).
    GeoCoordinates from,to;
    MapPolyline hereLine;MapMarker3D hereCar,pin;
    // Filament
    Engine engine;Renderer renderer;Scene scene;com.google.android.filament.View view;Camera camera;
    SwapChain swapChain;UiHelper ui;SurfaceView texture;
    AssetLoader loader;ResourceLoader resources;FilamentAsset car,road,lanes;
    int sun;IndirectLight ibl;boolean shadows=true;
    /** VF7 workaround (intent extra "sync"): Filament's frame skipper waited forever on GPU fences under gfxstream. */
    boolean waitGpu;double lastSig=Double.NaN;
    // Stats
    int frames,filFrames,syncSamples,skipped;double filNs,syncMax,syncSum,lastSyncMax=Double.NaN,sky;long cpuAt;
    double tilt=62,range=115;
    // UI
    TextView back,title,hint,info,banner,demo,rateButton,playButton,followButton,rangeButton,trafficButton;
    boolean traffic, fromDrive;
    String routeName="Nguyễn Hữu Cảnh → Vũ Tông Phan";
    /** R31: mode names shown on the buttons, the title and in logs. */
    static final String[] NAMES={"A · HERE native","B · HERE + Filament","C · Lane DEMO"};
    TextView[] modeButtons=new TextView[3];
    LinearLayout bar;

    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        day=!getIntent().hasExtra("night");traffic=getIntent().hasExtra("traffic");
        String rangeExtra=getIntent().getStringExtra("range");if(rangeExtra!=null)range=Double.parseDouble(rangeExtra);
        String m=getIntent().getStringExtra("mode");if(m!=null&&m.length()==1&&"ABC".contains(m))mode=m.charAt(0);
        fromDrive=getIntent().hasExtra("fromDrive");
        String rn=getIntent().getStringExtra("routeName");if(rn!=null&&!rn.isEmpty())routeName=rn;
        if(!filamentLoaded){Filament.init();Gltfio.init();filamentLoaded=true;}
        if(SDKNativeEngine.getSharedInstance()==null){
            try{SDKNativeEngine.makeSharedInstance(this,new SDKOptions(AuthenticationMode.withKeySecret(BuildConfig.HERE_ACCESS_KEY_ID,BuildConfig.HERE_ACCESS_KEY_SECRET)));}
            catch(Exception e){throw new RuntimeException(e);}
        }
        from=extra("from",new GeoCoordinates(10.7880,106.7150));to=extra("to",new GeoCoordinates(10.7983,106.74416));
        FrameLayout root=new FrameLayout(this);setContentView(root);
        map=new MapView(this);map.onCreate(state);root.addView(map);
        texture=new SurfaceView(this);root.addView(texture);
        buildUi(root);
        setupFilament();
        load();
        map.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->principal());
        Log.i(TAG,"open mode="+mode);
    }
    /** Same route, same replay position: lets A/B/C be compared without recomputing the HERE route. */
    @Override protected void onNewIntent(android.content.Intent intent){
        super.onNewIntent(intent);
        String m=intent.getStringExtra("mode");
        if(clock!=null){
            String seek=intent.getStringExtra("seek");if(seek!=null){clock.seek(Double.parseDouble(seek));heading=Double.NaN;}
            if(intent.hasExtra("paused"))clock.paused=true;
            if(intent.hasExtra("play"))clock.paused=false;
            String rate=intent.getStringExtra("rate");if(rate!=null)clock.rate(Integer.parseInt(rate));
        }
        if(m!=null&&m.length()==1&&"ABC".contains(m))setMode(m.charAt(0));
        follow=true;refresh();
        Log.i(TAG,"intent mode="+mode+" progressM="+(clock==null?0:Math.round(clock.progress())));
    }
    GeoCoordinates extra(String key,GeoCoordinates fallback){
        String s=getIntent().getStringExtra(key);if(s==null)return fallback;
        String[] p=s.split(",");return new GeoCoordinates(Double.parseDouble(p[0]),Double.parseDouble(p[1]));
    }
    void principal(){if(map.getWidth()>0)map.getCamera().setPrincipalPoint(new Point2D(map.getWidth()*.5,map.getHeight()*.70));}
    void load(){
        ready=false;
        map.getMapScene().loadScene(day?MapScheme.NORMAL_DAY:MapScheme.NORMAL_NIGHT,e->{
            if(e!=null){info.setText("Lỗi tải bản đồ HERE");return;}
            features();
            ready=true;principal();lights();
            if(pts==null){
                // R31: the exact HERE Route selected in Drive (same process), so A/B/C show the same route.
                Route r=shared;shared=null;
                if(r!=null&&getIntent().hasExtra("sharedRoute")){
                    try{useRoute(r);Log.i(TAG,"route source=drive");}catch(Exception ex){Log.w(TAG,"shared route failed",ex);route();}
                }else route();
            }
            Choreographer.getInstance().removeFrameCallback(this);Choreographer.getInstance().postFrameCallback(this);
        });
    }
    void features(){
        Map<String,String> f=new HashMap<>();
        f.put(MapFeatures.EXTRUDED_BUILDINGS,MapFeatureModes.EXTRUDED_BUILDINGS_ALL);
        if(traffic)f.put(MapFeatures.TRAFFIC_FLOW,MapFeatureModes.TRAFFIC_FLOW_WITH_FREE_FLOW);
        else map.getMapScene().disableFeatures(Collections.singletonList(MapFeatures.TRAFFIC_FLOW));
        map.getMapScene().enableFeatures(f);
    }
    // ---------------- UI ----------------
    int dp(double v){return (int)Math.round(v*getResources().getDisplayMetrics().density);}
    void bg(View v,int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));v.setBackground(d);}
    TextView button(ViewGroup parent,String text,Runnable action){
        TextView b=new TextView(this);b.setText(text);b.setTextColor(Color.WHITE);b.setTextSize(15);b.setGravity(Gravity.CENTER);
        b.setSingleLine(true);b.setPadding(dp(14),dp(8),dp(14),dp(8));bg(b,0xff1d2d44,14);b.setOnClickListener(v->action.run());
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,dp(44));lp.setMargins(dp(4),0,dp(4),0);
        parent.addView(b,lp);return b;
    }
    void buildUi(FrameLayout root){
        LinearLayout top=new LinearLayout(this);top.setOrientation(LinearLayout.VERTICAL);top.setPadding(dp(14),dp(10),dp(14),dp(10));bg(top,NAVY,16);
        title=new TextView(this);title.setTextColor(CYAN);title.setTextSize(16);top.addView(title);
        hint=new TextView(this);hint.setTextColor(0xffe2e8f0);hint.setTextSize(12);top.addView(hint);
        info=new TextView(this);info.setTextColor(0xffc3d3e5);info.setTextSize(12);info.setText("Đang tính tuyến HERE…");top.addView(info);
        FrameLayout.LayoutParams tl=new FrameLayout.LayoutParams(dp(420),ViewGroup.LayoutParams.WRAP_CONTENT,Gravity.TOP|Gravity.START);tl.setMargins(dp(12),dp(12),0,0);
        root.addView(top,tl);
        banner=new TextView(this);banner.setTextColor(Color.WHITE);banner.setTextSize(17);banner.setPadding(dp(16),dp(10),dp(16),dp(10));bg(banner,0xff0b5470,16);banner.setVisibility(View.GONE);
        FrameLayout.LayoutParams bl=new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT,Gravity.TOP|Gravity.CENTER_HORIZONTAL);bl.topMargin=dp(96);
        root.addView(banner,bl);
        demo=new TextView(this);demo.setTextColor(Color.WHITE);demo.setTextSize(13);demo.setPadding(dp(12),dp(6),dp(12),dp(6));bg(demo,0xffb4321e,10);
        demo.setText("DEMO · C là làn tổng hợp 3,5 m, KHÔNG phải dữ liệu thật\nChỉ mô phỏng, không dùng để dẫn đường");
        FrameLayout.LayoutParams dl=new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT,Gravity.TOP|Gravity.END);dl.setMargins(0,dp(12),dp(12),0);
        root.addView(demo,dl);
        bar=new LinearLayout(this);bar.setOrientation(LinearLayout.VERTICAL);bar.setGravity(Gravity.CENTER_HORIZONTAL);bar.setPadding(dp(8),dp(6),dp(8),dp(6));bg(bar,NAVY,18);
        // R31: two rows so the three mode names stay readable on a phone in landscape.
        LinearLayout modesRow=new LinearLayout(this),controls=new LinearLayout(this);
        modesRow.setGravity(Gravity.CENTER);controls.setGravity(Gravity.CENTER);
        bar.addView(modesRow,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT));LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT);cp.topMargin=dp(6);bar.addView(controls,cp);
        // R31: Back to the driving app (or out of the Lab when opened from its own launcher icon).
        back=button(modesRow,fromDrive?"← Lái xe":"← Thoát",()->{Log.i(TAG,"back fromDrive="+fromDrive);finish();});
        back.setContentDescription("Quay lại");bg(back,0xff334155,14);
        for(int i=0;i<3;i++){final char c=(char)('A'+i);modeButtons[i]=button(modesRow,NAMES[i],()->setMode(c));modeButtons[i].getLayoutParams().width=dp(196);}
        back.getLayoutParams().width=dp(112);
        playButton=button(controls,"⏸",()->{if(clock==null)return;if(clock.arrived()){clock.seek(0);clock.arrived=false;}clock.paused=!clock.paused;refresh();});
        rateButton=button(controls,"1×",()->{if(clock!=null){clock.nextRate();refresh();}});
        button(controls,"Ngày/Đêm",()->{day=!day;load();});
        rangeButton=button(controls,"115 m",()->{range=range<100?115:range<150?180:70;follow=true;refresh();});
        trafficButton=button(controls,"Giao thông",()->{traffic=!traffic;features();refresh();});
        followButton=button(controls,"Về xe",()->{follow=true;refresh();});
        FrameLayout.LayoutParams bp=new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);bp.bottomMargin=dp(14);
        root.addView(bar,bp);
        refresh();
    }
    void refresh(){
        for(int i=0;i<3;i++){boolean on=mode=='A'+i;bg(modeButtons[i],on?0xff0e7490:0xff1d2d44,14);modeButtons[i].setTextColor(on?Color.WHITE:0xffc3d3e5);}
        title.setText("So sánh 3D · "+NAMES[mode-'A']+" · MÔ PHỎNG");
        hint.setText(mode=='A'?"HERE gốc, không thêm lớp nào":mode=='B'?"HERE + lớp Filament: dải tuyến 3 m, xe PBR theo mét":"B + làn tổng hợp 3,5 m (dữ liệu giả, chỉ minh họa)");
        demo.setVisibility(mode=='C'?View.VISIBLE:View.GONE);
        if(clock!=null){rateButton.setText(clock.rate()+"×");playButton.setText(clock.paused||clock.arrived()?"▶":"⏸");}
        bg(followButton,follow?0xff1d2d44:0xff205fea,14);
        bg(trafficButton,traffic?0xff0e7490:0xff1d2d44,14);
        rangeButton.setText(Math.round(range)+" m");
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        if(e.getActionMasked()==MotionEvent.ACTION_DOWN){
            int[] at=new int[2];bar.getLocationOnScreen(at);
            boolean onBar=e.getRawY()>=at[1]&&e.getRawX()>=at[0]&&e.getRawX()<=at[0]+bar.getWidth();
            if(!onBar){follow=false;refresh();}
        }
        if(e.getActionMasked()==MotionEvent.ACTION_UP||e.getActionMasked()==MotionEvent.ACTION_CANCEL)followAt=SystemClock.elapsedRealtime()+8000;
        return super.dispatchTouchEvent(e);
    }
    // ---------------- Route and replay ----------------
    void route(){
        RoutingEngine engine;
        try{engine=new RoutingEngine();}catch(Exception e){info.setText("Không tạo được RoutingEngine");return;}
        RoutingOptions opts=RoutingOptions.fromDefaultParameterConfiguration();
        opts.routeOptions.optimizationMode=OptimizationMode.FASTEST;
        opts.transportSpecification.transportMode=com.here.sdk.transport.TransportMode.CAR;
        opts.textOptions.language=com.here.sdk.core.LanguageCode.VI_VN;
        engine.calculateRoute(Arrays.asList(new Waypoint(from),new Waypoint(to)),opts,(CalculateRouteCallback)(err,list)->{
            if(isDestroyed())return;
            if(err!=null||list==null||list.isEmpty()){info.setText("Không có tuyến HERE ("+err+")");Log.w(TAG,"route failed "+err);return;}
            try{useRoute(list.get(0));}catch(Exception e){info.setText("Lỗi dựng tuyến Lab");Log.w(TAG,"route setup failed",e);}
        });
    }
    void useRoute(Route r) throws Exception {
        pts=r.getGeometry().vertices;total=0;cum=new double[pts.size()];
        sync=new CameraSync(pts.get(0).latitude,pts.get(0).longitude);
        lx=new double[pts.size()];lz=new double[pts.size()];
        for(int i=0;i<pts.size();i++){
            lx[i]=sync.x(pts.get(i).longitude);lz[i]=sync.z(pts.get(i).latitude);
            if(i>0)total+=Math.hypot(lx[i]-lx[i-1],lz[i]-lz[i-1]);
            cum[i]=total;
        }
        // Maneuvers -> offsets along this polyline (nearest vertex, monotone search).
        List<Double> off=new ArrayList<>();List<String> text=new ArrayList<>();int from=0;
        for(Section s:r.getSections())for(Maneuver m:s.getManeuvers()){
            String a=m.getAction().name();if(a.equals("DEPART"))continue;
            var c=m.getCoordinates();double bx=sync.x(c.longitude),bz=sync.z(c.latitude);
            int best=from;double bd=Double.MAX_VALUE;
            for(int i=from;i<pts.size();i++){double d=Math.hypot(lx[i]-bx,lz[i]-bz);if(d<bd){bd=d;best=i;}if(d>bd+400)break;}
            from=best;off.add(cum[best]);String t=m.getText();text.add(t==null||t.isEmpty()?a:t);
        }
        // R28: bridges and tunnels from HERE span attributes only (same rule as Drive/R20).
        RoadSpans found=new RoadSpans();int base=0;
        for(Section s:r.getSections()){
            for(Span span:s.getSpans()){
                double at=cum[Math.min(pts.size()-1,base+span.getSectionPolylineOffset())];
                // R29: live HERE traffic on the route (jam factor), same thresholds as NavEvents.
                var dyn=span.getDynamicSpeedInfo();double jam=dyn==null?0:dyn.calculateJamFactor();
                if(NavEvents.jamLabel(jam)!=null)jams.add(new double[]{at,at+span.getLengthInMeters(),jam});
                var flags=span.getStreetAttributes();if(flags==null)continue;
                if(flags.contains(StreetAttributes.TUNNEL))found.add(RoadSpans.Kind.TUNNEL,at,span.getLengthInMeters());
                if(flags.contains(StreetAttributes.BRIDGE))found.add(RoadSpans.Kind.BRIDGE,at,span.getLengthInMeters());
            }
            base+=s.getGeometry().vertices.size()-1;
        }
        structures=found.done();
        StringBuilder st=new StringBuilder();
        for(double[] b:structures.bridges)st.append(String.format(Locale.US," bridge=%.0f-%.0f",b[0],b[1]));
        for(double[] b:structures.tunnels)st.append(String.format(Locale.US," tunnel=%.0f-%.0f",b[0],b[1]));
        for(double[] j:jams)st.append(String.format(Locale.US," jam=%.0f-%.0f/%.1f",j[0],j[1],j[2]));
        Log.i(TAG,"structures"+st);
        double[] o=new double[off.size()];for(int i=0;i<o.length;i++)o[i]=off.get(i);
        clock=new ReplayClock(total,o);
        eventText=text.toArray(new String[0]);
        String seek=getIntent().getStringExtra("seek");if(seek!=null)clock.seek(Double.parseDouble(seek));
        String rate=getIntent().getStringExtra("rate");if(rate!=null)clock.rate(Integer.parseInt(rate));
        if(getIntent().hasExtra("paused"))clock.paused=true;
        double alt=0;int alts=0;for(GeoCoordinates g:pts)if(g.altitude!=null){alt=Math.max(alt,Math.abs(g.altitude));alts++;}
        Log.i(TAG,String.format(Locale.US,"route lengthM=%.0f vertices=%d maneuvers=%d altitudes=%d maxAbsAltM=%.1f",total,pts.size(),o.length,alts,alt));
        hereLine=new MapPolyline(r.getGeometry(),new MapPolyline.SolidRepresentation(
            new MapMeasureDependentRenderSize(RenderSize.Unit.PIXELS,dp(5)),com.here.sdk.core.Color.valueOf(CYAN),
            new MapMeasureDependentRenderSize(RenderSize.Unit.PIXELS,dp(1.4)),com.here.sdk.core.Color.valueOf(0xff0a5a7e),LineCap.ROUND));
        hereCar=new MapMarker3D(pts.get(0),new MapMarker3DModel("touring.obj","touring.png"),10,RenderSize.Unit.DENSITY_INDEPENDENT_PIXELS);
        hereCar.setDepthCheckEnabled(false);
        pin=new MapMarker3D(to,new MapMarker3DModel("dest_pin.obj","dest_pin.png"),Drive.PIN_DP,RenderSize.Unit.DENSITY_INDEPENDENT_PIXELS);
        pin.setDepthCheckEnabled(false);map.getMapScene().addMapMarker3d(pin);
        buildMeshes();
        setMode(mode);
        info.setText(String.format(Locale.US,"%s · %.1f km · %d chỉ dẫn",routeName,total/1000,o.length));
    }
    GeoCoordinates along(double d){
        int i=Arrays.binarySearch(cum,d);if(i<0)i=-i-2;i=Math.max(0,Math.min(pts.size()-2,i));
        double t=Math.max(0,Math.min(1,(d-cum[i])/Math.max(.001,cum[i+1]-cum[i])));
        return new GeoCoordinates(sync.lat(lz[i]+(lz[i+1]-lz[i])*t),sync.lon(lx[i]+(lx[i+1]-lx[i])*t));
    }
    double bearingAt(double d){
        GeoCoordinates a=along(Math.max(0,d-4)),b=along(Math.min(total,d+14));
        double dx=sync.x(b.longitude)-sync.x(a.longitude),dz=sync.z(b.latitude)-sync.z(a.latitude);
        return (Math.toDegrees(Math.atan2(dx,-dz))+360)%360;
    }
    void setMode(char m){
        mode=m;rendered=false;
        if(ready&&hereLine!=null){
            var s=map.getMapScene();
            s.removeMapPolyline(hereLine);s.removeMapMarker3d(hereCar);
            if(mode=='A'){s.addMapPolyline(hereLine);s.addMapMarker3d(hereCar);}
        }
        if(scene!=null){
            for(FilamentAsset a:new FilamentAsset[]{road,lanes,car})if(a!=null)scene.removeEntities(a.getEntities());
            if(mode!='A'){if(road!=null)scene.addEntities(road.getEntities());if(car!=null)scene.addEntities(car.getEntities());}
            if(mode=='C'&&lanes!=null)scene.addEntities(lanes.getEntities());
        }
        Log.i(TAG,"mode="+mode+" name="+NAMES[mode-'A']);
        getSharedPreferences("Drive",0).edit().putString("labMode",String.valueOf(mode)).apply();
        refresh();
    }
    // ---------------- Filament ----------------
    void setupFilament(){
        engine=Engine.create();
        renderer=engine.createRenderer();scene=engine.createScene();view=engine.createView();
        camera=engine.createCamera(EntityManager.get().create());
        view.setScene(scene);view.setCamera(camera);
        view.setBlendMode(com.google.android.filament.View.BlendMode.TRANSLUCENT);
        Renderer.ClearOptions clear=new Renderer.ClearOptions();clear.clear=true;clear.clearColor=new double[]{0,0,0,0};
        renderer.setClearOptions(clear);
        int samples=Integer.parseInt(Objects.requireNonNullElse(getIntent().getStringExtra("msaa"),"4"));
        shadows=!getIntent().hasExtra("noshadow");waitGpu=getIntent().hasExtra("sync")||SceneStyle.EMULATOR&&!getIntent().hasExtra("nosync");
        if(samples>1){var msaa=new com.google.android.filament.View.MultiSampleAntiAliasingOptions();msaa.enabled=true;msaa.sampleCount=samples;view.setMultiSampleAntiAliasingOptions(msaa);}
        view.setShadowingEnabled(shadows);
        Log.i(TAG,"filament msaa="+samples+" shadows="+shadows);
        ui=new UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK);ui.setOpaque(false);
        ui.setRenderCallback(new UiHelper.RendererCallback(){
            @Override public void onNativeWindowChanged(Surface surface){
                if(swapChain!=null)engine.destroySwapChain(swapChain);
                swapChain=engine.createSwapChain(surface,ui.getSwapChainFlags());rendered=false;
            }
            @Override public void onDetachedFromSurface(){
                if(swapChain!=null){engine.destroySwapChain(swapChain);engine.flushAndWait();swapChain=null;}
            }
            @Override public void onResized(int w,int h){view.setViewport(new Viewport(0,0,w,h));rendered=false;}
        });
        ui.attachTo(texture);
        // R27: a TextureView stopped latching Filament frames on VF7 (0 frames per 3 s after start-up). A translucent
        // SurfaceView in the media-overlay sub-layer sits above the HERE SurfaceView and below the HUD window.
        texture.setZOrderMediaOverlay(true);
        loader=new AssetLoader(engine,new UbershaderProvider(engine),EntityManager.get());
        resources=new ResourceLoader(engine);
        try(InputStream in=getAssets().open("touring.glb")){
            byte[] b=in.readAllBytes();ByteBuffer buf=ByteBuffer.allocateDirect(b.length).order(ByteOrder.nativeOrder());buf.put(b).flip();
            car=asset(buf,true);
        }catch(IOException e){Log.w(TAG,"SUV glb unavailable");}
    }
    FilamentAsset asset(ByteBuffer buf,boolean cast){
        if(buf==null)return null;
        FilamentAsset a=loader.createAsset(buf);if(a==null)return null;
        resources.loadResources(a);a.releaseSourceData();
        RenderableManager rm=engine.getRenderableManager();
        for(int e:a.getEntities()){int i=rm.getInstance(e);if(i!=0){rm.setCastShadows(i,cast);rm.setReceiveShadows(i,true);}}
        return a;
    }
    void lights(){
        if(engine==null)return;
        if(sun!=0){scene.removeEntity(sun);engine.destroyEntity(sun);}
        if(ibl!=null){scene.setIndirectLight(null);engine.destroyIndirectLight(ibl);}
        sun=EntityManager.get().create();
        var shadow=new LightManager.ShadowOptions();shadow.mapSize=2048;shadow.shadowFar=140;shadow.shadowCascades=2;
        new LightManager.Builder(LightManager.Type.SUN).color(day?1f:.55f,day?.97f:.62f,day?.92f:.85f).intensity(day?95000f:30000f)
            .direction(.45f,-1f,.35f).sunAngularRadius(1.6f).castShadows(shadows).shadowOptions(shadow).build(engine,sun);
        scene.addEntity(sun);
        ibl=new IndirectLight.Builder().irradiance(1,day?new float[]{.62f,.72f,.86f}:new float[]{.18f,.22f,.32f}).intensity(day?30000f:26000f).build(engine);
        scene.setIndirectLight(ibl);
        rendered=false;
    }
    /** Route band on the HERE route centreline. HERE Explore has no road width in VN, so the band is a fixed
     *  3 m display width (narrower than any car road) and never presented as the road surface. R28: bridge spans
     *  get a concrete deck with edge lines, tunnel spans a dashed line only (HERE StreetAttributes). */
    void buildMeshes(){
        Glb g=new Glb();
        int asphalt=g.material(.045,.05,.058,0,.88,0,0,0);
        int concrete=g.material(.30,.31,.32,0,.72,0,0,0);
        int cyan=g.material(.02,.62,.85,0,.35,.02,.55,.8);
        // Intervals: tunnels and bridges from HERE attributes; the rest is ordinary road.
        List<double[]> cuts=new ArrayList<>();cuts.addAll(structures.tunnels);cuts.addAll(structures.bridges);
        cuts.sort((a,b)->Double.compare(a[0],b[0]));
        Glb.Strip band=new Glb.Strip(),deck=new Glb.Strip(),line=new Glb.Strip(),edge=new Glb.Strip();
        double at=0;
        for(double[] c:cuts){
            if(c[0]>at){strip(band,0,3.0,.06,at,c[0]);strip(line,0,1.1,.14,at,c[0]);}
            boolean tunnel=structures.tunnels.contains(c);
            if(tunnel){
                // Underground: no surface band, a dashed cyan line shows the route continues below.
                for(double d=c[0];d<c[1];d+=6)strip(line,0,1.1,.14,d,Math.min(c[1],d+3));
            }else{
                strip(deck,0,3.6,.06,c[0],c[1]);strip(line,0,1.1,.14,c[0],c[1]);
                strip(edge,-1.85,.22,.10,c[0],c[1]);strip(edge,1.85,.22,.10,c[0],c[1]);
            }
            at=Math.max(at,c[1]);
        }
        if(at<total){strip(band,0,3.0,.06,at,total);strip(line,0,1.1,.14,at,total);}
        // Congestion edges (orange slow, red jam/blocked) beside the cyan line: traffic stays readable, the route stays cyan.
        Glb.Strip slow=new Glb.Strip(),jam=new Glb.Strip();
        for(double[] j:jams){Glb.Strip t=j[2]>=8?jam:slow;strip(t,-1.2,.5,.16,j[0],j[1]);strip(t,1.2,.5,.16,j[0],j[1]);}
        slow.addTo(g,g.material(.95,.45,.02,0,.5,.35,.12,0));jam.addTo(g,g.material(.85,.05,.05,0,.5,.35,.0,0));
        band.addTo(g,asphalt);deck.addTo(g,concrete);edge.addTo(g,g.material(.75,.76,.78,0,.5,0,0,0));line.addTo(g,cyan);
        road=asset(g.build(),false);
        Glb l=new Glb();
        // R31: brighter, wider demo markings for contrast (still the same synthetic 3.5 m layout, labelled DEMO).
        int white=l.material(.92,.92,.9,0,.45,.22,.22,.22);
        Glb.Strip dash=new Glb.Strip();
        for(double side:new double[]{-1.75,1.75})dashes(dash,side,.22,3,6,.12);
        Glb.Strip edges=new Glb.Strip();strip(edges,-5.15,.26,.12,0,total);strip(edges,5.15,.26,.12,0,total);
        dash.addTo(l,white);edges.addTo(l,white);
        lanes=asset(l.build(),false);
        Log.i(TAG,"meshes band="+band.quads.size()+" deck="+deck.quads.size()+" line="+line.quads.size()+" lanes="+dash.quads.size());
    }
    /** Strip between two route distances (m): interior HERE vertices plus interpolated end points. */
    void strip(Glb.Strip s,double offset,double width,double y,double from,double to){
        if(to-from<.05)return;
        List<double[]> p=new ArrayList<>();p.add(local(from));
        int i=Arrays.binarySearch(cum,from);if(i<0)i=-i-1;else i++;
        for(;i<pts.size()&&cum[i]<to;i++)p.add(new double[]{lx[i],lz[i]});
        p.add(local(to));
        int n=p.size();
        double[] ox=new double[n],oz=new double[n];
        for(int k=0;k<n;k++){
            double[] a=p.get(Math.max(0,k-1)),b=p.get(Math.min(n-1,k+1));
            double ax=b[0]-a[0],az=b[1]-a[1],l=Math.hypot(ax,az);if(l<1e-6){ax=1;az=0;l=1;}
            ox[k]=-az/l;oz[k]=ax/l;
        }
        double l0=offset-width/2,r0=offset+width/2;
        for(int k=0;k+1<n;k++){
            double[] a=p.get(k),b=p.get(k+1);
            s.quad(a[0]+ox[k]*l0,a[1]+oz[k]*l0,a[0]+ox[k]*r0,a[1]+oz[k]*r0,b[0]+ox[k+1]*r0,b[1]+oz[k+1]*r0,b[0]+ox[k+1]*l0,b[1]+oz[k+1]*l0,y);
        }
    }
    void dashes(Glb.Strip s,double offset,double width,double dash,double gap,double y){
        for(double d=4;d+dash<total;d+=dash+gap){
            double[] a=local(d),b=local(d+dash);
            double dx=b[0]-a[0],dz=b[1]-a[1],l=Math.hypot(dx,dz);if(l<1e-3)continue;
            double nx=-dz/l,nz=dx/l,o0=offset-width/2,o1=offset+width/2;
            s.quad(a[0]+nx*o0,a[1]+nz*o0,a[0]+nx*o1,a[1]+nz*o1,b[0]+nx*o1,b[1]+nz*o1,b[0]+nx*o0,b[1]+nz*o0,y);
        }
    }
    double[] local(double d){
        int i=Arrays.binarySearch(cum,d);if(i<0)i=-i-2;i=Math.max(0,Math.min(pts.size()-2,i));
        double t=Math.max(0,Math.min(1,(d-cum[i])/Math.max(.001,cum[i+1]-cum[i])));
        return new double[]{lx[i]+(lx[i+1]-lx[i])*t,lz[i]+(lz[i+1]-lz[i])*t};
    }
    // ---------------- Frame ----------------
    @Override public void doFrame(long now){
        if(isDestroyed()||isFinishing())return;
        Choreographer.getInstance().postFrameCallback(this);
        double dt=lastNanos==0?0:(now-lastNanos)/1e9;lastNanos=now;
        frames++;
        if(!ready||clock==null)return;
        for(int i:clock.step(dt)){
            Log.i(TAG,String.format(Locale.US,"event %d/%d offsetM=%.0f progressM=%.0f rate=%d virtualS=%.1f text=%s",i+1,clock.events(),clock.offset(i),clock.progress(),clock.rate(),clock.virtualSeconds(),eventText[i]));
            banner.setText(eventText[i]);banner.setVisibility(View.VISIBLE);
        }
        if(clock.arrived()&&playButton.getText().equals("⏸")){Log.i(TAG,"arrived fired="+clock.fired()+"/"+clock.events()+" virtualS="+Math.round(clock.virtualSeconds()));banner.setText("✓ Đã đến điểm đích");refresh();}
        double p=clock.progress();
        GeoCoordinates pos=along(p);
        double target=bearingAt(p);
        if(Double.isNaN(heading))heading=target;
        double diff=((target-heading+540)%360)-180;
        heading=(heading+diff*Math.min(1,dt*4)+360)%360;
        if(!follow&&SystemClock.elapsedRealtime()>followAt&&followAt>0){follow=true;refresh();}
        if(follow)map.getCamera().lookAt(pos,new GeoOrientationUpdate(heading,tilt),new MapMeasure(MapMeasure.Kind.DISTANCE_IN_METERS,range));
        if(mode=='A'&&hereCar!=null){hereCar.setCoordinates(pos);hereCar.setBearing(heading);}
        syncCamera();
        if(car!=null){
            double x=sync.x(pos.longitude),z=sync.z(pos.latitude),th=Math.toRadians(180-heading);
            float c=(float)Math.cos(th),s=(float)Math.sin(th);
            TransformManager tm=engine.getTransformManager();
            tm.setTransform(tm.getInstance(car.getRoot()),new float[]{c,0,-s,0, 0,1,0,0, s,0,c,0, (float)x,0,(float)z,1});
        }
        // R31: redraw Filament only when the HERE camera or the car moved (paused replay = no GPU work),
        // which also keeps the UI thread idle between frames with the VF7 GPU-wait workaround.
        var cs=map.getCamera().getState();
        double sig=cs.targetCoordinates.latitude*1e7+cs.targetCoordinates.longitude*3e7+cs.distanceToTargetInMeters*7+cs.orientationAtTarget.bearing*13+cs.orientationAtTarget.tilt*17+p*19+heading*23;
        if(sig!=lastSig){lastSig=sig;rendered=false;}
        if(swapChain!=null&&!rendered){
            long a=System.nanoTime();
            if(renderer.beginFrame(swapChain,0L)){renderer.render(view);renderer.endFrame();filFrames++;rendered=true;if(waitGpu)engine.flushAndWait();}else skipped++;
            filNs+=System.nanoTime()-a;
        }
        if(statAt==0){statAt=now;cpuAt=cpu();}
        else if(now-statAt>3_000_000_000L){
            long c=cpu();
            Log.i(TAG,String.format(Locale.US,"stat mode=%c rate=%d uiFps=%.1f filamentFrames=%d skipped=%d filamentMainMs=%.2f cpuPct=%.1f pssKB=%d syncMaxPx=%.1f syncMeanPx=%.2f samples=%d follow=%s progressM=%.0f skyPct=%.1f rangeM=%.0f",
                mode,clock.rate(),frames*1e9/(now-statAt),filFrames,skipped,filFrames==0?0:filNs/filFrames/1e6,(c-cpuAt)*1e9/(now-statAt)/10.,Debug.getPss(),
                syncMax,syncSamples==0?0:syncSum/syncSamples,syncSamples,follow,clock.progress(),sky*100,map.getCamera().getState().distanceToTargetInMeters));
            lastSyncMax=syncMax;
            statAt=now;cpuAt=c;frames=filFrames=syncSamples=skipped=0;filNs=syncMax=syncSum=0;
            info.setText(String.format(Locale.US,"%s · %.1f/%.1f km · %d× · sai lệch camera ≤ %.1f px",routeName,clock.progress()/1000,total/1000,clock.rate(),lastSyncMax));
        }
    }
    void syncCamera(){
        var st=map.getCamera().getState();
        var t=st.targetCoordinates;double d=st.distanceToTargetInMeters;
        double b=st.orientationAtTarget.bearing,tl=st.orientationAtTarget.tilt;
        Point2D c=map.geoToViewCoordinates(t);
        double side=Math.max(10,d*.2),br=Math.toRadians(b);
        // A point to the right of the target, in the camera's horizontal right direction.
        double rx=Math.cos(br)*side,rn=-Math.sin(br)*side;
        GeoCoordinates right=new GeoCoordinates(t.latitude+Math.toDegrees(rn/CameraSync.R),t.longitude+Math.toDegrees(rx/(CameraSync.R*Math.cos(Math.toRadians(t.latitude)))));
        Point2D r=map.geoToViewCoordinates(right);
        if(c==null||r==null)return;
        double f=CameraSync.focal(r.x-c.x,r.y-c.y,side,d);
        sync.update(t.latitude,t.longitude,b,tl,d,c.x,c.y,f);
        int w=texture.getWidth(),h=texture.getHeight();if(w==0||h==0)return;
        camera.lookAt(sync.ex,sync.ey,sync.ez,sync.cx,sync.cy,sync.cz,sync.ux,sync.uy,sync.uz);
        double near=Math.max(1,d*.05),far=Math.max(3000,d*30);
        camera.setCustomProjection(sync.projection(w,h,near,far),near,far);
        if(frames%90==1){
            StringBuilder sb=new StringBuilder(String.format(Locale.US,"calib bearing=%.1f tilt=%.1f distM=%.1f c=%.0f,%.0f f=%.1f w=%d h=%d",b,tl,d,c.x,c.y,f,w,h));
            for(double fwd:new double[]{40,100,250}){
                double fx=Math.sin(br)*fwd,fn=Math.cos(br)*fwd;
                GeoCoordinates q=new GeoCoordinates(t.latitude+Math.toDegrees(fn/CameraSync.R),t.longitude+Math.toDegrees(fx/(CameraSync.R*Math.cos(Math.toRadians(t.latitude)))));
                Point2D hq=map.geoToViewCoordinates(q);double[] oq=sync.project(sync.x(q.longitude),0,sync.z(q.latitude));
                sb.append(String.format(Locale.US," | fwd%.0f here=%s ours=%s",fwd,hq==null?"-":Math.round(hq.x)+","+Math.round(hq.y),oq==null?"-":Math.round(oq[0])+","+Math.round(oq[1])));
            }
            Log.i(TAG,sb.toString());
        }
        {
            double far2=20000,hx=sync.cx+Math.sin(br)*far2,hz=sync.cz-Math.cos(br)*far2;
            double[] hp=sync.project(hx,0,hz);
            sky=hp==null?0:Math.max(0,Math.min(1,hp[1]/h));
        }
        // Every 10th frame: compare our projection with HERE's for route vertices ahead (on screen only).
        if(frames%10==0){
            int i=Arrays.binarySearch(cum,clock.progress());if(i<0)i=-i-2;i=Math.max(0,i);
            for(int k=i;k<pts.size()&&cum[k]<clock.progress()+500;k+=Math.max(1,(pts.size()-i)/40)){
                Point2D here=map.geoToViewCoordinates(new GeoCoordinates(pts.get(k).latitude,pts.get(k).longitude));double[] ours=sync.project(lx[k],0,lz[k]);
                if(here==null||ours==null||here.x<0||here.y<0||here.x>w||here.y>h)continue;
                double e=Math.hypot(here.x-ours[0],here.y-ours[1]);syncMax=Math.max(syncMax,e);syncSum+=e;syncSamples++;
            }
        }
    }
    static long cpu(){
        try(BufferedReader r=new BufferedReader(new FileReader("/proc/self/stat"))){
            String[] f=r.readLine().split("\\) ")[1].split(" ");
            return (Long.parseLong(f[11])+Long.parseLong(f[12]))*10;
        }catch(Exception e){return 0;}
    }
    // Stop the frame loop in the background: HERE camera updates and Filament frames must not run behind Drive.
    @Override protected void onResume(){super.onResume();map.onResume();lastNanos=0;if(ready){Choreographer.getInstance().removeFrameCallback(this);Choreographer.getInstance().postFrameCallback(this);}}
    @Override protected void onPause(){Choreographer.getInstance().removeFrameCallback(this);map.onPause();super.onPause();}
    @Override protected void onDestroy(){
        Choreographer.getInstance().removeFrameCallback(this);
        long t0=SystemClock.elapsedRealtime();
        if(engine!=null){
            ui.detach();
            Log.i(TAG,"destroy detachMs="+(SystemClock.elapsedRealtime()-t0));
            for(FilamentAsset a:new FilamentAsset[]{road,lanes,car})if(a!=null)loader.destroyAsset(a);
            loader.destroy();resources.destroy();
            if(sun!=0)engine.destroyEntity(sun);if(ibl!=null)engine.destroyIndirectLight(ibl);
            engine.destroyRenderer(renderer);engine.destroyView(view);engine.destroyScene(scene);
            engine.destroyCameraComponent(camera.getEntity());engine.destroy();
            Log.i(TAG,"destroy filamentMs="+(SystemClock.elapsedRealtime()-t0));
        }
        map.onDestroy();
        Log.i(TAG,"destroy totalMs="+(SystemClock.elapsedRealtime()-t0));
        // The SDK engine is shared with Drive when both run; the process owns it, never dispose here.
        super.onDestroy();
    }
}
