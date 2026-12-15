package com.evcarhud.map3d.pure;

/** R14.9 Navigation Event Engine. Pure Java, monotonic time, shared by GPS and simulation.
 * Decides when an event may fire. Drive decides how it looks and sounds.
 * Every event has a cooldown; road names are debounced; turns, congestion zones
 * and incidents fire once each per route.
 */
final class NavEvents {
    enum Kind { TURN, ROAD, LIMIT, OVERSPEED, CONGESTION, INCIDENT, REROUTE, ARRIVE, GPS, STRUCTURE }
    static final long[] COOLDOWN={1500, 8000, 2500, 20000, 45000, 45000, 12000, 0, 15000, 6000};
    final long[] last=new long[Kind.values().length];
    final boolean[] used=new boolean[last.length];

    int turned=-1, warnedZone=-1, lastLimit, warnedIncident=-1, warnedTunnel=-1, warnedBridge=-1;
    String road="", pendingRoad;
    long pendingSince;
    boolean arrived, gpsWarned;
    int gpsLevel;
    static final long NOTICE_MS=2600;
    private long gpsNoticeUntil;

    void reset(){
        java.util.Arrays.fill(used,false);
        turned=warnedZone=warnedIncident=warnedTunnel=warnedBridge=-1;lastLimit=0;road="";pendingRoad=null;arrived=false;
    }
    /** Cooldown gate for one kind. */
    boolean allow(Kind k,long now){
        int i=k.ordinal();
        if(used[i]&&now-last[i]<COOLDOWN[i])return false;
        used[i]=true;last[i]=now;return true;
    }
    /** Turn alert once per maneuver: 120 m in town, 300 m on motorways. */
    boolean turn(int maneuver,double left,boolean highway,long now){
        if(maneuver<0||maneuver==turned||left<0||left>(highway?300:120))return false;
        if(!allow(Kind.TURN,now))return false;
        turned=maneuver;return true;
    }
    /** Returns the new road name once it has been stable for 1.5 s, else null. */
    String road(String name,long now){
        if(name==null)name="";
        if(name.equals(road)){pendingRoad=null;return null;}
        if(!name.equals(pendingRoad)){pendingRoad=name;pendingSince=now;return null;}
        if(now-pendingSince<1500)return null;
        boolean first=road.isEmpty();
        road=name;pendingRoad=null;
        // The first name of a route is shown by the HUD, not announced.
        return first||name.isEmpty()||!allow(Kind.ROAD,now)?null:name;
    }
    /** True when a posted limit changes between two known values. Unknown (0) never fires. */
    boolean limit(int posted,long now){
        int before=lastLimit;
        if(posted>0)lastLimit=posted;
        return posted>0&&before>0&&posted!=before&&allow(Kind.LIMIT,now);
    }
    /** HERE jam factor 0..10: below 5 is free flow for the purpose of warnings. */
    static String jamLabel(double jam){
        return jam>=10?"Đường bị chặn":jam>=8?"Ùn tắc":jam>=5?"Giao thông chậm":null;
    }
    /** First congestion zone that starts ahead within the horizon. Each zone fires once. */
    int congestion(double[] start,double[] jam,double at,boolean highway,long now){
        if(start==null)return -1;
        double horizon=highway?2000:800;
        for(int i=0;i<start.length;i++){
            if(start[i]<at+30)continue;
            if(start[i]>at+horizon)break;
            if(jamLabel(jam[i])==null||i<=warnedZone)return -1;
            if(!allow(Kind.CONGESTION,now))return -1;
            warnedZone=i;return i;
        }
        return -1;
    }
    /** First incident ahead within 600 m (1500 m on motorways). Each fires once. */
    int incident(double[] at,double position,boolean highway,long now){
        if(at==null)return -1;
        for(int i=0;i<at.length;i++){
            if(at[i]<position+20)continue;
            if(at[i]>position+(highway?1500:600))break;
            if(i<=warnedIncident||!allow(Kind.INCIDENT,now))return -1;
            warnedIncident=i;return i;
        }
        return -1;
    }
    /** R17 GPS signal events from SatellitePanel states (0 searching, 1 good, 2 weak, 3 lost).
     * Returns 2 or 3 to warn when the signal gets worse (15 s cooldown), 1 for a recovery notice
     * only after a warning, otherwise 0. Not reset per route: the signal outlives a route. */
    int gps(int before,int state,long now){
        if(state>=2&&state>before&&before>=1){
            int i=Kind.GPS.ordinal();
            boolean cooled=!used[i]||now-last[i]>=COOLDOWN[i];
            // Escalation (weak then lost) always speaks; the same level again waits 15 s.
            if(!cooled&&state<=gpsLevel)return 0;
            used[i]=true;last[i]=now;gpsLevel=state;
            gpsNoticeUntil=now+NOTICE_MS;
            gpsWarned=true;return state;
        }
        if(state==1&&before>=2&&gpsWarned){gpsWarned=false;gpsNoticeUntil=now+NOTICE_MS;return 1;}
        return 0;
    }
    /** Check before consuming a structure. Re-evaluate its distance when GPS recovers. */
    boolean canAnnounceStructure(boolean simulation,int gpsState,long now){
        return simulation || gpsState==1 && now>=gpsNoticeUntil;
    }
    /** R20: tunnel or bridge ahead (HERE route attributes). Each structure fires once per route. */
    boolean structure(RoadSpans.Kind kind,int index,long now){
        if(index<0)return false;
        if(index<=(kind==RoadSpans.Kind.TUNNEL?warnedTunnel:warnedBridge))return false;
        if(!allow(Kind.STRUCTURE,now))return false;
        if(kind==RoadSpans.Kind.TUNNEL)warnedTunnel=index;else warnedBridge=index;
        return true;
    }
    boolean arrive(boolean done){
        if(!done||arrived)return false;
        arrived=true;return true;
    }
    /** Traffic snapshot taken with the route. Older data is not used for warnings. */
    static boolean fresh(long routedAt,long now){return routedAt>0&&now-routedAt<15*60_000L;}
}
