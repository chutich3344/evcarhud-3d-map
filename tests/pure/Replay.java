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

    static void cameraReplay() {
        FollowController c=new FollowController();
        c.down();c.release(100);
        check(!c.due(10000));
        c.down();c.explore();c.release(11000);
        check(!c.due(18999));
        c.down();
        check(!c.due(30000));
        c.release(30001);
        c.extend(37000);
        check(!c.due(44999)&&c.due(45000));
        c.begin(45000,10,106,359,50,100,true);
        check(c.fraction(45000)==0&&c.fraction(45425)==.5&&c.returning());
        check(FollowController.angle(359,1,.5)==0&&FollowController.angle(1,359,.5)==0);
        c.down();c.explore();
        check(!c.returning()&&!c.due(60000));
        c.release(60001);
        c.begin(60002,10,106,1,30,100,false);
        check(c.fraction(60362)==1&&!c.returning()&&!c.due(71000));
        c.explore();c.release(72000);c.reset();
        check(!c.due(90000));
        Track.Motion motion=new Track.Motion();
        check(!motion.advance(3,221,1050,5));
        for(int i=0;i<10;i++)check(motion.advance(3,221+i%2,1050,5));
        check(!motion.advance(.5,221,1000,5));
        for(int i=0;i<10;i++)check(!motion.advance(2,i%2*180,1000,5));
        check(!motion.advance(3,359,1000,5)&&motion.advance(3,1,1000,5));
        check(!motion.advance(40,1,8100,5)&&!motion.advance(3,1,1000,5));
        check(Track.hold(2,5,2,false)&&Track.hold(4,5,0,true));
        check(!Track.hold(4,5,4,true)&&!Track.hold(10,5,0,false));
        check(Track.fraction(8000,Track.duration(1000))==1);
        System.out.println("PASS touch / hold / interruption / scale timer / wrap / stop jitter / GPS dropout");
    }

    public static void main(String[] args){
        cameraReplay();
        check(Track.usable(2000,20,true,true)&&!Track.usable(2600,10,true,true));
        check(!Track.usable(0,150,false,true)&&!Track.usable(0,0,false,true));
        check(!Track.usable(-1,8,false,true)&&!Track.usable(5100,8,false,false));
        check(Track.usable(100,7,false,true));
        Assistance rules=new Assistance();
        check(!rules.deviation(0,false,5,false)&&!rules.deviation(900,false,5,false));
        check(!rules.deviation(1800,true,5,false)&&!rules.deviation(2700,false,5,false));
        check(!rules.deviation(3800,false,30,false)&&!rules.deviation(4600,false,5,false));
        check(!rules.deviation(5800,false,5,false)&&rules.deviation(7000,false,5,false));
        check(!rules.deviation(9000,false,5,false)&&!rules.deviation(12000,false,5,true));
        check(!rules.speeding(55,0)&&!rules.speeding(60,60)&&rules.speeding(63,60)&&rules.speeding(60,60)&&!rules.speeding(59,60));
        check(rules.tone(1000)&&!rules.tone(4000)&&rules.tone(7100));
        check(Assistance.focus(125,false)==0&&Assistance.focus(25,false)>.8&&Assistance.focus(0,true)==1);
        System.out.println("PASS cache / acquisition / deviation debounce / overspeed / cooldown / approach");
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
