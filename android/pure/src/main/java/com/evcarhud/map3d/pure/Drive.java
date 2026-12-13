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
    MapView map;
    RoutingEngine engine;
    LocationManager gps;
    FrameLayout root;
    LinearLayout panel, choices, tools, actions, results, shortcuts;
    EditText query;
    TextView status, speed, limit, followButton, rateButton, simButton, go, mode, theme, tilt, trafficButton, banner;
    final Handler ui=new Handler(Looper.getMainLooper());
    final ExecutorService network=Executors.newFixedThreadPool(2);
    final List<MapPolyline> lines=new ArrayList<>();
    final int[] colors={0xff24d783,0xffffa321,0xffb582ff};
    List<Route> routes=Collections.emptyList();
    int selected, generation, searchId, rate=1, routeCalls, suggestCalls, searchCalls, scenes, fixes;
    boolean ready, day, traffic, highway, three=true, follow=true, sim, paused, drive, resumed, loading;
    GeoCoordinates pos, destination, lastFix, previous;
    double heading, targetHeading, kph, progress, zoom=1, total;
    long fixTime, lastFrame, lastUi, lastMetrics;
    MapMarker3D vehicle;
    boolean fsd, autoRoad=true, junction;
    long lastCamera, roadSince;
    boolean roadCandidate;
    static double clamp(double v,double lo,double hi){return Math.max(lo,Math.min(hi,v));}
    static double angleDelta(double from,double to){return ((to-from+540)%360)-180;}

    List<GeoCoordinates> points;
    double[] cumulative;
    final TreeMap<Integer,String> turns=new TreeMap<>();
    final TreeMap<Integer,Integer> limits=new TreeMap<>();
    static final int NAVY=0xf3101c30, GREEN=0xff24d783;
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
        v.setGravity(Gravity.CENTER);v.setMinHeight(dp(42));v.setPadding(dp(5),dp(3),dp(5),dp(3));
        background(v,0xff1e3047,14);
        LinearLayout.LayoutParams lp=parent.getOrientation()==1?new LinearLayout.LayoutParams(-1,-2):new LinearLayout.LayoutParams(0,-2,1);
        lp.setMargins(dp(2),dp(2),dp(2),dp(2));parent.addView(v,lp);
        if(action!=null)v.setOnClickListener(x->action.run());return v;
    }
    void note(String msg){Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN);
        root=new FrameLayout(this);setContentView(root);
        try{
            SDKNativeEngine.makeSharedInstance(this,new SDKOptions(AuthenticationMode.withKeySecret(BuildConfig.HERE_ACCESS_KEY_ID,BuildConfig.HERE_ACCESS_KEY_SECRET)));
            map=new MapView(this);map.onCreate(state);root.addView(map);
            engine=new RoutingEngine();
        }catch(Exception e){note("Không khởi tạo được HERE");finish();return;}
        gps=getSystemService(LocationManager.class);
        layout();
        map.setOnTouchListener((v,event)->{
            if(event.getActionMasked()==MotionEvent.ACTION_DOWN)setFollow(false);
            return false;
        });
        load();
        if(!precise())requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},1);
    }
    void layout(){
        panel=row(null,true);background(panel,NAVY,20);panel.setPadding(dp(6),dp(6),dp(6),dp(6));
        place(panel,Gravity.TOP|Gravity.CENTER_HORIZONTAL,Math.min(dp(550),getResources().getDisplayMetrics().widthPixels-dp(84)),9,0);
        LinearLayout field=row(panel,false);
        query=new EditText(this);query.setHint("EVCarHUD  •  Nhập điểm đến");query.setSingleLine();query.setTextSize(16);
        query.setTextColor(Color.WHITE);query.setHintTextColor(0xffaabace);
        field.addView(query,new LinearLayout.LayoutParams(0,dp(44),3.4f));
        background(button(field,"Tìm",()->search(false)),0xff2363ee,14);
        query.setOnEditorActionListener((v,i,e)->{search(false);return true;});
        query.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(Editable s){
                int id=++searchId; results.removeAllViews();
                if(s.length()>=3&&query.hasFocus())ui.postDelayed(()->{if(id==searchId)search(true);},550);
            }
        });
        shortcuts=row(panel,false);
        for(String name:new String[]{"Nhà","Công ty","Nơi lưu","Lịch sử"}){
            TextView v=button(shortcuts,name,()->saved(name,false));
            v.setOnLongClickListener(x->{saved(name,true);return true;});
        }
        results=row(panel,true);
        LinearLayout top=row(null,true);banner=button(top,"",null);background(banner,NAVY,16);
        place(top,Gravity.TOP|Gravity.CENTER_HORIZONTAL,Math.min(dp(440),getResources().getDisplayMetrics().widthPixels-dp(110)),8,0);banner.setVisibility(View.GONE);
        tools=row(null,true);place(tools,Gravity.END|Gravity.CENTER_VERTICAL,dp(61),0,0);
        button(tools,"＋",()->scale(.73));button(tools,"−",()->scale(1.37));
        followButton=button(tools,"◎",()->{zoom=1;setFollow(true);camera();});
        tilt=button(tools,"3D",()->{three=!three;tilt.setText(three?"3D":"2D");camera();});
        mode=button(tools,"Auto",()->{if(autoRoad){autoRoad=false;highway=false;}else if(!highway){highway=true;}else{autoRoad=true;roadSince=0;}mode.setText(autoRoad?"Auto":highway?"Xa lộ":"City");if(follow)camera();});
        theme=button(tools,"☀",()->{if(!loading){day=!day;load();}});
        trafficButton=button(tools,"GT",()->{traffic=!traffic;features();});
        LinearLayout bottom=row(null,true);background(bottom,NAVY,18);place(bottom,Gravity.BOTTOM,-1,0,7);
        status=button(bottom,"EVCarHUD  •  HERE Explore  •  Đang tải",null);
        choices=row(bottom,false);actions=row(bottom,false);
        simButton=button(actions,"▶ Thử",this::simulate);
        rateButton=button(actions,"1×",()->{rate=rate==4?1:rate*2;rateButton.setText(rate+"×");});
        go=button(actions,"▲ Bắt đầu",this::startGps);background(go,0xff147950,12);
        button(actions,"Hủy",this::clear);
        actions.setVisibility(View.GONE);
        speed=sign(88,0xff30dd8c,14,150);limit=sign(55,0xfff23a42,73,205);
        setFollow(true);
    }
    TextView sign(int size,int edge,int left,int bottom){
        TextView v=new TextView(this);v.setGravity(Gravity.CENTER);v.setTextSize(size>60?18:20);
        v.setTextColor(size>60?Color.WHITE:NAVY);v.setText("–");
        GradientDrawable circle=new GradientDrawable();circle.setShape(GradientDrawable.OVAL);
        circle.setStroke(dp(4),edge);circle.setColor(size>60?NAVY:Color.WHITE);v.setBackground(circle);
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(dp(size),dp(size),Gravity.BOTTOM|Gravity.START);
        lp.setMargins(dp(left),0,0,dp(bottom));root.addView(v,lp);return v;
    }
    void load(){
        loading=true;scenes++;
        map.getMapScene().loadScene(day?MapScheme.NORMAL_DAY:MapScheme.NORMAL_NIGHT,error->{
            if(isDestroyed())return;
            loading=false;
            if(error!=null){note("Không tải được bản đồ HERE");return;}
            boolean initial=!ready;ready=true;features();theme.setText(day?"☾":"☀");
            if(initial&&pos==null)map.getCamera().lookAt(new GeoCoordinates(10.7769,106.7009),new MapMeasure(MapMeasure.Kind.DISTANCE_IN_METERS,9000));
            else if(follow)camera();
            if(!routes.isEmpty())draw();
        });
    }
    void features(){
        if(!ready)return;
        MapScene scene=map.getMapScene();
        scene.enableFeatures(Collections.singletonMap(MapFeatures.EXTRUDED_BUILDINGS,MapFeatureModes.EXTRUDED_BUILDINGS_ALL));
        if(traffic)scene.enableFeatures(Collections.singletonMap(MapFeatures.TRAFFIC_FLOW,MapFeatureModes.TRAFFIC_FLOW_WITH_FREE_FLOW));
        else scene.disableFeatures(Collections.singletonList(MapFeatures.TRAFFIC_FLOW));
        trafficButton.setTextColor(traffic?GREEN:Color.WHITE);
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
    void search(boolean suggest){
        final String q=query.getText().toString().trim();
        if(!ready||q.length()<2)return;
        final GeoCoordinates at=lastFix!=null?lastFix:map.getCamera().getState().targetCoordinates;
        int id=++searchId;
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
            }catch(Exception e){ui.post(()->{if(id==searchId)note("Không kết nối được tìm kiếm HERE");});}
            finally{if(c!=null)c.disconnect();}
        });
    }
    void select(String name,GeoCoordinates target){
        if(!fresh()){note("Cần GPS mới để chọn điểm đến");return;}
        query.clearFocus();query.setText(name);searchId++;results.removeAllViews();
        getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(query.getWindowToken(),0);
        destination=target;
        try{getPreferences(0).edit().putString("Lịch sử",new JSONArray().put(name).put(target.latitude).put(target.longitude).toString()).apply();}catch(Exception ignored){}
        
        route(lastFix);
    }
    void route(GeoCoordinates origin){
        if(!routes.isEmpty()){routes=Collections.emptyList();draw();actions.setVisibility(View.GONE);choices.removeAllViews();}
        int ticket=++generation;
        status.setText("Đang tính tuyến HERE…");routeCalls++;
        RoutingOptions opts=RoutingOptions.fromDefaultParameterConfiguration();
        opts.routeOptions.alternatives=2;opts.routeOptions.optimizationMode=OptimizationMode.FASTEST;
        opts.transportSpecification.transportMode=com.here.sdk.transport.TransportMode.CAR;
        opts.textOptions.language=com.here.sdk.core.LanguageCode.VI_VN;
        engine.calculateRoute(Arrays.asList(new Waypoint(origin),new Waypoint(destination)),opts,(CalculateRouteCallback)(err,list)->{
            if(ticket!=generation||isDestroyed())return;
            if(err!=null||list==null||list.isEmpty()){status.setText("Không có tuyến HERE");return;}
            routes=list;selected=0;
            Log.i("EVPure","route requested=3 received="+routes.size());
            choices.removeAllViews();
            for(int i=0;i<Math.min(3,routes.size());i++){
                final int index=i;Route r=routes.get(i);
                TextView b=button(choices,String.format(Locale.US,"Tuyến %d  ·  %d phút\n%.1f km",i+1,(r.getDuration().getSeconds()+59)/60,r.getLengthInMeters()/1000.),()->choose(index));
                b.setTextColor(colors[i]);
            }
            choose(0);
        });
    }
    void choose(int index){
        selected=index;progress=0;
        Route r=routes.get(index);points=r.getGeometry().vertices;
        cumulative=new double[points.size()];
        for(int i=1;i<points.size();i++)cumulative[i]=cumulative[i-1]+distance(points.get(i-1),points.get(i));
        total=cumulative[points.size()-1];turns.clear();limits.clear();
        int base=0;
        for(Section s:r.getSections()){
            for(Maneuver m:s.getManeuvers())if(m.getText()!=null)turns.put(base+m.getOffset(),m.getText());
            for(Span span:s.getSpans()){
                Double value=span.getSpeedLimitInMetersPerSecond();
                limits.put(base+span.getSectionPolylineOffset(),value==null?0:(int)Math.round(value*3.6));
            }
            base+=s.getGeometry().vertices.size()-1;
        }
        for(int i=0;i<choices.getChildCount();i++)background(choices.getChildAt(i),i==index?0xff304762:0xff17283d,12);
        actions.setVisibility(View.VISIBLE);status.setText("HERE  •  Tuyến "+(index+1)+" / "+routes.size());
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
                var style=new MapPolyline.SolidRepresentation(
                    new MapMeasureDependentRenderSize(RenderSize.Unit.PIXELS,dp(i==selected?6:4)),
                    com.here.sdk.core.Color.valueOf(i==selected?colors[i]:colors[i]&0x99ffffff),LineCap.ROUND);
                MapPolyline p;
                if(lines.size()==routes.size()){
                    p=lines.get(i);p.setRepresentation(style);
                }else if((drive||sim)&&lines.size()==1){
                    p=lines.get(0);p.setRepresentation(style);
                }else{
                    p=new MapPolyline(routes.get(i).getGeometry(),style);
                    map.getMapScene().addMapPolyline(p);
                }
                p.setDrawOrder(i==selected?100:40);next.add(p);
            }catch(Exception e){note("Không vẽ được tuyến HERE");}
        }
        for(MapPolyline p:lines)if(!next.contains(p))map.getMapScene().removeMapPolyline(p);
        lines.clear();lines.addAll(next);
    }
    void setFollow(boolean enabled){follow=enabled;lastCamera=0;followButton.setTextColor(enabled?GREEN:Color.WHITE);}
    void scale(double factor){
        if(!ready||loading)return;
        setFollow(false);
        var state=map.getCamera().getState();
        map.getCamera().lookAt(state.targetCoordinates,new GeoOrientationUpdate(state.orientationAtTarget.bearing,state.orientationAtTarget.tilt),new MapMeasure(MapMeasure.Kind.DISTANCE_IN_METERS,clamp(state.distanceToTargetInMeters*factor,30,200000)));
    }
    void camera(){
        if(!ready||loading||map.getWidth()==0||map.getHeight()==0)return;
        var cam=map.getCamera();var state=cam.getState();
        boolean locked=follow&&pos!=null;
        if(!locked){
            cam.setOrientationAtTarget(new GeoOrientationUpdate(null,three?(highway?60.:54.):0.));
            return;
        }
        long now=SystemClock.elapsedRealtime();
        double v=sim?(paused?0:50):fresh()?Math.max(0,kph):0;
        if(v>=5||sim||drive)fsd=true;
        if(autoRoad && (sim||fresh())){
            boolean candidate=highway?v>65:v>=80;
            if(candidate==highway){roadSince=0;}
            else if(roadSince==0||roadCandidate!=candidate){roadCandidate=candidate;roadSince=now;}
            else if(now-roadSince>=2500){highway=candidate;roadSince=0;}
        }
        mode.setText(autoRoad?(highway?"A · Xa lộ":"A · City"):(highway?"Xa lộ":"City"));
        double nextTurn=Double.POSITIVE_INFINITY;
        if((sim||drive)&&points!=null&&cumulative!=null&&points.size()>1){
            var next=turns.higherEntry(segment(progress));
            if(next!=null)nextTurn=Math.max(0,cumulative[Math.min(next.getKey(),cumulative.length-1)]-progress);
        }
        // GPS route progress is not yet matched; junction is enabled only for replay.
        junction=sim&&(junction?nextTurn<180:nextTurn<100);
        double targetRange=fsd?(highway?clamp(380+v*2,440,650):clamp(155+v*1.5,155,260)):350;
        if(junction)targetRange=135;
        double targetTilt=three?(fsd?(junction?48:highway?60:54):42):0;
        double dt=lastCamera==0?.033:clamp((now-lastCamera)/1000.,.001,.1);
        lastCamera=now;
        double blend=1-Math.exp(-dt*3);
        double range=state.distanceToTargetInMeters+(targetRange*zoom-state.distanceToTargetInMeters)*blend;
        double bearing=(state.orientationAtTarget.bearing+angleDelta(state.orientationAtTarget.bearing,heading)*blend+360)%360;
        double pitch=state.orientationAtTarget.tilt+(targetTilt-state.orientationAtTarget.tilt)*blend;
        cam.setPrincipalPoint(new Point2D(map.getWidth()*.5,map.getHeight()*(fsd&&three?.72:.50)));
        cam.lookAt(pos,new GeoOrientationUpdate(bearing,pitch),new MapMeasure(MapMeasure.Kind.DISTANCE_IN_METERS,Math.max(30,range)));
    }
    void active(){
        panel.setVisibility(View.GONE);choices.setVisibility(View.GONE);banner.setVisibility(View.VISIBLE);
        go.setVisibility(drive?View.GONE:View.VISIBLE);rateButton.setVisibility(sim?View.VISIBLE:View.GONE);simButton.setVisibility(sim?View.VISIBLE:View.GONE);
        setFollow(true);draw();camera();
    }
    void simulate(){
        if(sim){if(progress>=total)progress=0;paused=!paused;}
        else{if(points==null||points.size()<2)return;sim=true;paused=false;drive=false;progress=0;pos=along(0);heading=direction(points.get(0),points.get(1));active();}
        simButton.setText(paused?"▶ Tiếp":"Ⅱ Dừng");
    }
    void startGps(){
        if(!fresh()){note("Đang chờ GPS chính xác");return;}
        sim=paused=false;drive=true;pos=lastFix;heading=targetHeading;active();
        note("Theo dõi GPS trên tuyến · Explore chưa có dẫn đường từng chặng");
    }
    void clear(){
        generation++;searchId++;drive=sim=paused=false;fsd=junction=false;zoom=1;routes=Collections.emptyList();points=null;destination=null;
        panel.setVisibility(View.VISIBLE);choices.removeAllViews();choices.setVisibility(View.VISIBLE);
        banner.setVisibility(View.GONE);actions.setVisibility(View.GONE);simButton.setText("▶ Thử");
        for(int i=0;i<actions.getChildCount();i++)actions.getChildAt(i).setVisibility(View.VISIBLE);
        status.setText("EVCarHUD  •  HERE Explore");limit.setText("–");query.clearFocus();query.setText("");
        draw();pos=lastFix;heading=targetHeading;setFollow(true);camera();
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
    int segment(double d){int i=Arrays.binarySearch(cumulative,d);if(i<0)i=-i-2;return Math.max(0,Math.min(points.size()-2,i));}
    GeoCoordinates along(double d){
        int i=segment(d);
        return mix(points.get(i),points.get(i+1),Math.min(1,Math.max(0,(d-cumulative[i])/Math.max(.001,cumulative[i+1]-cumulative[i]))));
    }
    boolean precise(){return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED;}
    boolean fresh(){return lastFix!=null&&SystemClock.elapsedRealtime()-fixTime<5000;}
    void watch(){
        if(gps!=null&&resumed&&precise())gps.requestLocationUpdates(LocationManager.GPS_PROVIDER,500,0,this);
    }
    @Override public void onRequestPermissionsResult(int req,String[] perms,int[] grant){super.onRequestPermissionsResult(req,perms,grant);watch();}
    @Override public void onProviderDisabled(String p){}
    @Override public void onProviderEnabled(String p){}
    @Override public void onStatusChanged(String p,int s,Bundle b){}
    @Override public void onLocationChanged(Location l){
        long at=l.getElapsedRealtimeNanos()/1000000,age=SystemClock.elapsedRealtime()-at;
        if(at<=fixTime||age>5000||l.getAccuracy()>60)return;
        GeoCoordinates next=new GeoCoordinates(l.getLatitude(),l.getLongitude());
        double moved=lastFix==null?0:distance(lastFix,next);
        double velocity=l.hasSpeed()?l.getSpeed():moved*1000/Math.max(1,at-fixTime);
        if(lastFix!=null&&velocity<.6&&moved<Math.max(3,l.getAccuracy()))next=lastFix;
        else if(velocity>.6&&l.hasBearing())targetHeading=l.getBearing();
        else if(moved>4)targetHeading=direction(lastFix,next);
        fixes++;kph=velocity*3.6;lastFix=next;fixTime=at;
        Log.i("EVPure","gps="+fixes+" ageMs="+age+" accuracy="+l.getAccuracy());
        if(!sim&&pos==null){pos=next;heading=targetHeading;if(follow)camera();}
    }
    void vehicle(){
        if(vehicle==null){
            try{
                vehicle=new MapMarker3D(pos,new MapMarker3DModel("reality_suv.obj","reality_suv.png"),10,RenderSize.Unit.DENSITY_INDEPENDENT_PIXELS);
                vehicle.setDepthCheckEnabled(false);map.getMapScene().addMapMarker3d(vehicle);
            }catch(Exception e){Log.w("EVPure","SUV unavailable");return;}
        }
        vehicle.setCoordinates(pos);vehicle.setBearing(heading);
    }
    int frames,slow;double frameSum,worst;
    @Override public void doFrame(long nanos){
        if(!resumed)return;
        Choreographer.getInstance().postFrameCallback(this);
        long now=SystemClock.elapsedRealtime();
        double dt=lastFrame==0?0:clamp((nanos-lastFrame)/1e9,0,.1);lastFrame=nanos;
        if(!ready||loading)return;
        if(sim&&!paused){
            progress=Math.min(total,progress+dt*50/3.6*rate);pos=along(progress);
            double angle=direction(along(Math.max(0,progress-2)),along(Math.min(total,progress+5)));
            heading=progress<1?angle:(heading+((angle-heading+540)%360-180)*(1-Math.exp(-dt*12))+360)%360;
            if(progress>=total){paused=true;simButton.setText("Đã đến");}
        }else if(!sim&&fresh()){
            double f=1-Math.exp(-dt*5);
            pos=pos==null||distance(pos,lastFix)<.05?lastFix:mix(pos,lastFix,f);
            heading=(heading+((targetHeading-heading+540)%360-180)*f+360)%360;
        }
        if(pos!=null){
            // Update heading even when the position is stationary.
            previous=pos;vehicle();
            if(follow && (lastCamera==0||now-lastCamera>=33))camera();
        }
        if(now-lastUi>250){
            lastUi=now;speed.setText((sim?(paused?"0":"50"):fresh()?String.valueOf(Math.round(kph)):"–")+"\nkm/h");
            if(sim&&points!=null&&points.size()>1){
                int i=segment(progress);var turn=turns.higherEntry(i);var lim=limits.floorEntry(i);
                limit.setText(lim==null||lim.getValue()==0?"–":lim.getValue().toString());
                banner.setText(progress>=total?"Đã đến":turn==null?"Theo tuyến HERE":Math.round(cumulative[Math.min(turn.getKey(),cumulative.length-1)]-progress)+" m  •  "+turn.getValue());
                status.setText(String.format(Locale.US,"Mô phỏng  ·  %.2f km còn lại",(total-progress)/1000));
            }else if(drive){banner.setText(fresh()?"Theo dõi GPS  •  HERE Explore":"GPS yếu");limit.setText("–");status.setText("Chưa có hướng dẫn từng chặng");}
            else if(routes.isEmpty()&&generation==0)status.setText("EVCarHUD  •  "+(fresh()?"GPS đã sẵn sàng":"Đang chờ GPS"));
        }
        if(dt>0){frames++;frameSum+=dt;worst=Math.max(worst,dt);if(dt>.05)slow++;}
        if(now-lastMetrics>3000&&frames>0){
            double lag=pos==null||!follow?-1:distance(pos,map.getCamera().getState().targetCoordinates);
            Log.i("EVPure",String.format(Locale.US,"sim=%s rate=%d frames=%d seconds=%.3f worstMs=%.1f over50=%d cameraMeters=%.2f follow=%s city=%s day=%s tilt=%.1f bearing=%.1f range=%.1f traffic=%s routes=%d suggest=%d search=%d scenes=%d",
                sim,rate,frames,frameSum,worst*1000,slow,lag,follow,!highway,day,map.getCamera().getState().orientationAtTarget.tilt,map.getCamera().getState().orientationAtTarget.bearing,map.getCamera().getState().distanceToTargetInMeters,traffic,routeCalls,suggestCalls,searchCalls,scenes));
            frames=slow=0;frameSum=worst=0;lastMetrics=now;
        }
    }
    @Override protected void onResume(){super.onResume();if(map!=null){map.onResume();resumed=true;watch();lastFrame=0;Choreographer.getInstance().postFrameCallback(this);}}
    @Override protected void onPause(){resumed=false;Choreographer.getInstance().removeFrameCallback(this);if(gps!=null)gps.removeUpdates(this);if(map!=null)map.onPause();super.onPause();}
    @Override protected void onDestroy(){
        generation++;searchId++;network.shutdownNow();ui.removeCallbacksAndMessages(null);
        if(map!=null)map.onDestroy();
        if(SDKNativeEngine.getSharedInstance()!=null)SDKNativeEngine.getSharedInstance().dispose();
        super.onDestroy();
    }
}
