package com.evcarhud.map3d.pure;

import java.util.ArrayList;
import java.util.List;

/**
 * R27/R30 replay engine shared by the 3D Lab modes A/B/C. A virtual clock moves a progress value
 * (metres along a route) at speed × rate. Every step returns the events whose offsets were crossed
 * in (previous, current], in route order, so 8× or 16× never skip a maneuver or the arrival, even
 * when one frame covers several events. The step is clamped so a stalled frame does not teleport
 * the vehicle; the virtual clock records the time actually simulated. Pure Java, no Android.
 */
public final class ReplayClock {
    public static final int[] RATES={1,2,4,8,16};
    /** Longest real frame time simulated in one step (s). Longer stalls slow the replay instead. */
    public static final double MAX_STEP=.12;
    final double total;
    final double[] offsets;
    int next;
    double progress, virtualSeconds;
    double speed=40/3.6;
    int rate=1;
    boolean arrived, paused;
    /** Per-instance clamp; Drive keeps its pre-R30 value (0.15 s) so 1-4x behave exactly as before. */
    double maxStep=MAX_STEP;
    /** R30: progress never passes this point (m) until it is cleared; the virtual clock keeps running
     *  (the vehicle waits, so alert cooldowns can elapse). Lets a host hold before a maneuver whose alert has not fired yet. */
    double hold=Double.POSITIVE_INFINITY;
    public void hold(double metres){hold=metres;}
    public void release(){hold=Double.POSITIVE_INFINITY;}
    public boolean holding(){return progress>=hold&&progress<total;}

    /** @param total route length (m); @param offsets event positions (m), any order; clamped to [0,total]. */
    public ReplayClock(double total,double[] offsets){
        this.total=Math.max(0,total);
        this.offsets=offsets.clone();
        java.util.Arrays.sort(this.offsets);
        for(int i=0;i<this.offsets.length;i++)this.offsets[i]=Math.max(0,Math.min(this.total,this.offsets[i]));
    }
    public void rate(int r){
        for(int v:RATES)if(v==r){rate=r;return;}
        throw new IllegalArgumentException("rate "+r);
    }
    public int nextRate(){int i=0;while(RATES[i]!=rate)i++;rate=RATES[(i+1)%RATES.length];return rate;}
    public void speed(double metresPerSecond){speed=Math.max(0,metresPerSecond);}
    /** Jump (seek) without firing the events in between; events before the new position are consumed. */
    public void seek(double metres){
        progress=Math.max(0,Math.min(total,metres));
        next=0;while(next<offsets.length&&offsets[next]<=progress)next++;
        arrived=progress>=total;
    }
    /** Advance by a real frame time. Returns indices (into the sorted offsets) crossed, in order. */
    public List<Integer> step(double realSeconds){
        List<Integer> crossed=new ArrayList<>();
        if(arrived||paused||!(realSeconds>0))return crossed;
        double dt=Math.min(realSeconds,maxStep)*rate;
        double move=Math.min(speed*dt,Math.max(0,Math.min(total,hold)-progress));
        virtualSeconds+=dt;
        progress=Math.min(total,progress+move);
        while(next<offsets.length&&offsets[next]<=progress)crossed.add(next++);
        if(progress>=total)arrived=true;
        return crossed;
    }
    public double progress(){return progress;}
    public double offset(int i){return offsets[i];}
    public int events(){return offsets.length;}
    public int fired(){return next;}
    public boolean arrived(){return arrived;}
    public int rate(){return rate;}
    public double virtualSeconds(){return virtualSeconds;}
}
