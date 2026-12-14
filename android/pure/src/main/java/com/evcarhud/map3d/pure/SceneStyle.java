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
        compact=null;elevated=true;
        Map<String,String> flags=new HashMap<>();
        flags.put(MapFeatures.EXTRUDED_BUILDINGS,MapFeatureModes.EXTRUDED_BUILDINGS_ALL);
        flags.put(MapFeatures.TRAFFIC_LIGHTS,MapFeatureModes.TRAFFIC_LIGHTS_ALL);
        flags.put(MapFeatures.ROAD_EXIT_LABELS,MapFeatureModes.ROAD_EXIT_LABELS_ALL);
        // SSAO is deliberately off on mobile. Compare the VF7 GPU samples in the handoff.
        scene.enableFeatures(flags);
        try {
            JSONObject defs=new JSONObject();
            String[] surface=day?new String[]{"#ffd381","#ffe3a9","#ece3cf","#bccddd","#b4c6da"}
                :new String[]{"#808eaa","#798fa7","#657e97","#546e86","#455c71"};
            for(int i=0;i<5;i++){
                defs.put("Street.Category"+i+".Color",surface[i]);
                defs.put("Street.Category"+i+".Outline.Color",day?"#aebdcf":"#273f56");
            }
            defs.put("ExtrudedBuilding.Color",day?"#d6e1ec":"#335571");
            defs.put("ExtrudedBuilding.Outline.Color",day?"#91a6bb":"#192e43");
            defs.put("Building.Color",day?"#d3dfe9":"#22394d");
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
        labels(scene,moving);
    }
    void labels(MapScene scene,boolean hide){
        if(compact!=null&&compact==hide)return;
        // The packaged Explore 4.28 normal schemes use this layer for place icons.
        scene.setLayerVisibility("tilezen_points",hide?VisibilityState.HIDDEN:VisibilityState.VISIBLE);
        if(hide)scene.disableFeatures(Collections.singletonList(MapFeatures.HOUSE_NUMBERS));
        else scene.enableFeatures(Collections.singletonMap(MapFeatures.HOUSE_NUMBERS,MapFeatureModes.HOUSE_NUMBERS_ALL));
        compact=hide;
    }
}
