package com.evcarhud.map3d.pure;

import android.util.Log;
import com.here.sdk.mapview.*;
import java.util.*;
import org.json.JSONObject;

/** Changes only the HERE scheme. No replacement tiles or road geometry. */
final class SceneStyle {
    private Boolean compact;
    private boolean elevated=true;
    void buildings(MapScene scene,boolean show){
        if(show==elevated)return;
        if(show)scene.enableFeatures(Collections.singletonMap(MapFeatures.EXTRUDED_BUILDINGS,MapFeatureModes.EXTRUDED_BUILDINGS_ALL));
        else scene.disableFeatures(Collections.singletonList(MapFeatures.EXTRUDED_BUILDINGS));
        elevated=show;
        Log.i("EVPure","buildings="+show);
    }
    void apply(MapScene scene, boolean day, boolean moving) {
        compact=null;casting=null;elevated=true;
        Map<String,String> flags=new HashMap<>();
        flags.put(MapFeatures.EXTRUDED_BUILDINGS,MapFeatureModes.EXTRUDED_BUILDINGS_ALL);
        flags.put(MapFeatures.TRAFFIC_LIGHTS,MapFeatureModes.TRAFFIC_LIGHTS_ALL);
        flags.put(MapFeatures.ROAD_EXIT_LABELS,MapFeatureModes.ROAD_EXIT_LABELS_ALL);
        // SSAO is deliberately off on mobile. Compare the VF7 GPU samples in the handoff.
        scene.enableFeatures(flags);
        try {
            JSONObject defs=new JSONObject();
            // R25: refine outlines without changing HERE road widths.
            for(Map.Entry<String,Object> e:RoadStyle.definitions(day).entrySet())defs.put(e.getKey(),json(e.getValue()));
            // Compensate for thinner outlines with a less saturated, lighter roof.
            defs.put("ExtrudedBuilding.Color",day?"#cad4de":"#495f73");
            defs.put("ExtrudedBuilding.Outline.Color",day?"#a2b3c3":"#536f8a");
            defs.put("ExtrudedBuilding.Outline.Width",.55);
            defs.put("ExtrudedBuilding.Outline.Lighting.Enabled",day);
            defs.put("Building.Color",day?"#d3dfe9":"#22394d");
            // R14.8 depth: HERE directional lighting separates sunlit walls, shaded walls and roofs.
            // Both schemes read the *.Day keys while the day cycle is off.
            defs.put("ExtrudedBuilding.Ambient.Factor.Day",day?.60:.57);
            defs.put("ExtrudedBuilding.Diffuse.Factor.Day",day?.54:.60);
            defs.put("ExtrudedBuilding.Gradient.Ambient.Factor.Day",day?.60:.57);
            defs.put("ExtrudedBuilding.Gradient.Diffuse.Factor.Day",day?.54:.60);
            defs.put("ExtrudedBuilding.Specular.Factor",day?.12:.08);
            defs.put("ExtrudedBuilding.Roof.Shininess",day?14:8);
            defs.put("ExtrudedBuilding.FakeAO.Height",9);
            defs.put("3dBuilding.Gradient.Darken.Factor",day?.82:1.15);
            defs.put("3dBuilding.Gradient.FadeOut.Factor",day?.52:.32);
            defs.put("3dBuilding.FakeAO.FadeOut.Factor",day?.5:.45);
            // Fade far blocks earlier: fewer distant volumes to shade and a calmer skyline.
            defs.put("ExtrudedBuilding.FadeDistance.Start",.45);
            defs.put("ExtrudedBuilding.FadeDistance.Far",.65);
            defs.put("Fog.Density",day?.55:.75);
            defs.put("Fog.Distance.Color",day?"#c6d2de":"#0d1a29");
            // R22: day scene about 25% darker (owner feedback): deeper sky, softer haze, less glaring walls.
            if(day){
                defs.put("Sky.Top.Color.Day","#1b5c9e");
                defs.put("Sky.Intermediate.Color.Day","#9fbad6");
                defs.put("Sky.Bottom.Color.Day","#c4d0dc");
            }
            // Landscape from HERE land use polygons only. No synthetic trees.
            defs.put("Park.Color",day?"#b4e6c3":"#134239");
            defs.put("Woodland.Color",day?"#bfeccb":"#103b33");
            defs.put("GolfCourse.Color",day?"#b3e8d2":"#134239");
            defs.put("Water.0m.Color",day?"#8ccff7":"#163f62");
            // Elevated and covered roads as tagged by HERE.
            for(int i=0;i<5;i++){
                defs.put("Street.Category"+i+".Bridge.Color",day?"#3c4d6466":"#000a1499");
                defs.put("Street.Category"+i+".Tunnel.Color",day?"#c9d1dc":"#3b4858");
                defs.put("Street.Category"+i+".Tunnel.Outline.Color",day?"#8e9bb0":"#202c3a");
            }
            defs.put("Street.Category0.Bridge.Outline.Width",1.7);
            defs.put("Street.Category1.Bridge.Outline.Width",1.5);
            defs.put("General.Labels.Scale.Factor",.94);
            defs.put("Traffic.Flow.Free.Color","#22bf66");
            defs.put("Traffic.Flow.Minor.Color","#ffc338");
            defs.put("Traffic.Flow.Slow.Color","#ff9b22");
            defs.put("Traffic.Flow.Queuing.Color","#fa3838");
            defs.put("Traffic.Flow.Stationary.Color","#ac1226");
            defs.put("Traffic.Flow.Blocking.Color","#82071d");
            Style custom=JsonStyleFactory.createFromString(new JSONObject().put("definitions",defs).toString());
            scene.getStyle().update(custom);
            Log.i("EVPure","HERE style applied day="+day);
        }catch(Exception e){Log.w("EVPure","HERE scheme fallback "+e.getClass().getSimpleName());}
        MapSceneLights lights=scene.getLights();
        if(lights!=null){
            lights.setDirection(MapSceneLights.Category.MAIN,new MapSceneLights.Direction(day?130:212,day?47:32),
                error->Log.i("EVPure","light direction error="+error));
        }
        shadows(scene,shadows);
        labels(scene,moving);
    }
    static Object json(Object v){
        if(!(v instanceof List))return v;
        org.json.JSONArray a=new org.json.JSONArray();
        for(Object x:(List<?>)v)a.put(json(x));
        return a;
    }
    boolean shadows;
    private Boolean casting;
    /** HERE building shadows. Off by default: costly on SwiftShader, measure on the target phone. */
    // R14.8: HERE SHADOWS_ALL crashed the VF7 SwiftShader emulator host twice. Never enable it there.
    static final boolean EMULATOR="ranchu".equals(android.os.Build.HARDWARE)||"goldfish".equals(android.os.Build.HARDWARE);
    void shadows(MapScene scene,boolean on){
        shadows=on;
        if(EMULATOR)on=false;
        if(casting!=null&&casting==on)return;
        if(on)scene.enableFeatures(Collections.singletonMap(MapFeatures.SHADOWS,MapFeatureModes.SHADOWS_ALL));
        else scene.disableFeatures(Collections.singletonList(MapFeatures.SHADOWS));
        casting=on;
        Log.i("EVPure","shadows="+on);
    }
    void labels(MapScene scene,boolean hide){
        if(compact!=null&&compact==hide)return;
        // The packaged Explore 4.28 normal schemes use this layer for place icons.
        scene.setLayerVisibility("tilezen_points",hide?VisibilityState.HIDDEN:VisibilityState.VISIBLE);
        if(hide)scene.disableFeatures(Collections.singletonList(MapFeatures.HOUSE_NUMBERS));
        else scene.enableFeatures(Collections.singletonMap(MapFeatures.HOUSE_NUMBERS,MapFeatureModes.HOUSE_NUMBERS_ALL));
        compact=hide;
        Log.i("EVPure","poiHidden="+hide);
    }
}
