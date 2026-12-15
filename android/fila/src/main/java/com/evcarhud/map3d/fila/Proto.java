package com.evcarhud.map3d.fila;

import android.app.Activity;
import android.os.*;
import android.util.Log;
import android.view.*;
import android.widget.FrameLayout;
import com.google.android.filament.*;
import com.google.android.filament.android.UiHelper;
import com.google.android.filament.gltfio.*;
import com.here.sdk.core.GeoCoordinates;
import com.here.sdk.core.GeoOrientationUpdate;
import com.here.sdk.core.engine.*;
import com.here.sdk.mapview.*;
import java.io.*;
import java.nio.*;
import java.util.Collections;

/**
 * R16 prototype. HERE Explore draws the city; Google Filament draws the SUV (PBR glTF) in a
 * transparent TextureView above it. HERE exposes no depth buffer or GL context, so Filament
 * cannot be depth-tested against HERE buildings: only screen-anchored objects (the follow SUV)
 * can be composited this way. Modes (intent extra "mode"):
 *   none   HERE only, the baseline.
 *   frame  Filament renders every vsync (worst case, animated body sway).
 *   demand Filament renders only when its picture changes (here: once, then on pitch/theme change).
 *   zoom / adaptive  identical distance sweep, full mesh vs projected-size LOD.
 */
public final class Proto extends Activity implements Choreographer.FrameCallback {
    static { Filament.init(); Gltfio.init(); }
    static final String TAG="EVFila";
    MapView map;
    String mode="none";
    GeoCoordinates start;
    long t0;
    // Filament
    Engine engine;Renderer renderer;Scene scene;com.google.android.filament.View view;Camera camera;
    SwapChain swapChain;UiHelper ui;TextureView texture;FilamentAsset asset;AssetLoader loader;ResourceLoader resources;
    int sun;boolean dirty=true;
    FilamentAsset farAsset;
    boolean far;
    // Statistics
    long statAt,cpuAt;int frames,filamentFrames;double filamentNs;

    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        mode=getIntent().getStringExtra("mode");if(mode==null)mode="none";
        FrameLayout root=new FrameLayout(this);setContentView(root);
        if(mode.equals("bake")){
            new Thread(()->{
                try{Bake.run(this,getExternalFilesDir(null));Log.i(TAG,"bake done");}
                catch(Exception e){Log.e(TAG,"bake failed",e);}
            }).start();
            return;
        }
        try{
            SDKNativeEngine.makeSharedInstance(this,new SDKOptions(AuthenticationMode.withKeySecret(BuildConfig.HERE_ACCESS_KEY_ID,BuildConfig.HERE_ACCESS_KEY_SECRET)));
        }catch(Exception e){throw new RuntimeException(e);}
        start=new GeoCoordinates(10.77657,106.70121);
        map=new MapView(this);map.onCreate(state);root.addView(map);
        map.getMapScene().loadScene(MapScheme.NORMAL_DAY,e->{
            map.getMapScene().enableFeatures(Collections.singletonMap(MapFeatures.EXTRUDED_BUILDINGS,MapFeatureModes.EXTRUDED_BUILDINGS_ALL));
            t0=0;Choreographer.getInstance().postFrameCallback(this);
        });
        if(!mode.equals("none")){
            texture=new TextureView(this);
            int side=(int)(300*getResources().getDisplayMetrics().density);
            FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(side,side,Gravity.CENTER_HORIZONTAL|Gravity.BOTTOM);
            lp.bottomMargin=(int)(40*getResources().getDisplayMetrics().density);
            root.addView(texture,lp);
            setupFilament();
        }
        Log.i(TAG,"mode="+mode);
    }

    void setupFilament(){
        engine=Engine.create();
        renderer=engine.createRenderer();scene=engine.createScene();view=engine.createView();
        camera=engine.createCamera(EntityManager.get().create());
        view.setScene(scene);view.setCamera(camera);
        view.setBlendMode(com.google.android.filament.View.BlendMode.TRANSLUCENT);
        Renderer.ClearOptions clear=new Renderer.ClearOptions();clear.clear=true;clear.clearColor=new double[]{0,0,0,0};
        renderer.setClearOptions(clear);
        com.google.android.filament.View.AmbientOcclusionOptions ao=view.getAmbientOcclusionOptions();ao.enabled=true;view.setAmbientOcclusionOptions(ao);
        com.google.android.filament.View.MultiSampleAntiAliasingOptions msaa=new com.google.android.filament.View.MultiSampleAntiAliasingOptions();
        msaa.enabled=true;msaa.sampleCount=4;view.setMultiSampleAntiAliasingOptions(msaa);
        ui=new UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK);ui.setOpaque(false);
        ui.setRenderCallback(new UiHelper.RendererCallback(){
            @Override public void onNativeWindowChanged(Surface surface){
                if(swapChain!=null)engine.destroySwapChain(swapChain);
                swapChain=engine.createSwapChain(surface,ui.getSwapChainFlags());dirty=true;
            }
            @Override public void onDetachedFromSurface(){
                if(swapChain!=null){engine.destroySwapChain(swapChain);engine.flushAndWait();swapChain=null;}
            }
            @Override public void onResized(int w,int h){
                view.setViewport(new Viewport(0,0,w,h));
                camera.setProjection(26,(double)w/h,.1,60,Camera.Fov.VERTICAL);dirty=true;
            }
        });
        ui.attachTo(texture);
        // SUV from tools/obj2glb.py: X left, Y up, Z forward, origin on the ground.
        loader=new AssetLoader(engine,new UbershaderProvider(engine),EntityManager.get());
        resources=new ResourceLoader(engine);
        asset=loadMesh("touring.glb");
        if(mode.equals("adaptive"))farAsset=loadMesh("touring_far.glb");
        scene.addEntities(asset.getEntities());
        sun=EntityManager.get().create();
        new LightManager.Builder(LightManager.Type.SUN).color(1f,.97f,.92f).intensity(100000f)
            .direction(.45f,-1f,.6f).sunAngularRadius(1.6f).castShadows(true).build(engine,sun);
        scene.addEntity(sun);
        scene.setIndirectLight(new IndirectLight.Builder().irradiance(1,new float[]{.62f,.72f,.86f}).intensity(32000f).build(engine));
        // Behind the SUV, 20 degrees above (matches the HERE follow camera pitch of the main app).
        camera.lookAt(0,2.55,-7.1, 0,.62,.4, 0,1,0);
    }

    FilamentAsset loadMesh(String name){
        try(InputStream in=getAssets().open(name)){
            byte[] b=in.readAllBytes();
            ByteBuffer buf=ByteBuffer.allocateDirect(b.length).order(ByteOrder.nativeOrder());
            buf.put(b).flip();
            FilamentAsset mesh=loader.createAsset(buf);
            resources.loadResources(mesh);
            mesh.releaseSourceData();
            return mesh;
        }catch(IOException e){throw new RuntimeException(e);}
    }

    void sweep(double seconds){
        // Both A/B modes keep the same viewing direction and 6 s near/far cycle.
        double scale=1+1.6*(1-Math.cos(seconds*Math.PI/3));
        camera.lookAt(0,.62+1.93*scale,.4-7.5*scale,0,.62,.4,0,1,0);
        if(farAsset==null||texture.getHeight()==0)return;
        double pixels=texture.getHeight()*2.35/(2*Math.tan(Math.toRadians(13))*Math.hypot(1.93,7.5)*scale);
        boolean next=pixels<(far?190:150);
        if(next==far)return;
        scene.removeEntities((far?farAsset:asset).getEntities());
        far=next;
        scene.addEntities((far?farAsset:asset).getEntities());
        var ao=view.getAmbientOcclusionOptions();
        ao.enabled=!far;view.setAmbientOcclusionOptions(ao);
        Log.i(TAG,"lodFar="+far+" projectedPx="+Math.round(pixels));
    }

    @Override public void doFrame(long now){
        if(t0==0)t0=now;
        double s=(now-t0)/1e9%20;
        // 15 m/s along a fixed bearing, the same moving-city load in all modes.
        double bearing=225,dist=15*s,rad=Math.toRadians(bearing);
        GeoCoordinates target=new GeoCoordinates(start.latitude+dist*Math.cos(rad)/111320.,start.longitude+dist*Math.sin(rad)/(111320.*Math.cos(Math.toRadians(start.latitude))));
        map.getCamera().lookAt(target,new GeoOrientationUpdate(bearing,65.),new MapMeasure(MapMeasure.Kind.DISTANCE_IN_METERS,230));
        frames++;
        boolean sweep=mode.equals("zoom")||mode.equals("adaptive");
        if(engine!=null&&swapChain!=null&&(mode.equals("frame")||sweep||dirty)){
            if(sweep)sweep((now-t0)/1e9);
            if(mode.equals("frame")){
                // Body sway keeps every frame different.
                TransformManager tm=engine.getTransformManager();
                float y=(float)(.012*Math.sin(s*7));
                tm.setTransform(tm.getInstance(asset.getRoot()),new float[]{1,0,0,0, 0,1,0,0, 0,0,1,0, 0,y,0,1});
            }
            long a=System.nanoTime();
            if(renderer.beginFrame(swapChain,now)){renderer.render(view);renderer.endFrame();filamentFrames++;dirty=false;}
            filamentNs+=System.nanoTime()-a;
        }
        if(statAt==0){statAt=now;cpuAt=cpu();}
        else if(now-statAt>3_000_000_000L){
            long c=cpu();
            Log.i(TAG,String.format(java.util.Locale.US,"stat mode=%s uiFps=%.1f filamentFrames=%d filamentMainMs=%.2f cpuPct=%.1f pssKB=%d",
                mode,frames*1e9/(now-statAt),filamentFrames,filamentFrames==0?0:filamentNs/filamentFrames/1e6,(c-cpuAt)*1e9/(now-statAt)/10.,Debug.getPss()));
            statAt=now;cpuAt=c;frames=0;filamentFrames=0;filamentNs=0;
        }
        Choreographer.getInstance().postFrameCallback(this);
    }

    /** Process CPU time in ms (utime+stime, 10 ms ticks). */
    static long cpu(){
        try(BufferedReader r=new BufferedReader(new FileReader("/proc/self/stat"))){
            String[] f=r.readLine().split("\\) ")[1].split(" ");
            return (Long.parseLong(f[11])+Long.parseLong(f[12]))*10;
        }catch(Exception e){return 0;}
    }

    @Override protected void onResume(){super.onResume();if(map!=null)map.onResume();}
    @Override protected void onPause(){if(map!=null)map.onPause();super.onPause();}
    @Override protected void onDestroy(){
        Choreographer.getInstance().removeFrameCallback(this);
        if(engine!=null){
            if(ui!=null)ui.detach();
            if(farAsset!=null)loader.destroyAsset(farAsset);
            loader.destroyAsset(asset);loader.destroy();resources.destroy();
            engine.destroyEntity(sun);engine.destroyRenderer(renderer);engine.destroyView(view);engine.destroyScene(scene);
            engine.destroyCameraComponent(camera.getEntity());engine.destroy();
        }
        if(map!=null)map.onDestroy();
        if(SDKNativeEngine.getSharedInstance()!=null)SDKNativeEngine.getSharedInstance().dispose();
        super.onDestroy();
    }
}
