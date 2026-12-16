package com.evcarhud.map3d.pure;

import android.Manifest;
import android.app.Activity;
import android.os.*;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.location.*;
import android.view.*;
import android.widget.*;
import android.text.*;
import android.content.pm.PackageManager;
import android.util.Log;
import com.here.sdk.core.GeoCoordinates;
import com.here.sdk.core.GeoOrientationUpdate;
import com.here.sdk.core.Point2D;
import com.here.sdk.core.engine.*;
import com.here.sdk.mapview.*;
import com.here.sdk.routing.*;
import java.util.*;
import java.util.concurrent.*;
import java.io.*;
import java.net.*;
import org.json.*;

public class Drive extends Activity implements LocationListener, Choreographer.FrameCallback {
    final SceneStyle scheme=new SceneStyle();
    MapView map;
    RoutingEngine engine;
    LocationManager gps;
    SatellitePanel gpsPanel;
    final RuntimeHealth health=new RuntimeHealth();
    int appliedCap;
    TextView routeRetry;
    double cruise;
    FrameLayout root;
    LinearLayout curtain;
    TextView waiting;
    boolean listening, revealing, visibleFix;
    long launchMs, firstFixMs=-1;
    void gpsScreen(){
        curtain=row(null,true);
        curtain.setClickable(true);curtain.setElevation(dp(20));curtain.setBackgroundColor(0xff0c1725);
        TextView brand=new TextView(this);
        brand.setText("EVCarHUD");brand.setLetterSpacing(.07f);brand.setTextSize(26);
        brand.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);brand.setTextColor(Color.WHITE);
        brand.setGravity(Gravity.CENTER);curtain.addView(brand);
        ProgressBar busy=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        busy.setIndeterminate(true);
        busy.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(GREEN));
        curtain.addView(busy,new LinearLayout.LayoutParams(dp(148),dp(35)));
        waiting=new TextView(this);waiting.setTextSize(16);waiting.setTextColor(0xffb5c8de);
        waiting.setGravity(Gravity.CENTER);waiting.setPadding(dp(15),dp(6),dp(15),dp(15));
        waiting.setOnClickListener(v->{
            if(!precise())requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},1);
            else if(gps!=null&&!gps.isProviderEnabled(LocationManager.GPS_PROVIDER))
                startActivity(new android.content.Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS));
        });
        curtain.addView(waiting);
        TextView browse=button(curtain,"Khám phá bản đồ",()->{
            if(!ready){note("Bản đồ đang tải");return;}
            if(!fresh()){
                setFollow(false);
                map.getCamera().lookAt(new GeoCoordinates(0.,0.),new MapMeasure(MapMeasure.Kind.DISTANCE_IN_METERS,24000000));
            }
            curtain.setVisibility(View.GONE);
        });
        browse.setLayoutParams(new LinearLayout.LayoutParams(dp(198),dp(48)));
        root.addView(curtain,new FrameLayout.LayoutParams(-1,-1));
        waitingLabel();
    }
    void waitingLabel(){
        if(waiting==null||curtain.getVisibility()!=View.VISIBLE)return;
        waiting.setText(!precise()?"Chạm để cấp quyền vị trí chính xác":
            gps==null||!gps.isProviderEnabled(LocationManager.GPS_PROVIDER)?"Chạm để bật GPS":
            fresh()?"Đã có GPS  ·  Đang mở bản đồ":SatellitePanel.message[0]);
    }
    void reveal(){
        if(!ready||loading||pos==null||!fresh()||revealing||curtain.getVisibility()!=View.VISIBLE||!follow)return;
        revealing=true;
        long now=SystemClock.elapsedRealtime();
        controller.begin(now,pos.latitude,pos.longitude,heading,three?pitch:0.,340*zoom,true);
        camera();
        ui.postDelayed(()->{
            if(!fresh()){revealing=false;return;}
            Log.i("EVPure","gps revealMs="+(SystemClock.elapsedRealtime()-launchMs));
            curtain.animate().alpha(0).setDuration(320).withEndAction(()->{
                curtain.setVisibility(View.GONE);curtain.setAlpha(1);revealing=false;
            }).start();
        },240);
    }
    LinearLayout bottom, guidance, summary;
    TextView distanceBadge, arrowBadge;
    ProgressBar trip;
    LinearLayout panel, choices, tools, actions, results, shortcuts;
    EditText query;
    TextView status, speed, limit, followButton, rateButton, simButton, go, mode, theme, tilt, trafficButton, banner;
    final Handler ui=new Handler(Looper.getMainLooper());
    final ExecutorService network=Executors.newFixedThreadPool(2);
    final List<MapPolyline> lines=new ArrayList<>();
    static final int CYAN=0xff00c8ff, ALT=0xff64748b;
    List<Route> routes=Collections.emptyList();
    int selected, generation, searchId, rate=1, routeCalls, suggestCalls, searchCalls, scenes, fixes;
    boolean ready, day, traffic, highway, three=true, follow=true, sim, paused, drive, resumed, loading;
    GeoCoordinates pos, destination, lastFix, previous;
    final PoiGate poiGate=new PoiGate();
    double heading, targetHeading, kph, progress, zoom=1, total;
    long fixTime, lastFrame, lastUi, lastMetrics;
    MapMarker3D vehicle;
    ImageView rear;
    android.graphics.Bitmap[] suv;
    void rearImage(){if(suv!=null){rear.setImageBitmap(suv[day?0:1]);bodyFraction=body(suv[0]);}}
    double bodyFraction=Double.NaN;
    /** R24: share of the sprite width covered by the car body (alpha > 50%), measured once per bitmap. */
    static double body(android.graphics.Bitmap b){
        int w=b.getWidth(),h=b.getHeight(),min=w,max=-1;
        int[] row=new int[w];
        for(int y=0;y<h;y+=2){b.getPixels(row,0,w,0,y,w,1);for(int x=0;x<w;x++)if((row[x]>>>24)>128){min=Math.min(min,x);max=Math.max(max,x);}}
        return max<min?Double.NaN:(max-min+1)/(double)w;
    }
    /** R24 log: drawn car width vs. a real 1.89 m VF7 at the camera target (1 m sideways, no foreshortening). */
    String metric(){
        if(!rearVisible||pos==null||!Double.isFinite(bodyFraction))return "";
        double a=Math.toRadians(heading+90),d=1./111320;
        var p0=map.geoToViewCoordinates(pos);
        var p1=map.geoToViewCoordinates(new GeoCoordinates(pos.latitude+d*Math.cos(a),pos.longitude+d*Math.sin(a)/Math.cos(Math.toRadians(pos.latitude))));
        if(p0==null||p1==null)return "";
        double perMetre=Math.hypot(p1.x-p0.x,p1.y-p0.y),car=rear.getWidth()*rear.getScaleX()*bodyFraction;
        return String.format(Locale.US," carPx=%.0f pxPerM=%.1f oversize=%.2f size=%s",car,perMetre,Track.oversize(car,perMetre),metricCar()?"metric":String.valueOf(Track.carSize(sizeChoice)));
    }
    boolean rearVisible;

    List<GeoCoordinates> points;
    double[] cumulative;
    Track track;
    GeoCoordinates originFix, previousSample;
    final Track.Motion motion=new Track.Motion();
    long motionStart;
    double motionDuration=500, fromProgress, matched=Double.NaN;
    float accuracy;
    boolean onRoute, traceRoute;
    final TreeMap<Integer,String> turns=new TreeMap<>();
    final TreeMap<Integer,Integer> limits=new TreeMap<>();
    final TreeMap<Integer,String> streets=new TreeMap<>();
    int manualMode, flashed=-1, lastWidth, lastHeight;
    boolean hasCourse;
    double highwayBlend, pitch=22, lastScale=-1, principalY, horizon;
    long nextSkyCheck;
    float downX, downY;
    final FollowController controller=new FollowController();
    boolean gesture, multi;
    double touchRange, drawnHeading;
    long releasedAt;
    double progressAtRelease;
    static final int NAVY=0xf50b1b2b, GREEN=0xff43efb6, SURFACE=0xf41a3046;
    int dp(double v){return (int)Math.round(v*getResources().getDisplayMetrics().density);}
    void background(View v,int color,int radius){
        GradientDrawable d=new GradientDrawable();
        d.setCornerRadius(dp(radius)); d.setColor(color); d.setStroke(dp(1),0x334f779d); v.setBackground(d);
    }
    LinearLayout row(LinearLayout parent,boolean vertical){
        LinearLayout v=new LinearLayout(this);
        v.setOrientation(vertical?1:0); v.setGravity(Gravity.CENTER);
        if(parent!=null)parent.addView(v,new LinearLayout.LayoutParams(-1,-2));
        return v;
    }
    void place(View v,int gravity,int width,int top,int bottom){
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(width,-2,gravity);
        lp.setMargins(dp(10),dp(top),dp(10),dp(bottom));root.addView(v,lp);
    }
    TextView button(LinearLayout parent,String label,Runnable action){
        TextView v=new TextView(this);v.setText(label);v.setTextColor(Color.WHITE);v.setTextSize(14);
        v.setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));
        v.setGravity(Gravity.CENTER);v.setMinHeight(dp(44));v.setPadding(dp(5),dp(3),dp(5),dp(3));
        background(v,SURFACE,14);
        LinearLayout.LayoutParams lp=parent.getOrientation()==1?new LinearLayout.LayoutParams(-1,-2):new LinearLayout.LayoutParams(0,-2,1);
        lp.setMargins(dp(2),dp(2),dp(2),dp(2));parent.addView(v,lp);
        if(action!=null)v.setOnClickListener(x->action.run());return v;
    }
    void note(String msg){Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        launchMs=SystemClock.elapsedRealtime();
        gps=getSystemService(LocationManager.class);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN);
        root=new FrameLayout(this);setContentView(root);
        try{
            clearCacheIfRequested();
            SDKNativeEngine.makeSharedInstance(this,new SDKOptions(AuthenticationMode.withKeySecret(BuildConfig.HERE_ACCESS_KEY_ID,BuildConfig.HERE_ACCESS_KEY_SECRET)));
            offlineStart();
            watch();
            map=new MapView(this);map.onCreate(state);root.addView(map);
            sampleThermal(SystemClock.elapsedRealtime());
            engine=new RoutingEngine();
        }catch(Exception e){note("Không khởi tạo được HERE");finish();return;}
        rear=new ImageView(this);rear.setVisibility(View.INVISIBLE);
        root.addView(rear,new FrameLayout.LayoutParams(dp(86),dp(86)));
        // R24: scale around the camera target (view y 48 dp) so a smaller car stays on its position, not floating.
        rear.setPivotX(dp(43));rear.setPivotY(dp(48));
        network.execute(()->{
            try{
                SuvProjection projection=new SuvProjection();var bitmaps=projection.render(getAssets());
                Log.i("EVPure","suv baked="+projection.baked);
                ui.post(()->{if(!isDestroyed()){suv=bitmaps;rearImage();syncRear();}});
            }catch(Exception ignored){Log.w("EVPure","Using HERE marker only");}
        });
        layout();gpsScreen();gpsPanel=new SatellitePanel(this);gpsPanel.watch();
        int slop=ViewConfiguration.get(this).getScaledTouchSlop();
        map.setOnTouchListener((v,event)->{
            int action=event.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN){
                gpsPanel.hide();downX=event.getX();downY=event.getY();
                options.setVisibility(View.GONE);shortcuts.setVisibility(View.GONE);results.removeAllViews();searchId++;
                if(query.hasFocus())getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(query.getWindowToken(),0);
                query.clearFocus();
                controller.down();gesture=multi=false;
                touchRange=map.getCamera().getState().distanceToTargetInMeters;
            }
            if(action==MotionEvent.ACTION_POINTER_DOWN)multi=true;
            if(!gesture&&(multi||action==MotionEvent.ACTION_MOVE&&
                    Math.hypot(event.getX()-downX,event.getY()-downY)>slop)){
                gesture=true;
                if(follow)setFollow(false);
                if(sim||drive){controller.explore();controller.down();}
            }
            if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
                long now=SystemClock.elapsedRealtime();
                if(gesture&&multi&&touchRange>0){
                    double range=map.getCamera().getState().distanceToTargetInMeters;
                    if(Math.abs(range/touchRange-1)>.03)rememberZoom(range);
                }
                controller.release(now);
                if(!follow&&(drive||sim)){
                    releasedAt=now;progressAtRelease=progress;
                    Log.i("EVPure","camera released multi="+multi+" progress="+Math.round(progress));
                }
                gesture=multi=false;
            }
            return false;
        });
        map.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(follow&&pos!=null)camera();});
        load();
        if(!precise())requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},1);
    }
    LinearLayout options, gauges;
    TextView menu, locator, eta, notice, soundButton, effectsButton, shadowButton, upNext;
    boolean sound=true,effects=true;
    void toggle(View v){v.setVisibility(v.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE);}
    void icon(TextView v,String name,int color,int size){
        v.setText("");v.setPadding(0,0,0,0);
        v.setCompoundDrawables(null,null,null,null);
        v.setForeground(new android.graphics.drawable.InsetDrawable(new Glyph(name,color,dp(size)),dp((48-size)/2.)));
    }
    TextView square(LinearLayout parent,String label,String name,Runnable task){
        TextView v=button(parent,"",task);v.setContentDescription(label);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(48),dp(48));
        lp.setMargins(0,dp(3),0,dp(3));v.setLayoutParams(lp);
        background(v,NAVY,21);icon(v,name,Color.WHITE,24);return v;
    }
    void layout(){
        panel=row(null,true);panel.setElevation(dp(5));background(panel,NAVY,24);
        panel.setPadding(dp(6),dp(2),dp(6),dp(2));
        place(panel,Gravity.TOP|Gravity.START,dp(384),14,0);
        LinearLayout field=row(panel,false);
        locator=square(field,"Điểm đã lưu và lịch sử","grid",()->{
            toggle(shortcuts);results.removeAllViews();query.clearFocus();
            getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(query.getWindowToken(),0);
        });
        locator.setBackground(null);icon(locator,"grid",GREEN,22);
        query=new EditText(this);query.setHint("Tìm điểm đến");query.setSingleLine();query.setTextSize(17);
        query.setTextColor(Color.WHITE);query.setHintTextColor(0xffc8d3e2);query.setBackground(null);
        query.setPadding(dp(8),0,dp(4),0);query.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        field.addView(query,new LinearLayout.LayoutParams(0,dp(46),1));
        TextView find=square(field,"Tìm","search",()->search(false));background(find,0xff205fea,21);
        query.setOnEditorActionListener((v,i,e)->{
            if(e==null||e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0)search(false);
            return true;
        });
        query.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(Editable s){
                int id=++searchId;results.removeAllViews();
                shortcuts.setVisibility(s.length()==0&&query.hasFocus()?View.VISIBLE:View.GONE);
                if(s.length()>=3&&query.hasFocus())ui.postDelayed(()->{if(id==searchId)search(true);},550);
            }
        });
        shortcuts=row(panel,false);
        int i=0;
        for(String name:new String[]{"Nhà","Công ty","Nơi lưu","Lịch sử"}){
            TextView v=button(shortcuts,name,()->saved(name,false));
            v.setTextSize(12);v.setMinHeight(dp(62));v.setCompoundDrawablePadding(dp(4));
            v.setCompoundDrawables(null,new Glyph(new String[]{"home","work","saved","history"}[i++],GREEN,dp(20)),null,null);
            v.setOnLongClickListener(x->{saved(name,true);return true;});
        }
        shortcuts.setVisibility(View.GONE);
        query.setOnFocusChangeListener((v,f)->{if(f&&query.length()==0)shortcuts.setVisibility(View.VISIBLE);});
        root.setFocusableInTouchMode(true);root.requestFocus();
        results=row(panel,true);
        guidance=row(null,false);background(guidance,NAVY,24);guidance.setElevation(dp(6));
        guidance.setPadding(dp(9),dp(9),dp(16),dp(9));
        arrowBadge=button(guidance,"",null);background(arrowBadge,CYAN,18);
        arrowBadge.setTextSize(37);arrowBadge.setTextColor(NAVY);
        arrowBadge.setLayoutParams(new LinearLayout.LayoutParams(dp(62),dp(62)));
        LinearLayout instructions=row(guidance,true);
        instructions.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        instructions.setPadding(dp(13),0,0,0);
        distanceBadge=new TextView(this);distanceBadge.setTextSize(25);distanceBadge.setTextColor(CYAN);
        distanceBadge.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        instructions.addView(distanceBadge,new LinearLayout.LayoutParams(-1,-2));
        banner=new TextView(this);banner.setTextSize(16);
        banner.setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));
        banner.setMaxLines(2);banner.setEllipsize(TextUtils.TruncateAt.END);banner.setTextColor(Color.WHITE);
        instructions.addView(banner,new LinearLayout.LayoutParams(-1,-2));
        upNext=new TextView(this);upNext.setTextSize(13);upNext.setMaxLines(1);
        upNext.setEllipsize(TextUtils.TruncateAt.END);upNext.setTextColor(0xff9fbcd1);
        upNext.setVisibility(View.GONE);instructions.addView(upNext,new LinearLayout.LayoutParams(-1,-2));
        laneStrip=new LaneStrip(this);instructions.addView(laneStrip,new LinearLayout.LayoutParams(-1,-2));
        place(guidance,Gravity.TOP|Gravity.START,dp(374),14,0);
        guidance.setVisibility(View.GONE);
        tools=row(null,true);place(tools,Gravity.END|Gravity.CENTER_VERTICAL,dp(52),0,0);tools.setElevation(dp(7));
        options=row(null,true);background(options,NAVY,22);options.setPadding(dp(6),dp(5),dp(6),dp(5));
        place(options,Gravity.END|Gravity.CENTER_VERTICAL,dp(222),0,0);
        ((FrameLayout.LayoutParams)options.getLayoutParams()).rightMargin=dp(74);
        options.setVisibility(View.GONE);options.setElevation(dp(10));
        menu=square(tools,"Cài đặt bản đồ","layers",()->toggle(options));
        followButton=square(tools,"Về xe","target",()->recenter(false));
        tilt=button(options,"Góc nhìn · 3D",()->{
            controller.extend(SystemClock.elapsedRealtime());three=!three;
            tilt.setText(three?"Góc nhìn · 3D":"Góc nhìn · 2D");refreshMenu();camera();
        });
        mode=button(options,"Tự động",()->{manualMode=(manualMode+1)%3;updateMode();});
        theme=button(options,"Bản đồ đêm",()->{if(!loading){day=!day;clearArrow();load();}});
        trafficButton=button(options,"Giao thông",()->{traffic=!traffic;features();draw();});
        soundButton=button(options,"Âm thanh",()->{sound=!sound;preferences();});
        effectsButton=button(options,"Hiệu ứng",()->{effects=!effects;preferences();});
        shadowButton=button(options,"Bóng đổ",()->{scheme.shadows=!scheme.shadows;if(ready&&!loading)scheme.shadows(map.getMapScene(),scheme.shadows);preferences();});
        ecoButton=button(options,"Tiết kiệm pin",()->{eco=!eco;preferences();});
        returnButton=button(options,"Tự về xe",()->{returnChoice=(returnChoice+1)%FollowController.IDLE_CHOICES.length;preferences();});
        sizeButton=button(options,"Cỡ xe",()->{sizeChoice=(sizeChoice+1)%(Track.CAR_SIZES.length+1);lastScale=-1;preferences();camera();});
        labButton=button(options,"So sánh 3D · A/B/C",this::openLab);
        offlineButton=button(options,"Bản đồ offline",this::offlinePanel);
        returnChoice=Math.floorMod(getPreferences(0).getInt("returnChoice",0),FollowController.IDLE_CHOICES.length);
        sizeChoice=Math.floorMod(getPreferences(0).getInt("carSize",0),Track.CAR_SIZES.length+1);
        eco=getPreferences(0).getBoolean("eco",false);
        sound=getPreferences(0).getBoolean("sound",true);effects=getPreferences(0).getBoolean("effects",true);
        scheme.shadows=getPreferences(0).getBoolean("shadows",false);
        preferences();
        bottom=row(null,true);background(bottom,NAVY,22);bottom.setElevation(dp(6));
        bottom.setPadding(dp(6),dp(5),dp(6),dp(5));
        place(bottom,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL,-2,0,14);
        summary=row(bottom,true);
        eta=button(summary,"",null);eta.setBackground(null);eta.setTextColor(CYAN);
        eta.setTextSize(17);eta.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        eta.setPadding(0,0,0,0);eta.setMinHeight(dp(23));eta.setMaxLines(1);eta.setVisibility(View.GONE);
        status=button(summary,"Đang mở HERE",null);
        status.setBackground(null);status.setTextSize(13);status.setMinHeight(dp(24));status.setMaxLines(1);
        status.setEllipsize(TextUtils.TruncateAt.END);status.setTextColor(0xffd1e0ed);
        routeRetry=button(summary,"Thử lại",()->{
            if(destination==null||drive||sim)return;
            if(origin()==null){note("Đang chờ GPS chính xác");return;}
            diagnostic(RuntimeHealth.Event.RETRY);
            route(origin());
        });
        routeRetry.setVisibility(View.GONE);
        trip=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        trip.setProgressTintList(android.content.res.ColorStateList.valueOf(CYAN));trip.setMax(1000);
        summary.addView(trip,new LinearLayout.LayoutParams(-1,dp(4)));trip.setVisibility(View.GONE);
        choices=row(bottom,false);actions=row(bottom,false);
        simButton=button(actions,"▶ Thử",this::simulate);
        rateButton=button(actions,"1×",()->{rate=rate>=16?1:rate*2;rateButton.setText(rate+"×");});
        go=button(actions,"Bắt đầu",this::startGps);go.setTextColor(NAVY);background(go,GREEN,15);
        TextView cancel=button(actions,"Hủy",this::clear);cancel.setTextColor(0xffffb6b0);
        rateButton.setTextColor(CYAN);actions.setVisibility(View.GONE);
        gauges=row(null,false);gauges.setElevation(dp(5));gauges.setPadding(dp(6),dp(5),dp(9),dp(5));
        background(gauges,NAVY,27);place(gauges,Gravity.BOTTOM|Gravity.START,-2,0,16);
        speed=new TextView(this);speed.setGravity(Gravity.CENTER);speed.setTextColor(Color.WHITE);
        speed.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);speed.setTextSize(26);
        gauges.addView(speed,new LinearLayout.LayoutParams(dp(69),dp(60)));
        limit=new TextView(this);limit.setGravity(Gravity.CENTER);limit.setTextSize(20);limit.setTextColor(0xff0b1622);
        limit.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);limit.setText("–");
        GradientDrawable circle=new GradientDrawable();circle.setShape(GradientDrawable.OVAL);
        circle.setStroke(dp(5),0xffed3444);circle.setColor(Color.WHITE);limit.setBackground(circle);
        gauges.addView(limit,new LinearLayout.LayoutParams(dp(54),dp(54)));
        notice=button(row(null,false),"",null);
        LinearLayout strip=(LinearLayout)notice.getParent();
        place(strip,Gravity.TOP|Gravity.CENTER_HORIZONTAL,-2,15,0);strip.setElevation(dp(7));
        notice.setVisibility(View.GONE);notice.setMinHeight(dp(35));
        netChip=new TextView(this);netChip.setTextSize(13);netChip.setTextColor(0xffffe2b0);
        netChip.setPadding(dp(12),dp(6),dp(12),dp(6));background(netChip,0xf0413016,14);netChip.setVisibility(View.GONE);
        place(netChip,Gravity.TOP|Gravity.END,-2,14,0);netChip.setElevation(dp(8));
        gpsChip=new TextView(this);gpsChip.setTextSize(13);gpsChip.setTextColor(0xffdbe7f3);
        gpsChip.setPadding(dp(12),dp(6),dp(12),dp(6));background(gpsChip,0xf0243447,14);gpsChip.setVisibility(View.GONE);
        place(gpsChip,Gravity.TOP|Gravity.END,-2,56,0);gpsChip.setElevation(dp(8));
        setFollow(true);
        root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(r-l!=or-ol||b-t!=ob-ot)fitHud();});
        root.getViewTreeObserver().addOnGlobalLayoutListener(this::placeWatermark);
        fitHud();
    }
    void preferences(){
        getPreferences(0).edit().putBoolean("sound",sound).putBoolean("effects",effects).putBoolean("shadows",scheme.shadows).putBoolean("eco",eco).putInt("returnChoice",returnChoice).putInt("carSize",sizeChoice).apply();
        sizeButton.setText(metricCar()?"Cỡ xe · theo mét":"Cỡ xe · "+Math.round(Track.carSize(sizeChoice)*100)+"%");
        controller.idleMs=FollowController.choice(returnChoice);
        returnButton.setText("Tự về xe · "+controller.idleMs/1000+" s");
        frameRate();
        shadowButton.setText(SceneStyle.EMULATOR?"Bóng đổ · Máy ảo":scheme.shadows?"Bóng đổ · Bật":"Bóng đổ · Tắt");
        shadowButton.setEnabled(!SceneStyle.EMULATOR);shadowButton.setAlpha(SceneStyle.EMULATOR?.5f:1f);refreshMenu();
        soundButton.setText(sound?"Âm thanh · Bật":"Âm thanh · Tắt");
        effectsButton.setText(effects?"Hiệu ứng · Bật":"Hiệu ứng · Tắt");
    }
    boolean eco;
    int returnChoice, sizeChoice;
    /** R33: "theo mét" draws the car at the real VF7 width (1.89 m) at the camera target. */
    boolean metricCar(){return sizeChoice==Track.CAR_SIZES.length;}
    /** Pixels per metre sideways at the camera target (no foreshortening), NaN if unknown. */
    double pxPerMetre(){
        if(pos==null)return Double.NaN;
        double a=Math.toRadians(heading+90),d=1./111320;
        var p0=map.geoToViewCoordinates(pos);
        var p1=map.geoToViewCoordinates(new GeoCoordinates(pos.latitude+d*Math.cos(a),pos.longitude+d*Math.sin(a)/Math.cos(Math.toRadians(pos.latitude))));
        return p0==null||p1==null?Double.NaN:Math.hypot(p1.x-p0.x,p1.y-p0.y);
    }
    TextView ecoButton, returnButton, sizeButton, labButton, offlineButton, netChip, gpsChip;
    /** R34: the map opens this long after the scene loads even without a GPS fix (no Internet needed: cache). */
    static final long NO_FIX_REVEAL_MS=2500;
    /** Last good fix kept across process restarts (wall clock time), shown with its age; never fed to Track. */
    double[] lastKnown(){
        var prefs=getPreferences(0);
        double[] best=null;
        if(prefs.contains("lastLat"))best=new double[]{Double.longBitsToDouble(prefs.getLong("lastLat",0)),Double.longBitsToDouble(prefs.getLong("lastLon",0)),prefs.getLong("lastAt",0),0};
        if(gps!=null&&precise()){
            for(String provider:new String[]{LocationManager.GPS_PROVIDER,LocationManager.NETWORK_PROVIDER,"fused"}){
                try{
                    Location l=gps.getLastKnownLocation(provider);
                    if(l!=null&&(best==null||l.getTime()>best[2]))best=new double[]{l.getLatitude(),l.getLongitude(),l.getTime(),1};
                }catch(SecurityException|IllegalArgumentException ignored){}
            }
        }
        return best;
    }
    long lastSavedFix;
    void rememberFix(GeoCoordinates g){
        long now=System.currentTimeMillis();
        if(now-lastSavedFix<15000)return;
        lastSavedFix=now;
        getPreferences(0).edit().putLong("lastLat",Double.doubleToLongBits(g.latitude)).putLong("lastLon",Double.doubleToLongBits(g.longitude)).putLong("lastAt",now).apply();
    }
    static String age(long ms){
        long m=Math.max(0,ms)/60000;
        return m<1?"vừa xong":m<60?m+" phút trước":m<48*60?(m/60)+" giờ trước":(m/1440)+" ngày trước";
    }
    GeoCoordinates staleOrigin;
    /** Cold start without GPS (and possibly without Internet): show the map at the last known position. */
    void openWithoutFix(){
        if(isDestroyed()||!ready||fresh()||curtain.getVisibility()!=View.VISIBLE||sim)return;
        double[] last=lastKnown();
        curtain.setVisibility(View.GONE);
        if(last!=null){
            staleOrigin=new GeoCoordinates(last[0],last[1]);
            map.getCamera().lookAt(staleOrigin,new GeoOrientationUpdate(0.,0.),new MapMeasure(MapMeasure.Kind.DISTANCE_IN_METERS,1800));
        }
        Log.i("EVPure","coldstart open noFix lastKnown="+(last==null?"none":String.format(Locale.US,"%.5f,%.5f ageMs=%d src=%s",last[0],last[1],System.currentTimeMillis()-(long)last[2],last[3]==0?"app":"system"))+" offline="+offline()+" launchMs="+(SystemClock.elapsedRealtime()-launchMs));
        gpsChip();
    }
    void gpsChip(){
        if(gpsChip==null||isDestroyed())return;
        ui.removeCallbacks(gpsTick);
        if(fresh()||sim&&!drive){gpsChip.setVisibility(View.GONE);return;}
        if(curtain.getVisibility()==View.VISIBLE){gpsChip.setVisibility(View.GONE);ui.postDelayed(gpsTick,1000);return;}
        double[] last=lastKnown();
        String text="Chưa có GPS · "+(last==null?"chưa có vị trí cuối":"vị trí cuối "+age(System.currentTimeMillis()-(long)last[2]));
        if(!TextUtils.equals(text,gpsChip.getText())){gpsChip.setText(text);Log.i("EVPure","coldstart chip="+text);}
        gpsChip.setVisibility(View.VISIBLE);
        ui.postDelayed(gpsTick,1000);
    }
    final Runnable gpsTick=this::gpsChip;
    /** R32: HERE Explore 4.28.2 has no MapDownloader/offline search/offline routing (docs/R31_LANE_OFFLINE_AUDIT.md).
     *  What it has: an online tile cache and SDKNativeEngine.setOfflineMode (render from cache only). */
    boolean cacheOnly;
    String cachePath;
    android.app.AlertDialog offlineDialog;
    android.net.ConnectivityManager.NetworkCallback netWatch;
    void clearCacheIfRequested(){
        var prefs=getPreferences(0);
        String path=prefs.getString("cachePath",null);
        if(!prefs.getBoolean("clearCache",false)||TextUtils.isEmpty(path))return;
        long[] freed={0,0};deleteTree(new File(path),freed);
        prefs.edit().putBoolean("clearCache",false).apply();
        Log.i("EVPure","offline cacheCleared bytes="+freed[0]+" files="+freed[1]+" path="+path);
        ui.post(()->note("Đã xóa cache bản đồ ("+mb(freed[0])+")"));
    }
    static void deleteTree(File f,long[] freed){
        File[] list=f.listFiles();
        if(list!=null)for(File c:list)deleteTree(c,freed);
        long n=f.isFile()?f.length():0;
        if(f.delete()&&n>0){freed[0]+=n;freed[1]++;}
    }
    static long size(File f){
        if(f.isFile())return f.length();
        long t=0;File[] list=f.listFiles();if(list!=null)for(File c:list)t+=size(c);return t;
    }
    static String mb(long bytes){return String.format(Locale.US,"%.1f MB",bytes/1048576.);}
    void offlineStart(){
        var engine=SDKNativeEngine.getSharedInstance();
        var opts=engine.getOptions();
        // An empty SDKOptions.cachePath means HERE's default: <app cache dir>/v1 (measured on VF7).
        cachePath=TextUtils.isEmpty(opts.cachePath)?new File(getCacheDir(),"v1").getAbsolutePath():opts.cachePath;
        cacheOnly=getPreferences(0).getBoolean("cacheOnly",false);
        getPreferences(0).edit().putString("cachePath",cachePath).apply();
        if(cacheOnly)engine.setOfflineMode(true);
        Log.i("EVPure","offline start cacheOnly="+cacheOnly+" cacheLimitBytes="+opts.cacheSizeInBytes+" sdkOffline="+engine.isOfflineMode()+" path="+cachePath);
        try{
            var cm=getSystemService(android.net.ConnectivityManager.class);
            netWatch=new android.net.ConnectivityManager.NetworkCallback(){
                @Override public void onAvailable(android.net.Network n){ui.post(Drive.this::networkChip);}
                @Override public void onLost(android.net.Network n){ui.postDelayed(Drive.this::networkChip,300);}
                @Override public void onCapabilitiesChanged(android.net.Network n,android.net.NetworkCapabilities c){ui.post(Drive.this::networkChip);}
            };
            cm.registerDefaultNetworkCallback(netWatch);
        }catch(RuntimeException e){Log.w("EVPure","network callback "+e);}
    }
    /** Always-visible state when the map cannot fetch new tiles: never pretend data is live. */
    void networkChip(){
        if(netChip==null||isDestroyed())return;
        boolean lost=offline();
        reconnected();
        String text=cacheOnly?"OFFLINE · chỉ bản đồ đã lưu":lost?"Mất mạng · bản đồ đã lưu, không traffic":null;
        netChip.setVisibility(text==null?View.GONE:View.VISIBLE);
        if(text!=null&&!TextUtils.equals(text,netChip.getText())){netChip.setText(text);Log.i("EVPure","offline chip="+text);}
    }
    void offlinePanel(){
        options.setVisibility(View.GONE);
        var engine=SDKNativeEngine.getSharedInstance();
        long limit=engine==null?0:engine.getOptions().cacheSizeInBytes;
        android.app.AlertDialog[] box={null};
        Runnable fill=()->network.execute(()->{
            long used=cachePath==null?0:size(new File(cachePath));
            String msg="Đã lưu trên máy: "+mb(used)+(limit>0?" / giới hạn "+mb(limit):"")+"\n"
                +"Mạng: "+(offline()?"không có":"có")+" · Chế độ: "+(cacheOnly?"chỉ dùng bản đồ đã lưu":"online, tự lưu vùng đã xem")+"\n\n"
                +"HERE SDK Explore 4.28.2 không có tải vùng/tỉnh, tìm kiếm offline, định tuyến offline. "
                +"Cần HERE Navigate + giấy phép (BLOCKER, không mua credits). Vì không tải vùng nên Wi-Fi-only, tiến độ, cập nhật vùng chưa áp dụng.\n"
                +"Bản đồ offline hiện chỉ gồm các khu vực đã xem khi có mạng.";
            Log.i("EVPure","offline panel usedBytes="+used+" limitBytes="+limit+" cacheOnly="+cacheOnly+" network="+!offline());
            ui.post(()->{if(box[0]!=null&&box[0].isShowing())box[0].setMessage(msg);});
        });
        offlineDialog=box[0]=new android.app.AlertDialog.Builder(this)
            .setTitle("Bản đồ offline (HERE Explore)")
            .setMessage("Đang đo dung lượng…")
            .setPositiveButton(cacheOnly?"Tắt chỉ-offline":"Chỉ dùng bản đồ đã lưu",(d,w)->setCacheOnly(!cacheOnly))
            .setNeutralButton("Xóa bản đồ đã lưu",(d,w)->{
                getPreferences(0).edit().putBoolean("clearCache",true).apply();
                Log.i("EVPure","offline clear requested");
                note("Sẽ xóa khi mở lại app (HERE đang dùng cache)");
            })
            .setNegativeButton("Đóng",null).show();
        fill.run();
    }
    void setCacheOnly(boolean on){
        cacheOnly=on;getPreferences(0).edit().putBoolean("cacheOnly",on).apply();
        var engine=SDKNativeEngine.getSharedInstance();if(engine!=null)engine.setOfflineMode(on);
        Log.i("EVPure","offline cacheOnly="+on+" sdkOffline="+(engine!=null&&engine.isOfflineMode()));
        refreshMenu();networkChip();
        note(on?"Chỉ dùng bản đồ đã lưu: không tải mới, không traffic":"Bản đồ online");
    }
    /** R31: A/B/C comparison opened from the main menu, in this task (Back returns here). Same HERE route
     *  (current route if one is set, else the pilot Nguyen Huu Canh -> Vu Tong Phan), same replay position and
     *  camera range. The Lab is simulation-only: C is a labelled DEMO and never drives real guidance. */
    void openLab(){
        options.setVisibility(View.GONE);
        android.content.Intent i=new android.content.Intent(this,Lab3D.class);
        i.putExtra("fromDrive","yes");
        if(destination!=null&&points!=null&&!points.isEmpty()){
            GeoCoordinates a=points.get(0);
            i.putExtra("from",a.latitude+","+a.longitude);i.putExtra("to",destination.latitude+","+destination.longitude);
            i.putExtra("routeName",TextUtils.isEmpty(query.getText())?"Tuyến đang chọn":query.getText().toString());
            if(selected<routes.size()){Lab3D.shared=routes.get(selected);i.putExtra("sharedRoute","yes");}
            if((sim||drive)&&progress>0)i.putExtra("seek",String.valueOf(Math.round(progress)));
            if(sim)i.putExtra("rate",String.valueOf(rate));
        }
        if(map!=null){double r=map.getCamera().getState().distanceToTargetInMeters;if(r>=40&&r<=400)i.putExtra("range",String.valueOf(Math.round(r)));}
        if(!day)i.putExtra("night","yes");
        if(traffic)i.putExtra("traffic","yes");
        i.putExtra("mode",getPreferences(0).getString("labMode","A"));
        if(sim&&!paused){paused=true;simButton.setText("▶ Tiếp");}
        Log.i("EVPure","lab open route="+(destination!=null&&points!=null)+" seek="+i.getStringExtra("seek"));
        startActivity(i);
    }
    LaneStrip laneStrip;
    /** R18 lane extension point; the shipping source never reports lanes. */
    Lanes.Source laneSource=Lanes.Source.NONE;
    void sampleThermal(long now){
        int status=-1;
        if(Build.VERSION.SDK_INT>=29){
            try{status=getSystemService(PowerManager.class).getCurrentThermalStatus();}
            catch(RuntimeException ignored){ /* unsupported service */ }
        }
        health.sample(status,now);
        frameRate();
    }
    void diagnostic(RuntimeHealth.Event event){
        Log.i("EVHealth",health.diagnostic(event,eco,gpsPanel==null?-1:gpsPanel.state,drive,sim,routeCalls));
    }
    /** Thermal limiting is temporary. Never overwrite the user's battery preference. */
    void frameRate(){
        if(map==null)return;
        int fps=health.cap(eco);
        if(ecoButton!=null){
            String label=eco?"Tiết kiệm pin · 30 FPS":health.limited?"Giảm nhiệt · 30 FPS":"Tiết kiệm pin · Tắt";
            if(!TextUtils.equals(label,ecoButton.getText()))ecoButton.setText(label);
        }
        if(appliedCap==fps)return;
        map.setFrameRate(fps);
        appliedCap=fps;
        Log.i("EVPure","frameRate="+fps);
    }
    int watermarkLift=-1;
    /** R15.0: HERE attribution must stay visible. Lift it above the bottom dock when they overlap. */
    void placeWatermark(){
        if(map==null||map.getWidth()==0)return;
        var size=map.getWatermarkSize();
        double w=size==null?dp(60):size.width;
        int lift=0;
        if(bottom.getVisibility()==View.VISIBLE&&bottom.getHeight()>0&&bottom.getRight()>map.getWidth()-w-dp(16))
            lift=map.getHeight()-bottom.getTop()+dp(6);
        if(lift==watermarkLift)return;
        watermarkLift=lift;
        map.setWatermarkLocation(new com.here.sdk.core.Anchor2D(1,1),new Point2D(-dp(10),-dp(10)-lift));
        Log.i("EVPure","watermark lift="+lift);
    }
    /** R15.0: one icon per setting; active states use the navigation cyan. */
    void refreshMenu(){
        if(shadowButton==null||ecoButton==null)return;
        menuIcon(tilt,"view3d",three);
        menuIcon(mode,"camera",manualMode!=0);
        menuIcon(theme,"theme",!day);
        menuIcon(trafficButton,"traffic",traffic);
        menuIcon(soundButton,"sound",sound);
        menuIcon(effectsButton,"effects",effects);
        menuIcon(shadowButton,"shadow",scheme.shadows&&!SceneStyle.EMULATOR);
        menuIcon(ecoButton,"eco",eco);
        if(returnButton!=null)menuIcon(returnButton,"target",returnChoice!=0);
        if(sizeButton!=null)menuIcon(sizeButton,"car",sizeChoice!=2);
        if(labButton!=null)menuIcon(labButton,"view3d",false);
        if(offlineButton!=null)menuIcon(offlineButton,"layers",cacheOnly);
    }
    void menuIcon(TextView v,String glyph,boolean on){
        v.setCompoundDrawables(new Glyph(glyph,on?CYAN:0xffc3d3e5,dp(20)),null,null,null);
        v.setCompoundDrawablePadding(dp(11));v.setTextColor(on?Color.WHITE:0xffd6e2ee);
        v.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);v.setPadding(dp(12),dp(3),dp(8),dp(3));
    }
    void fitHud(){
        int w=root.getWidth()>0?root.getWidth():getResources().getDisplayMetrics().widthPixels;
        int h=root.getHeight()>0?root.getHeight():getResources().getDisplayMetrics().heightPixels;
        boolean moving=drive||sim,wide=w>=dp(820),shortView=h<dp(480)&&w>h;
        int max=w-dp(28);
        panel.getLayoutParams().width=Math.min(max,dp(376));
        guidance.getLayoutParams().width=Math.min(max,dp(366));
        bottom.setOrientation(drive||wide&&sim?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        boolean horizontal=bottom.getOrientation()==LinearLayout.HORIZONTAL;
        summary.setLayoutParams(new LinearLayout.LayoutParams(horizontal?0:-1,-2,horizontal?1:0));
        actions.setLayoutParams(new LinearLayout.LayoutParams(horizontal?(drive?dp(66):dp(304)):-1,-2));
        eta.setVisibility(moving?View.VISIBLE:View.GONE);
        bottom.getLayoutParams().width=Math.min(max,dp(moving?(sim?(wide?604:424):392):routes.isEmpty()?184:510));
        if(shortView)bottom.getLayoutParams().width=Math.min(w-dp(166),dp(wide&&sim?604:430));
        // R18/R21: the menu has 9 rows; on short landscape phones (411 dp) shrink rows so the last one stays visible.
        int rows=Math.max(1,options.getChildCount());
        int row=Math.max(30,Math.min(44,(int)((h/getResources().getDisplayMetrics().density-64)/rows)-6));
        for(int i=0;i<options.getChildCount();i++)((TextView)options.getChildAt(i)).setMinHeight(dp(row));
        FrameLayout.LayoutParams dock=(FrameLayout.LayoutParams)bottom.getLayoutParams();
        dock.leftMargin=shortView?dp(144):dp(10);
        dock.rightMargin=dp(10);
        ((FrameLayout.LayoutParams)gauges.getLayoutParams()).bottomMargin=dp(wide||shortView?18:moving?(sim?138:92):routes.isEmpty()?16:172);
        gauges.setVisibility(!moving&&!routes.isEmpty()&&!wide?View.GONE:View.VISIBLE);
        if(w<dp(480)){
            float scale=Math.max(.78f,w/(float)dp(460));
            gauges.setPivotX(0);gauges.setPivotY(dp(70));gauges.setScaleX(scale);gauges.setScaleY(scale);
        }else{gauges.setScaleX(1);gauges.setScaleY(1);}
        // R18: centred notices clear the search/turn panel (≈ 390 dp from the left) only on very wide screens.
        ((FrameLayout.LayoutParams)((View)notice.getParent()).getLayoutParams()).topMargin=dp(w>=dp(1100)?18:126);
        root.requestLayout();panel.requestLayout();bottom.requestLayout();guidance.requestLayout();gauges.requestLayout();
    }
    boolean badgeDone;
    void guide(String message,long left){
        String arrow=message.startsWith("↰")||message.startsWith("↱")||message.startsWith("↶")||message.startsWith("✓")?message.substring(0,1):"";
        String label=arrow.isEmpty()?message:message.substring(1).trim();
        arrowBadge.setVisibility(arrow.isEmpty()?View.GONE:View.VISIBLE);
        if(!arrow.isEmpty())label=label.replace("Rẽ trái sang đường ","Rẽ trái · ").replace("Rẽ phải sang đường ","Rẽ phải · ");
        boolean done=arrow.equals("✓");
        if(done!=badgeDone){badgeDone=done;background(arrowBadge,done?GREEN:CYAN,18);}
        arrowBadge.setText(arrow);
        distanceBadge.setVisibility(left<0?View.GONE:View.VISIBLE);
        if(left>=0)distanceBadge.setText(left>=1000?String.format(Locale.US,"%.1f km",left/1000.):left+" m");
        if(!TextUtils.equals(banner.getText(),label))banner.setText(label);
    }
    void load(){
        loading=true;scenes++;
        map.getMapScene().loadScene(day?MapScheme.NORMAL_DAY:MapScheme.NORMAL_NIGHT,error->{
            if(isDestroyed())return;
            loading=false;
            if(error!=null){
                if(!ready){waiting.setText("Không tải được bản đồ HERE  ·  Thử lại");waiting.setOnClickListener(v->{if(!loading)load();});}
                note("Không tải được bản đồ HERE");return;
            }
            boolean initial=!ready;ready=true;rearImage();scheme.apply(map.getMapScene(),day,drive||sim||poiGate.hidden);scheme.buildings(map.getMapScene(),!footprints);features();theme.setText(day?"Bản đồ · Ngày":"Bản đồ · Đêm");refreshMenu();
            if(follow&&pos!=null)camera();
            if(initial){diagnostic(RuntimeHealth.Event.LOAD);reveal();ui.postDelayed(this::openWithoutFix,NO_FIX_REVEAL_MS);}
            if(!routes.isEmpty())draw();
        });
    }
    void features(){
        if(!ready)return;
        MapScene scene=map.getMapScene();
        if(traffic)scene.enableFeatures(Collections.singletonMap(MapFeatures.TRAFFIC_INCIDENTS,MapFeatureModes.TRAFFIC_INCIDENTS_ALL));
        else scene.disableFeatures(Collections.singletonList(MapFeatures.TRAFFIC_INCIDENTS));
        if(traffic)scene.enableFeatures(Collections.singletonMap(MapFeatures.TRAFFIC_FLOW,MapFeatureModes.TRAFFIC_FLOW_WITH_FREE_FLOW));
        else scene.disableFeatures(Collections.singletonList(MapFeatures.TRAFFIC_FLOW));
        trafficButton.setText(traffic?"Giao thông · Bật":"Giao thông · Tắt");refreshMenu();
    }
    void saved(String name,boolean write){
        var prefs=getPreferences(0);
        if(write&&!name.equals("Lịch sử")){
            if(destination==null){note("Chọn điểm đến rồi giữ nút để lưu");return;}
            prefs.edit().putString(name,prefs.getString("Lịch sử","")).apply();note("Đã lưu "+name);return;
        }
        try{
            JSONArray a=new JSONArray(prefs.getString(name,""));
            select(a.getString(0),new GeoCoordinates(a.getDouble(1),a.getDouble(2)));
        }catch(Exception e){note("Chưa lưu điểm đến");}
    }
    boolean offline(){
        if(cacheOnly)return true;
        try{
            var cm=getSystemService(android.net.ConnectivityManager.class);
            var net=cm.getActiveNetwork();
            if(net==null)return true;
            var caps=cm.getNetworkCapabilities(net);
            return caps!=null&&!caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET);
        }catch(RuntimeException ignored){return false;} // Let HERE decide if the service is unavailable.
    }
    void search(boolean suggest){
        final String q=query.getText().toString().trim();
        if(!ready||q.length()<2)return;
        final GeoCoordinates at=lastFix!=null?lastFix:map.getCamera().getState().targetCoordinates;
        int id=++searchId;
        if(offline()){
            diagnostic(RuntimeHealth.Event.OFFLINE);
            if(!suggest)note("Mất kết nối mạng · Thử tìm lại khi có mạng");
            return;
        }
        if(suggest)suggestCalls++;else searchCalls++;
        network.execute(()->{
            javax.net.ssl.HttpsURLConnection c=null;
            try{
                String kind=suggest?"autosuggest":"discover";
                URL url=new URL("https://"+kind+".search.hereapi.com/v1/"+kind+"?at="+at.latitude+","+at.longitude+
                    "&in=countryCode:VNM&lang=vi-VN&limit=4&q="+URLEncoder.encode(q,"UTF-8")+"&apiKey="+BuildConfig.HERE_WEB);
                c=(javax.net.ssl.HttpsURLConnection)url.openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(8000);c.setReadTimeout(10000);
                StringBuilder buf=new StringBuilder();
                try(BufferedReader br=new BufferedReader(new InputStreamReader(c.getInputStream(),"UTF-8"))){
                    String line;while((line=br.readLine())!=null)buf.append(line);
                }
                JSONArray items=new JSONObject(buf.toString()).getJSONArray("items");
                ui.post(()->{
                    if(id!=searchId||isDestroyed())return;
                    results.removeAllViews();
                    for(int i=0;i<items.length();i++){
                        JSONObject item=items.optJSONObject(i);
                        JSONArray access=item.optJSONArray("access");
                        JSONObject point=access==null?null:access.optJSONObject(0);
                        if(point==null)point=item.optJSONObject("position");
                        String name=item.optString("title");
                        GeoCoordinates p=point==null?null:new GeoCoordinates(point.optDouble("lat"),point.optDouble("lng"));
                        String sub=item.optJSONObject("address")==null?"":item.optJSONObject("address").optString("label");
                        TextView entry=button(results,name+"  ·  "+sub,()->{
                            if(p==null){query.setText(name);search(false);}else select(name,p);
                        });
                        entry.setMaxLines(2);entry.setEllipsize(TextUtils.TruncateAt.END);
                    }
                    if(items.length()==0&&!suggest)note("Không có kết quả HERE");
                });
            }catch(Exception e){ui.post(()->{
                if(id!=searchId||isDestroyed())return;
                diagnostic(RuntimeHealth.Event.SEARCH_FAILED);
                if(!suggest)note("Không kết nối được tìm kiếm HERE");
            });}
            finally{if(c!=null)c.disconnect();}
        });
    }
    /** Route origin: the fresh fix, or (R34, preview and simulation only) the last known position. */
    GeoCoordinates origin(){
        if(fresh())return lastFix;
        if(staleOrigin==null){double[] last=lastKnown();if(last!=null)staleOrigin=new GeoCoordinates(last[0],last[1]);}
        return staleOrigin;
    }
    void select(String name,GeoCoordinates target){
        if(origin()==null){note("Chưa có GPS và chưa có vị trí cuối");return;}
        if(!fresh())note("Chưa có GPS: tuyến từ vị trí cuối, chỉ để xem và mô phỏng");
        query.clearFocus();query.setText(name);searchId++;results.removeAllViews();
        getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(query.getWindowToken(),0);
        destination=target;destinationPin();autoRetries=0;
        try{getPreferences(0).edit().putString("Lịch sử",new JSONArray().put(name).put(target.latitude).put(target.longitude).toString()).apply();}catch(Exception ignored){}
        
        route(origin());
    }
    void failedPreview(){
        boolean lost=offline();
        diagnostic(lost?RuntimeHealth.Event.OFFLINE:RuntimeHealth.Event.ROUTE_FAILED);
        status.setText(cacheOnly?"Bản đồ đã lưu · không định tuyến offline":lost?"Mất kết nối mạng":"Không có tuyến HERE");
        routeRetry.setVisibility(View.VISIBLE);
        fitHud();
        // R34: one automatic retry when HERE fails while the network is up (e.g. just after reconnecting).
        if(!lost&&autoRetries<1&&destination!=null&&!drive&&!sim){
            autoRetries++;int ticket=generation;
            ui.postDelayed(()->{if(ticket==generation&&routeRetry.isShown()&&origin()!=null){Log.i("EVPure","route autoRetry");route(origin());}},3000);
        }
    }
    int autoRetries;
    boolean wasOffline;
    /** R34: when the network comes back and a preview failed, retry once by itself (the user can still tap Thử lại). */
    void reconnected(){
        boolean lost=offline();
        if(wasOffline&&!lost&&routeRetry!=null&&routeRetry.isShown()&&destination!=null&&!drive&&!sim&&origin()!=null){
            int ticket=generation;
            ui.postDelayed(()->{if(ticket==generation&&routeRetry.isShown()&&!offline()){Log.i("EVPure","route reconnectRetry");route(origin());}},1500);
        }
        wasOffline=lost;
    }
    void route(GeoCoordinates origin){
        routeRetry.setVisibility(View.GONE);
        if(!routes.isEmpty()){routes=Collections.emptyList();draw();actions.setVisibility(View.GONE);choices.removeAllViews();}
        bottom.setVisibility(View.VISIBLE);shortcuts.setVisibility(View.GONE);
        int ticket=++generation;
        if(offline()){failedPreview();return;}
        status.setText("Đang tính tuyến HERE…");routeCalls++;
        RoutingOptions opts=RoutingOptions.fromDefaultParameterConfiguration();
        opts.routeOptions.alternatives=2;opts.routeOptions.optimizationMode=OptimizationMode.FASTEST;
        opts.transportSpecification.transportMode=com.here.sdk.transport.TransportMode.CAR;
        opts.textOptions.language=com.here.sdk.core.LanguageCode.VI_VN;
        engine.calculateRoute(Arrays.asList(new Waypoint(origin),new Waypoint(destination)),opts,(CalculateRouteCallback)(err,list)->{
            if(ticket!=generation||isDestroyed())return;
            if(err!=null||list==null||list.isEmpty()){failedPreview();return;}
            diagnostic(RuntimeHealth.Event.ROUTE_OK);autoRetries=0;
            routes=list;selected=0;routedAt=SystemClock.elapsedRealtime();
            Log.i("EVPure","route requested=3 received="+routes.size());
            choices.removeAllViews();
            for(int i=0;i<Math.min(3,routes.size());i++){
                final int index=i;Route r=routes.get(i);
                long delay=r.getTrafficDelay().getSeconds()/60;
                RouteAudit audit=audit(r);
                Log.i("EVPure",String.format(Locale.US,"route %d lengthM=%d main=%s alleyM=%.0f snapM=%.1f",i,r.getLengthInMeters(),audit.main(),audit.alley,audit.snap));
                TextView b=button(choices,String.format(Locale.US,"Tuyến %d  ·  %d phút%s\n%s",i+1,(r.getDuration().getSeconds()+59)/60,
                    delay>=1?"  ·  kẹt +"+delay+"'":"",audit.card()),()->choose(index));
                b.setMaxLines(3);b.setEllipsize(TextUtils.TruncateAt.END);
                b.setIncludeFontPadding(false);b.setTextSize(13);
                b.setTextColor(i==0?CYAN:0xffc3d3e5);
            }
            choose(0);
            // R23: the origin is outside the HERE road graph (new road, private yard). Say so; keep HERE's route.
            String snapped=audit(routes.get(0)).snapNotice();
            if(snapped!=null)announce(snapped,false);
        });
    }
    /** R23: main road, alley metres and origin snap of a HERE route, from its own span data. */
    static RouteAudit audit(Route r){
        RouteAudit a=new RouteAudit();
        for(Section s:r.getSections())for(Span span:s.getSpans()){
            var names=span.getStreetNames();var fc=span.getFunctionalRoadClass();
            a.add(names==null?null:names.getDefaultValue(),span.getLengthInMeters(),fc==null?0:fc.ordinal()+1);
        }
        var dep=r.getSections().get(0).getDeparturePlace();
        if(dep!=null&&dep.originalCoordinates!=null&&dep.mapMatchedCoordinates!=null)
            a.origin(dep.originalCoordinates.latitude,dep.originalCoordinates.longitude,dep.mapMatchedCoordinates.latitude,dep.mapMatchedCoordinates.longitude);
        return a;
    }
    final Assistance alerts=new Assistance();
    final TreeMap<Integer,Boolean> motorways=new TreeMap<>();
    final Set<Integer> junctions=new HashSet<>();
    boolean routing, arrived, nearMotorway;
    // A new bearing can put a facade between the camera and an unmatched fix.
    // Stay on HERE footprints until the vehicle has travelled along a reliable match.
    boolean footprints;
    double stableFrom=Double.NaN;
    void updateBuildings(){
        if(!onRoute){
            footprints=true;stableFrom=Double.NaN;
        }else if(footprints){
            if(!Double.isFinite(stableFrom)||accuracy>18)stableFrom=matched;
            else if(matched-stableFrom>38)footprints=false;
        }
        if(ready&&!loading)scheme.buildings(map.getMapScene(),!footprints);
    }
    double junctionTarget,junctionBlend;
    long keepZoomUntil;
    int lastSign;
    String lastRoad="";
    android.media.ToneGenerator tone;
    void signal(boolean warning){
        if(!sound||!alerts.tone(SystemClock.elapsedRealtime()))return;
        try{
            if(tone==null)tone=new android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC,45);
            tone.startTone(warning?android.media.ToneGenerator.TONE_PROP_NACK:android.media.ToneGenerator.TONE_PROP_BEEP,160);
        }catch(RuntimeException e){Log.w("EVPure","No tone output");}
    }
    final Runnable hideNotice=()->notice.setVisibility(View.GONE);
    void announce(String message,boolean warning){
        ui.removeCallbacks(hideNotice);
        notice.setText(message);notice.setTextColor(warning?0xffffc4ba:GREEN);
        background(notice,warning?0xff75292d:NAVY,16);notice.setVisibility(View.VISIBLE);
        if(effects){
            notice.setAlpha(.3f);notice.setTranslationY(-dp(6));
            notice.animate().alpha(1).translationY(0).setDuration(220).start();
        }
        notice.announceForAccessibility(message);
        ui.postDelayed(hideNotice,NavEvents.NOTICE_MS);
    }
    void resetEvents(){
        clearArrow();
        alerts.reset();nav.reset();alerted.clear();stopPulse();rerouting(false);flashed=-1;arrived=false;lastRoad="";lastSign=0;nearMotorway=false;guided=-1;
        junctionTarget=junctionBlend=0;keepZoomUntil=0;
        ui.removeCallbacks(hideNotice);notice.setVisibility(View.GONE);
        speed.setTextColor(Color.WHITE);background(gauges,NAVY,27);
    }
    void highlight(View v){
        if(!effects)return;
        v.animate().cancel();
        v.animate().scaleX(1.10f).scaleY(1.10f).setDuration(180)
            .withEndAction(()->v.animate().scaleX(1).scaleY(1).setDuration(270).start()).start();
    }
    void warning(double speedValue,int posted) {
        boolean was=alerts.speeding;
        if(was==alerts.speeding(speedValue,posted))return;
        speed.setTextColor(alerts.speeding?0xffff8179:Color.WHITE);
        background(gauges,alerts.speeding?0xff5b1522:NAVY,27);
        if(alerts.speeding){
            ((GradientDrawable)gauges.getBackground()).setStroke(dp(2),0xffff4651);
            if(nav.allow(NavEvents.Kind.OVERSPEED,SystemClock.elapsedRealtime())){
                announce("Quá tốc độ  ·  "+posted+" km/h",true);
                signal(true);
            }
        }
        Log.i("EVPure","overspeed="+alerts.speeding+" posted="+posted);
    }
    void events(int i,double distance,Map.Entry<Integer,String> turn,long left,int posted,String street){
        long now=eventNow();
        if(nav.limit(posted,now)){flashLimit();Log.i("EVPure","event=limit posted="+posted);}
        lastSign=posted;
        var hw=motorways.floorEntry(i);
        boolean motorway=hw!=null&&Boolean.TRUE.equals(hw.getValue());
        if(hw==null||hw.getValue()==null)nearMotorway=false;
        if(motorway!=nearMotorway&&hw!=null&&hw.getValue()!=null){
            if(!lastRoad.isEmpty())announce(motorway?"Vào cao tốc":"Ra khỏi cao tốc",false);
            nearMotorway=motorway;
        }
        var named=streets.floorEntry(i);
        String entered=nav.road(named==null?"":named.getValue(),now);
        if(entered!=null){
            if(effects){status.setAlpha(.4f);status.animate().alpha(1).setDuration(330).start();}
            announce("Đang vào  "+entered,false);
            Log.i("EVPure","event=road name="+entered);
        }
        lastRoad=street;
        if(NavEvents.fresh(routedAt,SystemClock.elapsedRealtime())){
            int zone=nav.congestion(zoneStart,zoneJam,distance,highway,now);
            if(zone>=0){
                long ahead=Math.round(zoneStart[zone]-distance);
                announce(NavEvents.jamLabel(zoneJam[zone])+" phía trước  ·  "+(ahead>=1000?String.format(Locale.US,"%.1f km",ahead/1000.):ahead+" m"),true);
                signal(true);
                Log.i("EVPure","event=congestion jam="+zoneJam[zone]+" aheadM="+ahead);
            }
            int incident=nav.incident(incidentAt,distance,highway,now);
            if(incident>=0){
                long ahead=Math.round(incidentAt[incident]-distance);
                announce(incidentText[incident]+"  ·  "+ahead+" m",true);
                Log.i("EVPure","event=incident text="+incidentText[incident]+" aheadM="+ahead);
            }
        }
        guided=distance;
        for(RoadSpans.Kind kind:RoadSpans.Kind.values()){
            if(!nav.canAnnounceStructure(sim,gpsPanel.state,now))break;
            int k=structures.ahead(kind,distance,highway?600:250);
            if(!nav.structure(kind,k,now))continue;
            boolean tunnel=kind==RoadSpans.Kind.TUNNEL;
            long ahead=Math.round(structures.start(kind,k)-distance),len=Math.round(structures.length(kind,k));
            // Real GPS only: a tunnel usually blocks satellites, say so before it happens.
            announce((tunnel?"Hầm":"Cầu")+" phía trước  ·  "+ahead+" m  ·  dài "+(len>=1000?String.format(Locale.US,"%.1f km",len/1000.):len+" m")+
                (tunnel&&!sim?"  ·  GPS có thể mất":""),false);
            Log.i("EVPure","event=structure kind="+kind+" aheadM="+ahead+" lengthM="+len);
        }
        boolean turning=turn!=null&&junctions.contains(turn.getKey());
        if(turning&&left<=115){
            var after=turns.higherEntry(turn.getKey());
            if(after!=null&&junctions.contains(after.getKey())&&cumulative[after.getKey()]-cumulative[turn.getKey()]<=200){
                String text="Tiếp   "+after.getValue();
                if(!TextUtils.equals(upNext.getText(),text))upNext.setText(text);
                upNext.setVisibility(View.VISIBLE);
            }else upNext.setVisibility(View.GONE);
        }else upNext.setVisibility(View.GONE);
        junctionTarget=turning?Assistance.focus(left,highway):0;
        warning(sim?(paused?0:50):kph,posted);
        if(nav.arrive(distance>=total)){
            arrived=true;stopPulse();announce("✓  Đã đến điểm đích",false);highlight(eta);signal(false);
            highlight(arrowBadge);
            Log.i("EVPure","event=arrive");
        }
        if(distance<total&&turning&&nav.turn(turn.getKey(),left,highway,now)){
            flashed=turn.getKey();alerted.add(flashed);
            Log.i("EVPure","turn offset="+flashed+" distance="+left);
            Log.i("EVPure","event=turn distance="+left);
            startPulse(distance,cumulative[turn.getKey()]);
            highlight(arrowBadge);
            if(effects)android.animation.ObjectAnimator.ofArgb(banner,"textColor",Color.WHITE,CYAN,Color.WHITE).setDuration(820).start();
            banner.announceForAccessibility(left+" mét, "+banner.getText());
            if(!paused)signal(false);
        }
    }
    void reroute(){
        if(!drive||destination==null||routing||!fresh()||onRoute)return;
        if(offline()){
            diagnostic(RuntimeHealth.Event.OFFLINE);
            announce("Mất mạng · Giữ tuyến hiện tại",true);
            return;
        }
        final int ticket=++generation;
        routing=true;routeCalls++;
        RoutingOptions opts=RoutingOptions.fromDefaultParameterConfiguration();
        opts.routeOptions.alternatives=0;
        opts.routeOptions.optimizationMode=OptimizationMode.FASTEST;
        opts.transportSpecification.transportMode=com.here.sdk.transport.TransportMode.CAR;
        opts.textOptions.language=com.here.sdk.core.LanguageCode.VI_VN;
        Log.i("EVPure","reroute requested");
        rerouting(true);
        if(nav.allow(NavEvents.Kind.REROUTE,SystemClock.elapsedRealtime()))announce("Đi sai tuyến  ·  Đang tính lại tuyến",true);
        engine.calculateRoute(Arrays.asList(new Waypoint(lastFix),new Waypoint(destination)),opts,(CalculateRouteCallback)(err,list)->{
            if(isDestroyed()||!drive||ticket!=generation)return;
            routing=false;rerouting(false);
            if(!fresh()||onRoute||accuracy>18)return;
            if(err!=null||list==null||list.isEmpty()){
                diagnostic(RuntimeHealth.Event.REROUTE_FAILED);
                Log.w("EVPure","reroute failed");announce("Chưa lấy được tuyến mới",true);return;
            }
            // Replace only the navigation data. Leave gestures and the vehicle state untouched.
            for(MapPolyline p:lines)map.getMapScene().removeMapPolyline(p);
            lines.clear();routes=Collections.singletonList(list.get(0));routedAt=SystemClock.elapsedRealtime();readRoute(0);
            matched=track.match(lastFix.latitude,lastFix.longitude,accuracy,Double.NaN,0);
            onRoute=Double.isFinite(matched);traceRoute=false;
            originFix=pos;motionStart=SystemClock.elapsedRealtime();motionDuration=700;
            progress=fromProgress=onRoute?matched:0;
            lastSign=0;lastRoad="";arrived=false;nearMotorway=false;
            draw();
            Log.i("EVPure","reroute received matched="+onRoute);
            if(onRoute)announce("Đã cập nhật tuyến",false);
        });
    }
    void readRoute(int index){
        selected=index;progress=0;
        Route r=routes.get(index);points=r.getGeometry().vertices;
        double[] lat=new double[points.size()],lon=new double[points.size()];
        for(int i=0;i<lat.length;i++){lat[i]=points.get(i).latitude;lon[i]=points.get(i).longitude;}
        track=new Track(lat,lon);cumulative=track.metres;
        total=cumulative[points.size()-1];turns.clear();limits.clear();streets.clear();junctions.clear();motorways.clear();flashed=-1;
        int base=0;
        List<double[]> zones=new ArrayList<>();
        RoadSpans found=new RoadSpans();
        TreeMap<Double,String> incidents=new TreeMap<>();
        for(Section s:r.getSections()){
            var listed=s.getTrafficIncidents();
            for(Span span:s.getSpans()){
                double at=cumulative[Math.min(points.size()-1,base+span.getSectionPolylineOffset())];
                // R20: tunnels and bridges from HERE route attributes only.
                var flags=span.getStreetAttributes();
                if(flags!=null){
                    if(flags.contains(StreetAttributes.TUNNEL))found.add(RoadSpans.Kind.TUNNEL,at,span.getLengthInMeters());
                    if(flags.contains(StreetAttributes.BRIDGE))found.add(RoadSpans.Kind.BRIDGE,at,span.getLengthInMeters());
                }
                var dyn=span.getDynamicSpeedInfo();
                double jam=dyn==null?0:dyn.calculateJamFactor();
                if(NavEvents.jamLabel(jam)!=null){
                    // Merge adjacent congested spans into one zone, keeping the worst jam factor.
                    double[] last=zones.isEmpty()?null:zones.get(zones.size()-1);
                    if(last!=null&&at-last[2]<40){last[1]=Math.max(last[1],jam);last[2]=at;}
                    else zones.add(new double[]{at,jam,at});
                }
                var indexes=span.getTrafficIncidentIndexes();
                if(indexes!=null&&listed!=null)for(Integer k:indexes){
                    if(k==null||k<0||k>=listed.size())continue;
                    incidents.putIfAbsent(at,incidentLabel(listed.get(k)));
                }
            }
            for(Maneuver m:s.getManeuvers()){
                int offset=base+m.getOffset();
                if(offset<0||offset>=points.size())continue;
                String text=m.getText();
                var road=m.getNextRoadTexts();
                String name=road==null||road.names==null?null:road.names.getDefaultValue();
                if(TextUtils.isEmpty(text))text=name;
                if(TextUtils.isEmpty(text))continue;
                String action=m.getAction().name();
                if(!action.equals("ARRIVE")&&!action.equals("DEPART")&&!action.equals("CONTINUE_ON"))junctions.add(offset);
                String arrow=action.contains("ROUNDABOUT")||action.startsWith("ENTER_HIGHWAY")?"":
                    action.contains("U_TURN")?"↶ ":action.contains("LEFT")?"↰ ":action.contains("RIGHT")?"↱ ":"";
                int extra=text.indexOf(". Đi thêm ");
                if(extra>0)text=text.substring(0,extra);
                turns.put(offset,arrow+text.replace("đường Đường ","đường "));
            }
            for(Span span:s.getSpans()){
                Double value=span.getSpeedLimitInMetersPerSecond();
                var names=span.getStreetNames();
                var attrs=span.getStreetAttributes();
                motorways.put(base+span.getSectionPolylineOffset(),attrs==null||attrs.isEmpty()?null:
                    attrs.contains(StreetAttributes.MOTORWAY)||attrs.contains(StreetAttributes.CONTROLLED_ACCESS_HIGHWAY));
                streets.put(base+span.getSectionPolylineOffset(),names==null?null:names.getDefaultValue());
                limits.put(base+span.getSectionPolylineOffset(),value==null?0:(int)Math.round(value*3.6));
            }
            base+=s.getGeometry().vertices.size()-1;
        }
        zoneStart=new double[zones.size()];zoneJam=new double[zones.size()];
        for(int k=0;k<zones.size();k++){zoneStart[k]=zones.get(k)[0];zoneJam[k]=zones.get(k)[1];}
        incidentAt=new double[incidents.size()];incidentText=new String[incidents.size()];
        int k=0;for(var e:incidents.entrySet()){incidentAt[k]=e.getKey();incidentText[k++]=e.getValue();}
        structures=found.done();
        Log.i("EVPure","structures tunnels="+structures.tunnels.size()+" bridges="+structures.bridges.size());
        Log.i("EVPure","traffic zones="+zones.size()+" incidents="+incidents.size()+" delayS="+r.getTrafficDelay().getSeconds());
    }
    static String incidentLabel(com.here.sdk.routing.TrafficIncidentOnRoute t){
        String kind;
        switch(t.getType()){
            case ACCIDENT:kind="Tai nạn";break;
            case CONSTRUCTION:kind="Công trình";break;
            case ROAD_CLOSURE:kind="Đường bị đóng";break;
            case LANE_RESTRICTION:kind="Hạn chế làn";break;
            case DISABLED_VEHICLE:kind="Xe hỏng";break;
            case ROAD_HAZARD:kind="Nguy hiểm trên đường";break;
            case CONGESTION:kind="Ùn tắc";break;
            case WEATHER:kind="Thời tiết";break;
            case PLANNED_EVENT:kind="Sự kiện";break;
            default:kind="Sự cố giao thông";
        }
        return kind+" phía trước";
    }
    final NavEvents nav=new NavEvents();
    RoadSpans structures=new RoadSpans();
    double guided=-1;
    /** R20: last guided position lies inside a HERE tunnel span of the current route. */
    boolean inTunnel(){return drive&&guided>=0&&structures.inside(RoadSpans.Kind.TUNNEL,guided)>=0;}
    double[] zoneStart,zoneJam,incidentAt;
    String[] incidentText;
    long routedAt;
    MapPolyline pulse;
    long pulseStart;
    /** Flash 2.0: light sweeps along the route from the SUV to the turn once.
     * Static geometry; HERE animates the polyline progress natively (per-frame setGeometry
     * was never drawn on VF7). Colours stay opaque, see artifacts/R148/exp. */
    void startPulse(double from,double to){
        stopPulse();
        if(!effects||to-from<15||points==null)return;
        List<GeoCoordinates> geo=new ArrayList<>();
        double start=from+6;
        int steps=Math.max(2,(int)Math.ceil((to-start)/8));
        for(int k=0;k<=steps;k++)geo.add(along(start+(to-start)*k/steps));
        try{
            pulse=new MapPolyline(new com.here.sdk.core.GeoPolyline(geo),new MapPolyline.SolidRepresentation(
                new MapMeasureDependentRenderSize(RenderSize.Unit.PIXELS,dp(traffic?3.5:5)),com.here.sdk.core.Color.valueOf(CYAN),LineCap.ROUND));
            pulse.setProgressColor(com.here.sdk.core.Color.valueOf(0xffeafdff));
            pulse.setProgressGradientLength(new MapMeasureDependentRenderSize(RenderSize.Unit.PIXELS,dp(60)));
            pulse.setProgress(0);
            pulse.setDrawOrderType(DrawOrderType.MAP_SCENE_ADDITION_ORDER_INDEPENDENT);pulse.setDrawOrder(101);map.getMapScene().addMapPolyline(pulse);
            var track=com.here.sdk.animation.MapItemKeyFrameTrack.polylineProgress(Arrays.asList(
                    new com.here.sdk.animation.ScalarKeyframe(0,com.here.time.Duration.ofMillis(0)),
                    new com.here.sdk.animation.ScalarKeyframe(1,com.here.time.Duration.ofMillis(1300))),
                new com.here.sdk.animation.Easing(com.here.sdk.animation.EasingFunction.OUT_QUAD),
                com.here.sdk.animation.KeyframeInterpolationMode.LINEAR);
            final MapPolyline mine=pulse;
            pulseStart=SystemClock.elapsedRealtime();
            pulse.startAnimation(new com.here.sdk.animation.MapPolylineAnimation(track),state->{
                if(state!=com.here.sdk.animation.AnimationState.STARTED)ui.postDelayed(()->{if(pulse==mine)stopPulse();},250);
            });
            Log.i("EVPure","event=pulse toM="+Math.round(to-from));
        }catch(Exception ex){Log.w("EVPure","pulse "+ex);stopPulse();}
    }
    MapArrow arrow;
    int arrowTurn=-1;
    double arrowFrom,arrowTo;
    /** R17: AMAP-style manoeuvre arrow painted on the road through the next junction.
     * White over the cyan route, filling with cyan as the car drives through. Navigation
     * information, not an effect: shown with effects off and in 2D. HERE MapArrow, no custom GL. */
    void maneuverArrow(int turnPoint,double guidance){
        if(arrow!=null&&guidance>=arrowFrom-1&&guidance<arrowTo){
            // Keep the arrow through the junction even after the next manoeuvre becomes current.
            double p=Math.max(0,Math.min(1,(guidance-arrowFrom)/Math.max(1,arrowTo-arrowFrom)));
            if(Math.abs(arrow.getProgress()-p)>.01)arrow.setProgress(p);
            if(turnPoint==arrowTurn||guidance>=cumulative[arrowTurn])return;
        }
        double at=turnPoint<0||cumulative==null?0:cumulative[turnPoint];
        double before=highway?70:42,after=highway?46:30,show=highway?520:260;
        boolean want=turnPoint>=0&&junctions.contains(turnPoint)&&at-guidance<show&&guidance<at+after;
        if(!want){clearArrow();return;}
        if(arrowTurn==turnPoint&&arrow!=null)return;
        clearArrow();
        double from=Math.max(0,at-before),to=Math.min(total,at+after);
        if(to-from<20)return;
        List<GeoCoordinates> geo=new ArrayList<>();
        int steps=Math.max(2,(int)Math.ceil((to-from)/4));
        for(int k=0;k<=steps;k++)geo.add(along(from+(to-from)*k/steps));
        try{
            // R33: about 35% narrower than R17-R32 (owner feedback: arrow too big).
            arrow=new MapArrow(new com.here.sdk.core.GeoPolyline(geo),dp(12),com.here.sdk.core.Color.valueOf(day?0xff073e66:0xfff4fbff));
            // Keep some asphalt visible around the turn even at close guidance zoom.
            Map<MapMeasure,Double> width=new HashMap<>();
            width.put(new MapMeasure(MapMeasure.Kind.ZOOM_LEVEL,13),(double)dp(4));
            width.put(new MapMeasure(MapMeasure.Kind.ZOOM_LEVEL,16),(double)dp(8));
            width.put(new MapMeasure(MapMeasure.Kind.ZOOM_LEVEL,18),(double)dp(14));
            width.put(new MapMeasure(MapMeasure.Kind.ZOOM_LEVEL,20),(double)dp(22));
            arrow.setMeasureDependentTailWidth(width);
            arrow.setProgressColor(com.here.sdk.core.Color.valueOf(CYAN));
            arrow.setProgress(Math.max(0,Math.min(1,(guidance-from)/(to-from))));
            map.getMapScene().addMapArrow(arrow);
            arrowTurn=turnPoint;arrowFrom=from;arrowTo=to;
            Log.i("EVPure","event=arrow turn="+turnPoint+" lengthM="+Math.round(to-from));
        }catch(Exception ex){Log.w("EVPure","arrow "+ex);arrow=null;arrowTurn=-1;}
    }
    void clearArrow(){
        if(arrow!=null)map.getMapScene().removeMapArrow(arrow);
        arrow=null;arrowTurn=-1;
    }
    void stopPulse(){
        pulseStart=0;
        if(pulse!=null){map.getMapScene().removeMapPolyline(pulse);pulse=null;}
    }
    android.animation.ValueAnimator limitGlow;
    /** Flash 2.0: the speed sign ring glows amber, then settles to red. */
    void flashLimit(){
        highlight(limit);
        if(!effects)return;
        if(limitGlow!=null)limitGlow.cancel();
        GradientDrawable ring=(GradientDrawable)limit.getBackground();
        limitGlow=android.animation.ValueAnimator.ofFloat(1,0).setDuration(900);
        limitGlow.addUpdateListener(a->{
            float t=(float)a.getAnimatedValue();
            ring.setStroke(dp(5+4*t),(Integer)new android.animation.ArgbEvaluator().evaluate(t,0xffed3444,0xffffb020));
        });
        limitGlow.start();
    }
    android.animation.ObjectAnimator reroutePulse;
    void rerouting(boolean on){
        if(reroutePulse!=null){reroutePulse.cancel();reroutePulse=null;eta.setAlpha(1);}
        if(!on||!effects)return;
        reroutePulse=android.animation.ObjectAnimator.ofFloat(eta,"alpha",1f,.35f).setDuration(520);
        reroutePulse.setRepeatCount(android.animation.ValueAnimator.INFINITE);
        reroutePulse.setRepeatMode(android.animation.ValueAnimator.REVERSE);
        reroutePulse.start();
    }
    void choose(int index){
        readRoute(index);
        Route r=routes.get(index);
        for(int i=0;i<choices.getChildCount();i++){
            TextView item=(TextView)choices.getChildAt(i);
            background(item,i==index?0xff173f56:0xff17283d,12);
            item.setTextColor(i==index?CYAN:0xffc3d3e5);
        }
        actions.setVisibility(View.VISIBLE);fitHud();status.setText("HERE  •  Tuyến "+(index+1)+" / "+routes.size());
        setFollow(false);draw();
        map.getCamera().setPrincipalPoint(new Point2D(map.getWidth()/2.,map.getHeight()/2.));
        map.getCamera().lookAt(r.getBoundingBox(),new GeoOrientationUpdate(0.,0.),new com.here.sdk.core.Rectangle2D(
            new Point2D(map.getWidth()*.12,map.getHeight()*.28),new com.here.sdk.core.Size2D(map.getWidth()*.70,map.getHeight()*.39)));
    }
    void draw(){
        List<MapPolyline> next=new ArrayList<>();
        for(int i=0;i<Math.min(3,routes.size());i++){
            if((drive||sim)&&i!=selected)continue;
            try{
                boolean primary=i==selected;
                var unit=RenderSize.Unit.PIXELS;
                // R14.8: the halo is the opaque outline of the same polyline. A separate translucent glow line
                // cost about 14% FPS on VF7 (artifacts/R148/exp): keep every route colour opaque.
                boolean halo=primary&&!traffic;
                var style=new MapPolyline.SolidRepresentation(
                    new MapMeasureDependentRenderSize(unit,dp(primary?(traffic?3.5:5):3)),
                    com.here.sdk.core.Color.valueOf(primary?CYAN:ALT),
                    new MapMeasureDependentRenderSize(unit,dp(traffic?.5:halo?1.4:1)),
                    com.here.sdk.core.Color.valueOf(halo?(day?0xff0a5a7e:0xff0d6f99):primary?0xff053350:0xffccd9e3),LineCap.ROUND);
                MapPolyline p;
                if(lines.size()==routes.size()){
                    p=lines.get(i);p.setRepresentation(style);
                }else if((drive||sim)&&lines.size()==1){
                    p=lines.get(0);p.setRepresentation(style);
                }else{
                    p=new MapPolyline(routes.get(i).getGeometry(),style);
                    map.getMapScene().addMapPolyline(p);
                }
                p.setDrawOrderType(DrawOrderType.MAP_SCENE_ADDITION_ORDER_INDEPENDENT);p.setDrawOrder(i==selected?100:40);next.add(p);
            }catch(Exception e){note("Không vẽ được tuyến HERE");}
        }
        for(MapPolyline p:lines)if(!next.contains(p))map.getMapScene().removeMapPolyline(p);
        lines.clear();lines.addAll(next);
        destinationPin();
    }
    MapMarker3D pin;
    MapPolyline approach;
    GeoCoordinates pinAt;
    /** R27: 3D destination pin, constant screen size, never hidden by buildings. A thin line joins it
     *  to the HERE route end when the map-matched arrival point is more than 15 m away. */
    void destinationPin(){
        if(map==null)return;
        GeoCoordinates end=null;
        if(destination!=null&&!routes.isEmpty()){
            try{
                var sections=routes.get(Math.min(selected,routes.size()-1)).getSections();
                var place=sections.get(sections.size()-1).getArrivalPlace();
                end=place.mapMatchedCoordinates!=null?place.mapMatchedCoordinates:place.originalCoordinates;
            }catch(RuntimeException e){end=null;}
        }
        try{
            if(destination==null){
                if(pin!=null){map.getMapScene().removeMapMarker3d(pin);pin=null;pinAt=null;Log.i("EVPure","pin removed");}
            }else if(pin==null){
                pin=new MapMarker3D(destination,new MapMarker3DModel("dest_pin.obj","dest_pin.png"),PIN_DP,RenderSize.Unit.DENSITY_INDEPENDENT_PIXELS);
                pin.setDepthCheckEnabled(false);map.getMapScene().addMapMarker3d(pin);pinAt=destination;
                Log.i("EVPure","pin added");
            }else if(pinAt!=destination){pin.setCoordinates(destination);pinAt=destination;}
            boolean gap=end!=null&&distance(end,destination)>15;
            if(approach!=null&&(!gap||!drive&&!sim&&routes.isEmpty())){map.getMapScene().removeMapPolyline(approach);approach=null;}
            if(gap&&approach==null){
                approach=new MapPolyline(new com.here.sdk.core.GeoPolyline(Arrays.asList(end,destination)),new MapPolyline.SolidRepresentation(
                    new MapMeasureDependentRenderSize(RenderSize.Unit.PIXELS,dp(2)),com.here.sdk.core.Color.valueOf(0xffffe3ea),
                    new MapMeasureDependentRenderSize(RenderSize.Unit.PIXELS,dp(.6)),com.here.sdk.core.Color.valueOf(0xffa3122f),LineCap.ROUND));
                approach.setDrawOrderType(DrawOrderType.MAP_SCENE_ADDITION_ORDER_INDEPENDENT);approach.setDrawOrder(90);
                map.getMapScene().addMapPolyline(approach);
                Log.i("EVPure",String.format(Locale.US,"pin approachM=%.0f",distance(end,destination)));
            }
        }catch(Exception e){Log.w("EVPure","Destination pin unavailable");}
    }
    static final int PIN_DP=58;
    void setFollow(boolean enabled){
        controller.reset();follow=enabled;lastWidth=0;syncRear();
        followButton.setContentDescription(enabled?"Đang theo xe":"Quay về xe");
        icon(followButton,"target",enabled?GREEN:Color.WHITE,26);
        background(followButton,enabled?NAVY:0xff205fea,21);
    }
    void syncRear(){
        boolean located=sim||fresh()||drive&&lastFix!=null;
        boolean stale=drive&&!fresh();
        rear.setAlpha(stale?.45f:1f);
        if(vehicle!=null&&visibleFix!=located){
            visibleFix=located;vehicle.setOpacity(located&&!rearVisible?1:0);
        }
        boolean show=located&&follow&&!controller.returning()&&three&&pitch>=50&&vehicle!=null&&rear.getDrawable()!=null&&lastWidth>0;
        if(show!=rearVisible){
            rearVisible=show;
            if(!show&&pos!=null){vehicle.setCoordinates(pos);vehicle.setBearing(heading);}
            vehicle.setOpacity(show||!located?0:1);
            rear.setVisibility(show?View.VISIBLE:View.INVISIBLE);
        }
        if(show&&rear.getX()!=lastWidth*.5f-dp(43)){
            rear.setX(lastWidth*.5f-dp(43));
        }
        if(vehicle!=null&&!show&&located)vehicle.setOpacity(stale?.45:1);
        if(show)rear.setY((float)(lastHeight*principalY)-dp(48));
    }
    void updateMode(){
        highway=manualMode==0?nearMotorway||Track.highway(highway,sim?50:fresh()?kph:0):manualMode==2;
        String label=manualMode==0?(highway?"Camera · Tự động xa lộ":"Camera · Tự động đô thị"):highway?"Camera · Xa lộ":"Camera · Đô thị";
        if(!TextUtils.equals(mode.getText(),label)){mode.setText(label);refreshMenu();}
    }
    void recenter(boolean automatic){
        if(!ready||pos==null||!sim&&!fresh()){
            // R34: without a fix, recentre on the last known position (labelled by the GPS chip), never on a fake car.
            GeoCoordinates last=automatic||sim?null:origin();
            if(last!=null){map.getCamera().lookAt(last,new MapMeasure(MapMeasure.Kind.DISTANCE_IN_METERS,1800));note("Chưa có GPS · về vị trí cuối");}
            else if(!automatic)note("Đang chờ vị trí xe");
            return;
        }
        long now=SystemClock.elapsedRealtime();
        var state=map.getCamera().getState();
        setFollow(true);
        controller.begin(now,state.targetCoordinates.latitude,state.targetCoordinates.longitude,
            state.orientationAtTarget.bearing,state.orientationAtTarget.tilt,state.distanceToTargetInMeters,automatic);
        Log.i("EVPure","camera return auto="+automatic+" idleMs="+(now-releasedAt)
            +" travelM="+Math.round(progress-progressAtRelease));
        camera();
    }
    void rememberZoom(double range){
        keepZoomUntil=SystemClock.elapsedRealtime()+23000;
        junctionBlend=cruise=0;
        zoom=Math.max(.35,Math.min(5,range/(195+225*highwayBlend)));
    }
    void scale(double factor){
        controller.extend(SystemClock.elapsedRealtime());
        if(follow&&pos!=null){zoom=Math.max(.35,Math.min(5,zoom*factor));camera();}
        else {
            var state=map.getCamera().getState();
            double range=state.distanceToTargetInMeters*factor;
            if(sim||drive)rememberZoom(range);
            map.getCamera().lookAt(state.targetCoordinates,new MapMeasure(MapMeasure.Kind.DISTANCE_IN_METERS,range));
        }
    }
    void camera(){
        if(!ready||loading)return;
        var cam=map.getCamera();
        boolean locked=follow&&pos!=null;
        if(!locked){
            var state=cam.getState();
            cam.setOrientationAtTarget(new GeoOrientationUpdate(state.orientationAtTarget.bearing,three?pitch:0.));
            return;
        }
        // R21: the car sits lower in 3D guidance so more road ahead is visible (sky stays near 25%).
        double y=sim||drive?(three?.765:.67):.58;
        if(lastWidth!=map.getWidth()||lastHeight!=map.getHeight()||principalY!=y){
            lastWidth=map.getWidth();lastHeight=map.getHeight();principalY=y;nextSkyCheck=0;
            cam.setPrincipalPoint(new Point2D(lastWidth*.5,lastHeight*y));
        }
        double range=(195+225*highwayBlend)*zoom*(1-.23*cruise)*(1-.24*junctionBlend);
        GeoCoordinates target=pos;
        double bearing=heading, tiltAngle=three?pitch:0.;
        if(controller.returning()){
            double f=controller.fraction(SystemClock.elapsedRealtime());
            target=mix(new GeoCoordinates(controller.startLat,controller.startLon),pos,f);
            bearing=FollowController.angle(controller.startBearing,heading,f);
            tiltAngle=controller.startPitch+(tiltAngle-controller.startPitch)*f;
            range=controller.startRange+(range-controller.startRange)*f;
            if(!controller.returning())Log.i("EVPure","camera settled");
        }
        cam.lookAt(target,new GeoOrientationUpdate(bearing,tiltAngle),
            new MapMeasure(MapMeasure.Kind.DISTANCE_IN_METERS,range));
        sizeVehicle(range);
        syncRear();
    }
    void sizeVehicle(double range){
        // HERE setScale replaces the initial 10 dp model scale.
        double scale=10*Track.suvScale(range)*Track.carSize(sizeChoice);
        if(metricCar()){
            // Rear sprite width (px) = rear.getWidth()*scale/13.5*bodyFraction; solve for a 1.89 m wide car.
            double ppm=pxPerMetre();
            if(Double.isFinite(ppm)&&ppm>0&&rear.getWidth()>0&&Double.isFinite(bodyFraction))
                scale=Math.max(1.5,Math.min(40,13.5*1.89*ppm/(rear.getWidth()*bodyFraction)));
            else scale=10*Track.suvScale(range)*Track.carSize(0);
        }
        if(vehicle!=null&&Math.abs(lastScale-scale)>.1){
            vehicle.setScale(scale);lastScale=scale;
            rear.setScaleX((float)(scale/13.5));rear.setScaleY((float)(scale/13.5));
        }
    }
    // Sample the horizon away from overlays, with a dead band to avoid hunting.
    boolean tuneSky(long now){
        if(controller.returning()||!three||now<nextSkyCheck||map.getHeight()==0||pitch<58)return false;
        nextSkyCheck=now+180;
        var state=map.getCamera().getState();
        double angle=Math.toRadians(state.orientationAtTarget.bearing);
        var center=state.targetCoordinates;
        double d=5000./111320;
        var far=map.geoToViewCoordinates(new GeoCoordinates(center.latitude+d*Math.cos(angle),
            center.longitude+d*Math.sin(angle)/Math.max(.01,Math.cos(Math.toRadians(center.latitude)))));
        if(far==null||Math.abs(state.orientationAtTarget.tilt-pitch)>1.1)return false;
        horizon=far.y/map.getHeight();
        double before=pitch;
        // R24: road-focused guidance camera, sky about 22% (owner: at most ~25%).
        // R33: 18%: a flatter camera looks down between buildings, so facades hide less of the road ahead.
        double goal=sim||drive?SKY_GOAL:.12;
        if(Math.abs(horizon-goal)>.014)
            pitch=Math.max(58,Math.min(80,pitch+Math.max(-.65,Math.min(.65,(goal-horizon)*10))));
        if(pitch==before)nextSkyCheck=now+2500;
        return before!=pitch;
    }
    static final double SKY_GOAL=.18;
    ReplayClock replay;
    long simBase;
    /** Junction maneuvers crossed by the replay clock and the turn alerts shown, in order (R30 probe). */
    final List<Integer> crossed=new ArrayList<>(),alerted=new ArrayList<>();
    /** Replay events: junction maneuvers (route order) and the arrival at the route end. */
    ReplayClock newReplay(){
        List<Double> at=new ArrayList<>();
        if(cumulative!=null)for(int k:new TreeSet<>(junctions))if(k<cumulative.length)at.add(cumulative[k]);
        at.add(total);
        double[] o=new double[at.size()];for(int i=0;i<o.length;i++)o[i]=at.get(i);
        ReplayClock c=new ReplayClock(total,o);c.speed(50/3.6);c.maxStep=.15;c.seek(progress);
        simBase=SystemClock.elapsedRealtime();crossed.clear();
        return c;
    }
    int holdJunction=-1;long holdSince;
    /** R30: at 8-16x on a slow device two close junctions (e.g. 84 m apart) can fall between two UI
     *  updates, so the second turn alert never gets a chance. The replay waits 20 m before the next
     *  junction until its alert has fired, at most 1.5 s real, then continues regardless. */
    void holdForAlert(long now){
        int k=replay.fired();
        if(cumulative==null||k>=replay.events()-1){replay.release();return;}
        int junction=-1;double at=replay.offset(k);
        for(int j:junctions)if(j<cumulative.length&&Math.abs(cumulative[j]-at)<.01){junction=j;break;}
        if(junction<0||alerted.contains(junction)){replay.release();return;}
        if(holdJunction!=junction){holdJunction=junction;holdSince=-1;}
        if(replay.holding()&&holdSince<0){holdSince=now;Log.i("EVPure","event=hold offset="+junction);}
        if(holdSince>=0&&now-holdSince>1500){replay.release();Log.i("EVPure","event=hold-timeout offset="+junction);return;}
        replay.hold(Math.max(replay.progress(),at-20));
    }
    /** Event time: virtual in simulation (cooldowns and debounces scale with the replay rate), real otherwise. */
    long eventNow(){
        return sim&&replay!=null?simBase+(long)(replay.virtualSeconds()*1000):SystemClock.elapsedRealtime();
    }
    void active(){
        if(sim&&pitch<58)pitch=map.getWidth()>map.getHeight()?76:68;
        resetEvents();
        if(drive)updateBuildings();
        scheme.labels(map.getMapScene(),true);bottom.setVisibility(View.VISIBLE);options.setVisibility(View.GONE);
        panel.setVisibility(View.GONE);choices.setVisibility(View.GONE);guidance.setVisibility(View.VISIBLE);
        trip.setVisibility(View.VISIBLE);fitHud();lastUi=0;
        go.setVisibility(View.GONE);rateButton.setVisibility(sim?View.VISIBLE:View.GONE);simButton.setVisibility(sim?View.VISIBLE:View.GONE);
        setFollow(true);draw();camera();
    }
    void simulate(){
        if(sim){if(progress>=total){progress=0;resetEvents();replay=newReplay();}paused=!paused;}
        else{sim=true;paused=false;drive=false;progress=0;replay=null;active();replay=newReplay();}
        simButton.setText(paused?"▶ Tiếp":"Ⅱ Dừng");
    }
    void startGps(){
        if(!fresh()){note("Đang chờ GPS chính xác");return;}
        sim=paused=false;drive=true;heading=targetHeading;flashed=-1;
        matched=track.match(lastFix.latitude,lastFix.longitude,accuracy,Double.NaN,0);
        traceRoute=onRoute=Double.isFinite(matched);
        progress=fromProgress=onRoute?matched:0;
        originFix=pos=onRoute?along(progress):lastFix;
        active();
    }
    void clear(){
        routeRetry.setVisibility(View.GONE);
        generation++;searchId++;resetEvents();routing=false;drive=sim=paused=false;routes=Collections.emptyList();points=null;destination=null;
        panel.setVisibility(View.VISIBLE);choices.removeAllViews();choices.setVisibility(View.VISIBLE);
        guidance.setVisibility(View.GONE);trip.setVisibility(View.GONE);actions.setVisibility(View.GONE);fitHud();simButton.setText("▶ Thử");
        for(int i=0;i<actions.getChildCount();i++)actions.getChildAt(i).setVisibility(View.VISIBLE);
        status.setText("GPS");limit.setText("–");query.clearFocus();query.setText("");
        footprints=false;stableFrom=Double.NaN;scheme.buildings(map.getMapScene(),true);
        scheme.labels(map.getMapScene(),poiGate.hidden);track=null;matched=Double.NaN;traceRoute=onRoute=false;
        if(!hasCourse)pitch=22;
        draw();originFix=pos=lastFix;heading=targetHeading;setFollow(true);camera();
        if(!fresh()){if(!ready)curtain.setVisibility(View.VISIBLE);waitingLabel();gpsChip();}
    }
    static double distance(GeoCoordinates a,GeoCoordinates b){
        return Math.hypot((a.longitude-b.longitude)*Math.cos(Math.toRadians(a.latitude)),a.latitude-b.latitude)*111320;
    }
    static GeoCoordinates mix(GeoCoordinates a,GeoCoordinates b,double f){
        return new GeoCoordinates(a.latitude+(b.latitude-a.latitude)*f,a.longitude+(b.longitude-a.longitude)*f);
    }
    static double direction(GeoCoordinates a,GeoCoordinates b){
        return (Math.toDegrees(Math.atan2((b.longitude-a.longitude)*Math.cos(Math.toRadians(a.latitude)),b.latitude-a.latitude))+360)%360;
    }
    int segment(double d){return track.segment(d);}
    GeoCoordinates along(double d){
        int i=segment(d);
        return mix(points.get(i),points.get(i+1),Math.min(1,Math.max(0,(d-cumulative[i])/Math.max(.001,cumulative[i+1]-cumulative[i]))));
    }
    boolean precise(){return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED;}
    boolean fresh(){return lastFix!=null&&SystemClock.elapsedRealtime()-fixTime<5000;}
    void watch(){
        if(gps==null||listening||!precise())return;
        try{
            gps.requestLocationUpdates(LocationManager.GPS_PROVIDER,350,0,this,Looper.getMainLooper());
            listening=true;
            Location cached=gps.getLastKnownLocation(LocationManager.GPS_PROVIDER);
            if(cached!=null)accept(cached,true);
        }catch(SecurityException|IllegalArgumentException e){Log.w("EVPure","GPS unavailable");}
    }
    @Override public void onRequestPermissionsResult(int req,String[] perms,int[] grant){
        super.onRequestPermissionsResult(req,perms,grant);if(resumed){watch();gpsPanel.watch();}waitingLabel();
    }
    @Override public void onProviderDisabled(String p){waitingLabel();}
    @Override public void onProviderEnabled(String p){waitingLabel();}
    @Override public void onStatusChanged(String p,int s,Bundle b){}
    @Override public void onLocationChanged(Location l){accept(l,false);}
    void accept(Location l,boolean cached){
        long at=l.getElapsedRealtimeNanos()/1000000,age=SystemClock.elapsedRealtime()-at;
        if(at<=fixTime||!l.hasAccuracy()||!Track.usable(age,l.getAccuracy(),cached,!fresh())){
            if(cached||firstFixMs<0)Log.i("EVPure","skip cached="+cached+" ageMs="+age+" accuracy="+l.getAccuracy());
            return;
        }
        if(firstFixMs<0){
            firstFixMs=SystemClock.elapsedRealtime()-launchMs;
            Log.i("EVPure","firstMs="+firstFixMs+" cached="+cached+" ageMs="+age+" accuracy="+l.getAccuracy());
        }
        GeoCoordinates next=new GeoCoordinates(l.getLatitude(),l.getLongitude());
        double moved=lastFix==null?0:distance(lastFix,next);
        long interval=at-fixTime;
        if(lastFix!=null&&!Track.plausible(moved,l.getAccuracy(),interval))return;
        // Measure speed between consecutive samples, even when the displayed fix was held.
        double step=previousSample==null?0:distance(previousSample,next);
        double course=step>0?direction(previousSample,next):Double.NaN;
        double velocity=l.hasSpeed()?l.getSpeed():interval>5000?0:step*1000/Math.max(1,interval);
        boolean advancing=motion.advance(step,course,interval,l.getAccuracy());
        previousSample=next;
        boolean stationary=lastFix!=null && Track.hold(moved,l.getAccuracy(),velocity,l.hasSpeed())
            && (l.hasSpeed()||!advancing);
        if(stationary){
            next=lastFix;velocity=0;
            // Stop rotating on a filtered fix. Never borrow a simulation bearing for GPS.
            if(!sim)targetHeading=heading;
        }
        else if(velocity>.6&&l.hasBearing()){targetHeading=l.getBearing();hasCourse=true;}
        else if(advancing&&velocity>.6){targetHeading=course;hasCourse=true;}
        else if(!hasCourse&&moved>4&&interval<=5000&&velocity>.6){targetHeading=direction(lastFix,next);hasCourse=true;}
        accuracy=l.getAccuracy();
        motionStart=SystemClock.elapsedRealtime();motionDuration=Track.duration(interval);
        boolean aligning=onRoute&&!traceRoute&&originFix!=null;
        originFix=pos;
        if(drive){
            boolean local=onRoute&&interval<=5000;
            matched=track.match(next.latitude,next.longitude,accuracy,local?matched:Double.NaN,velocity*interval/1000.);
            onRoute=Double.isFinite(matched);
            // Finish the off-route to on-route blend before using along-route distances.
            traceRoute=local&&onRoute&&!aligning;
            if(!traceRoute&&onRoute)motionDuration=Math.min(850,motionDuration*.8);
            fromProgress=progress;
            if(onRoute&&!traceRoute)progress=matched;
        }
        fixes++;kph=velocity*3.6;lastFix=next;fixTime=at;rememberFix(next);staleOrigin=null;
        if(gpsChip!=null&&gpsChip.getVisibility()==View.VISIBLE)gpsChip();
        Log.i("EVPure","gps="+fixes+" ageMs="+age+" accuracy="+accuracy+" intervalMs="+(fixes==1?0:interval)
            +" kmh="+Math.round(velocity*3.6)+" hold="+stationary+" mode="+(sim?"simulation":!drive?"preview":onRoute?"route":"free"));
        if(!sim&&pos==null){pos=next;heading=targetHeading;if(follow&&ready)camera();}
        if(curtain!=null&&!sim){waitingLabel();reveal();}
        if(drive){
            updateBuildings();
            if(alerts.deviation(at,onRoute,accuracy,routing))reroute();
        }
    }
    void vehicle(){
        if(vehicle==null){
            try{
                vehicle=new MapMarker3D(pos,new MapMarker3DModel("touring.obj","touring.png"),10,RenderSize.Unit.DENSITY_INDEPENDENT_PIXELS);
                visibleFix=sim||fresh();vehicle.setOpacity(visibleFix?1:0);vehicle.setDepthCheckEnabled(false);map.getMapScene().addMapMarker3d(vehicle);
            }catch(Exception e){Log.w("EVPure","SUV unavailable");return;}
        }
        if(!rearVisible){vehicle.setCoordinates(pos);vehicle.setBearing(heading);}
    }
    int frames,slow;double frameSum,worst;
    @Override public void doFrame(long nanos){
        if(!resumed)return;
        Choreographer.getInstance().postFrameCallback(this);
        long now=SystemClock.elapsedRealtime();
        double dt=lastFrame==0?0:(nanos-lastFrame)/1e9;lastFrame=nanos;gpsPanel.tick(now);
        if(!ready)return;
        if(sim&&!paused){
            // R30: one virtual clock for 1-16x. Junction maneuvers and the arrival are crossed in order,
            // even when one frame covers several of them.
            if(replay==null)replay=newReplay();
            replay.rate(rate);
            holdForAlert(now);
            for(int k:replay.step(dt)){
                crossed.add(k);
                Log.i("EVPure",String.format(Locale.US,"event=crossing %d/%d offsetM=%.0f progressM=%.0f rate=%d virtualS=%.1f",k+1,replay.events(),replay.offset(k),replay.progress(),rate,replay.virtualSeconds()));
            }
            progress=replay.progress();pos=along(progress);
            double angle=direction(along(Math.max(0,progress-2)),along(Math.min(total,progress+5)));
            heading=progress<1?angle:(heading+((angle-heading+540)%360-180)*(1-Math.exp(-dt*12))+360)%360;
            if(progress>=total){paused=true;simButton.setText("Đã đến");}
        }else if(!sim&&originFix!=null&&fresh()){
            double f=Track.fraction(now-motionStart,motionDuration);
            if(drive&&traceRoute){
                progress=fromProgress+(matched-fromProgress)*f;
                if(f<1||progress!=fromProgress){pos=along(progress);if(f==1)fromProgress=progress;}
            }else{
                GeoCoordinates target=drive&&onRoute?along(matched):lastFix;
                pos=originFix==target||f==1?target:mix(originFix,target,f);
            }
            heading=(heading+((targetHeading-heading+540)%360-180)*(1-Math.exp(-dt*5))+360)%360;
            if(f==1)originFix=null;
        }
        if((sim||drive)&&controller.due(now)&&pos!=null)recenter(true);
        boolean moved=pos!=null&&(previous==null||previous!=pos&&distance(previous,pos)>.01
            ||Math.abs((heading-drawnHeading+540)%360-180)>.1);
        if(moved){previous=pos;drawnHeading=heading;vehicle();}
        if(follow&&!loading&&pos!=null&&!controller.touching()){
            // Start looking down at the GPS point until the first trustworthy course.
            boolean raising=three&&pitch<58&&(sim||hasCourse);
            if(raising)pitch=Math.min(58,pitch+Math.min(.1,dt)*40);
            double aim=now<keepZoomUntil||!(sim||drive)?0:junctionTarget;
            double targetCruise=now<keepZoomUntil?0:sim?1:!fresh()?0:Math.min(1,Math.max(0,(kph-2)/15));
            boolean zooming=Math.abs(targetCruise-cruise)>.001;
            if(zooming)cruise+=(targetCruise-cruise)*(1-Math.exp(-Math.min(.1,dt)*2));
            double focusDelta=aim-junctionBlend;
            if(Math.abs(focusDelta)>.001)junctionBlend+=focusDelta*(1-Math.exp(-dt*2.4));
            double delta=(highway?1:0)-highwayBlend;
            boolean changing=Math.abs(delta)>.001;
            if(changing)highwayBlend+=delta*(1-Math.exp(-dt*2.5));
            if(controller.returning()||raising||zooming||tuneSky(now)||changing||Math.abs(focusDelta)>.001||moved)camera();
        }
        if(now-lastUi>(sim&&rate>=4?Math.max(16,250/rate):250)){
            if(vehicle!=null&&(drive||visibleFix!=(sim||fresh())))syncRear();
            updateMode();
            if(!loading){
                double range=map.getCamera().getState().distanceToTargetInMeters;
                if(!follow&&vehicle!=null)sizeVehicle(range);
                boolean cruising=poiGate.update(follow,gpsPanel.state==1&&fresh(),kph,accuracy,now);
                scheme.labels(map.getMapScene(),drive||sim||range>1250||cruising);
            }
            lastUi=now;
            String speedLabel=(sim?(paused?"0":"50"):fresh()?String.valueOf(Math.round(kph)):"–")+"\nkm/h";
            if(!TextUtils.equals(speed.getText(),speedLabel)){
                android.text.SpannableString digits=new android.text.SpannableString(speedLabel);
                digits.setSpan(new android.text.style.RelativeSizeSpan(.42f),speedLabel.indexOf('\n')+1,speedLabel.length(),33);
                speed.setText(digits);
            }
            if(sim||(drive&&onRoute&&fresh())){
                // GPS prompts use the latest accepted fix, independent of display lag.
                double guidance=sim?progress:matched;
                int i=segment(guidance);var turn=turns.higherEntry(i);var lim=limits.floorEntry(i);
                String sign=lim==null||lim.getValue()==0?"–":lim.getValue().toString();
                if(!TextUtils.equals(limit.getText(),sign))limit.setText(sign);
                long left=turn==null?0:Math.round(cumulative[turn.getKey()]-guidance);
                guide(guidance>=total?"✓ Đã đến điểm đích":turn==null?"Theo tuyến HERE":turn.getValue(),turn==null||guidance>=total?-1:left);
                trip.setVisibility(View.VISIBLE);trip.setProgress((int)(1000*guidance/Math.max(1,total)));
                var road=streets.floorEntry(i);
                String street=road==null||TextUtils.isEmpty(road.getValue())?"":"  ·  "+road.getValue();
                events(i,guidance,turn,left,lim==null?0:lim.getValue(),street);
                maneuverArrow(turn==null?-1:turn.getKey(),guidance);
                laneStrip.show(Lanes.visible(laneSource,sim,SystemClock.elapsedRealtime()));
                String remaining=String.format(Locale.US,"%.2f km",Math.max(0,total-guidance)/1000);
                long minutes=Math.max(0,(long)Math.ceil(routes.get(selected).getDuration().getSeconds()*
                        Math.max(0,total-guidance)/Math.max(1,total)/60.));
                String duration=minutes>=60?minutes/60+" giờ "+minutes%60+" phút":minutes+" phút";
                String arrival=android.text.format.DateFormat.format("HH:mm",System.currentTimeMillis()+minutes*60000).toString();
                String title=duration+"   ·   "+remaining+"   ·   "+arrival;
                if(!TextUtils.equals(eta.getText(),title))eta.setText(title);
                String info=(sim?"Mô phỏng":"GPS")+street;
                if(!TextUtils.equals(status.getText(),info))status.setText(info);
            }else if(drive){
                junctionTarget=0;nearMotorway=false;warning(0,0);upNext.setVisibility(View.GONE);clearArrow();laneStrip.show(null);
                eta.setText(routing?"Đang tính lại tuyến…":"Chờ vị trí trên tuyến");
                guide(fresh()?"Không khớp tuyến HERE":"Mất GPS · Vị trí cuối",-1);
                trip.setVisibility(View.GONE);limit.setText("–");status.setText(fresh()?"Tạm dừng chỉ dẫn":"Vị trí cũ · "+(now-fixTime)/1000+" s trước");
            }
            else if(routes.isEmpty()&&destination==null){
                int visible=fresh()?View.GONE:View.VISIBLE;
                if(bottom.getVisibility()!=visible)bottom.setVisibility(visible);
                if(!fresh()&&!TextUtils.equals(status.getText(),"Đang chờ GPS"))status.setText("Đang chờ GPS");
            }
        }
        if(dt>0){frames++;frameSum+=dt;worst=Math.max(worst,dt);if(dt>.05)slow++;}
        if(now-lastMetrics>3000&&frames>0){
            sampleThermal(now);
            diagnostic(RuntimeHealth.Event.SAMPLE);
            double lag=pos==null||!follow?-1:distance(pos,map.getCamera().getState().targetCoordinates);
            Log.i("EVPure",String.format(Locale.US,"sim=%s rate=%d frames=%d seconds=%.3f worstMs=%.1f over50=%d cameraMeters=%.2f follow=%s city=%s day=%s tilt=%.1f bearing=%.1f range=%.1f traffic=%s routes=%d suggest=%d search=%d scenes=%d",
                sim,rate,frames,frameSum,worst*1000,slow,lag,follow,!highway,day,map.getCamera().getState().orientationAtTarget.tilt,map.getCamera().getState().orientationAtTarget.bearing,map.getCamera().getState().distanceToTargetInMeters,traffic,routeCalls,suggestCalls,searchCalls,scenes));
            if(follow&&three&&pos!=null)Log.i("EVPure","farY="+Math.round(horizon*1000)+" scale="+Math.round(lastScale*100)+metric());
            frames=slow=0;frameSum=worst=0;lastMetrics=now;
        }
    }
    @Override protected void onResume(){super.onResume();networkChip();if(map!=null){map.onResume();resumed=true;
        if(!sim&&!fresh()){
            syncRear();
            if(follow&&!drive&&routes.isEmpty()){
                if(curtain.getVisibility()!=View.VISIBLE)launchMs=SystemClock.elapsedRealtime();
                hasCourse=false;pitch=22;
                pos=previous=originFix=null;
                // R34: the curtain only covers the first scene load; afterwards the map stays usable without GPS.
                if(!ready)curtain.setVisibility(View.VISIBLE);
            }
        }
        watch();gpsPanel.watch();waitingLabel();reveal();gpsChip();lastFrame=0;Choreographer.getInstance().postFrameCallback(this);}}
    @Override protected void onPause(){
        poiGate.interruptStop();
        if(gpsPanel!=null)gpsPanel.stop();
        controller.release(SystemClock.elapsedRealtime());resumed=false;
        Choreographer.getInstance().removeFrameCallback(this);
        if(gps!=null&&listening){gps.removeUpdates(this);listening=false;}
        if(map!=null)map.onPause();
        super.onPause();
    }
    @Override protected void onDestroy(){
        if(gps!=null&&listening)gps.removeUpdates(this);
        if(netWatch!=null)try{getSystemService(android.net.ConnectivityManager.class).unregisterNetworkCallback(netWatch);}catch(RuntimeException ignored){}
        if(tone!=null)tone.release();
        generation++;searchId++;network.shutdownNow();ui.removeCallbacksAndMessages(null);
        if(map!=null)map.onDestroy();
        if(SDKNativeEngine.getSharedInstance()!=null)SDKNativeEngine.getSharedInstance().dispose();
        super.onDestroy();
    }
}
