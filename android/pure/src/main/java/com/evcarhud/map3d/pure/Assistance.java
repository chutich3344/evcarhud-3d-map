package com.evcarhud.map3d.pure;

/** Navigation decisions use monotonic time. No device, audio or map dependencies. */
final class Assistance {
    int missCount;
    long firstMiss=-1, lastMiss=-1, nextRoute, nextTone;
    boolean speeding;

    void reset() {
        firstMiss=lastMiss=-1;
        missCount=0;speeding=false;nextRoute=0;
    }
    boolean deviation(long now, boolean matched, double accuracy, boolean pending) {
        if(matched || accuracy>18) {
            missCount=0;firstMiss=lastMiss=-1;
            return false;
        }
        if(lastMiss<0 || now-lastMiss>3500){missCount=0;firstMiss=now;}
        lastMiss=now;missCount++;
        if(pending||missCount<3||now-firstMiss<2400||now<nextRoute)return false;
        nextRoute=now+30000;
        return true;
    }
    boolean speeding(double kph,int limit){
        return speeding=limit>0 && kph>(speeding?limit-1:limit);
    }
    boolean tone(long now){
        if(now<nextTone)return false;
        nextTone=now+6000;
        return true;
    }
    static double focus(long distance, boolean motorway) {
        if(distance<0)return 0;
        double t=Math.max(0,1-distance/(motorway?220.:115.));
        return t*t*(3-2*t);
    }
}
