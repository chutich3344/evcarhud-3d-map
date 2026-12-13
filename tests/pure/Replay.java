package com.evcarhud.map3d.pure;

import java.util.Locale;

public class Replay {
    static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    // R14.2 Drive.doFrame vs production Track timing, 60 Hz, 15 m/s.
    static void replay(int... gaps) {
        double old=0, current=0, target=0, from=0, oldError=0, error=0, maxLag=0;
        int start=0, next=gaps[0], n=0, count=0;
        double duration=500;
        for (int frame=1;frame<=3600;frame++) {
            int ms=(int)Math.round(frame*1000./60);
            if(ms>=next){
                duration=Track.duration(next-start);
                start=next;
                next+=gaps[++n%gaps.length];
                from=current;
                target=start*.015;
            }
            double prior=old, last=current;
            old=target-old<.05?target:old+(target-old)*(1-Math.exp(-5./60));
            current=from+(target-from)*Track.fraction(ms-start,duration);
            if(ms>5000){
                oldError+=Math.pow((old-prior)*60-15,2);
                error+=Math.pow((current-last)*60-15,2);
                maxLag=Math.max(maxLag,ms*.015-current);
                count++;
            }
        }
        double gain=100*(1-Math.sqrt(error/oldError));
        System.out.printf(Locale.ROOT,"%s ms RMSE %.3f -> %.3f m/s reduction %.2f%% maxLag %.2f m%n",
            java.util.Arrays.toString(gaps),Math.sqrt(oldError/count),Math.sqrt(error/count),gain,maxLag);
        check(gain>=30 && maxLag<=31);
    }

    public static void main(String[] args){
        replay(500);replay(1000);replay(2000);replay(800,1200,1000,900,1100);
        double m=1./111320;
        Track t=new Track(new double[]{0,0,0,100*m},new double[]{0,100*m,100*m,100*m});
        double a=t.match(3*m,90*m,5,Double.NaN,0);
        double b=t.match(10*m,98*m,5,a,20);
        check(Math.abs(a-90)<.01 && Math.abs(b-110)<.01);
        check(t.segment(a)==0 && t.segment(t.metres[1])==2 && t.segment(b)==2);
        check(Double.isNaN(t.match(50*m,50*m,5,a,10)));
        check(Double.isNaN(t.match(0,90*m,30,a,10)));
        check(Double.isNaN(t.match(99*m,100*m,5,a,1)));
        check(!Track.plausible(150,5,1000) && Track.plausible(150,5,6000));
        check(Track.fraction(4500,1000)==1);
        check(Track.highway(false,76) && Track.highway(true,65));
        check(!Track.highway(false,70) && !Track.highway(true,60));
        check(Track.suvScale(20)==1.65 && Track.suvScale(195)>Track.suvScale(420)
              && Track.suvScale(9000)==.65);
        System.out.println("PASS automatic camera hysteresis and SUV zoom bounds");
        System.out.println("PASS corner, repeated vertex, off-route, poor accuracy, shortcut, outlier, stale hold");
    }
}
