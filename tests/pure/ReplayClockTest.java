package com.evcarhud.map3d.pure;

import java.util.*;

/** R27 replay clock checks. javac -encoding UTF-8 -d out android/pure/src/main/java/com/evcarhud/map3d/pure/ReplayClock.java tests/pure/ReplayClockTest.java
 * java -cp out com.evcarhud.map3d.pure.ReplayClockTest */
public final class ReplayClockTest {
    static int failed;
    static void check(boolean ok,String label){System.out.println((ok?"PASS ":"FAIL ")+label);if(!ok)failed++;}

    static List<Integer> run(ReplayClock c,double frame,Random jitter){
        List<Integer> all=new ArrayList<>();
        int guard=0;
        while(!c.arrived()&&guard++<2_000_000){
            double dt=frame*(jitter==null?1:.5+jitter.nextDouble()*3);   // 0.5..3.5 frames
            all.addAll(c.step(dt));
        }
        return all;
    }
    public static void main(String[] a){
        // Dense maneuvers 5 m apart near the end, unsorted input, one event exactly at the destination.
        double total=12_000;
        double[] ev={300,1200,1205,1210,5000,11990,11995,12000,40,7000};
        for(int rate:ReplayClock.RATES){
            ReplayClock c=new ReplayClock(total,ev);c.rate(rate);
            List<Integer> got=run(c,1/30.,new Random(rate));
            boolean ordered=true;for(int i=0;i<got.size();i++)ordered&=got.get(i)==i;
            check(got.size()==ev.length&&ordered,rate+"x fires all "+ev.length+" events once, in order ("+got.size()+")");
            check(c.arrived()&&Math.abs(c.progress()-total)<1e-9,rate+"x stops exactly at the destination");
            double expected=total/(40/3.6);
            check(c.virtualSeconds()>=expected-1e-6&&c.virtualSeconds()<=expected+.12*rate,rate+"x virtual time "+Math.round(c.virtualSeconds())+" s ~ "+Math.round(expected)+" s");
            check(c.step(1).isEmpty()&&c.progress()==total,rate+"x no motion after arrival");
        }
        // 16x at 2 FPS (500 ms frames) is clamped to 120 ms of real time per step: no teleport.
        ReplayClock slow=new ReplayClock(total,ev);slow.rate(16);
        double before=slow.progress();slow.step(.5);
        check(slow.progress()-before<=.12*16*(40/3.6)+1e-9,"stalled frame clamped ("+Math.round(slow.progress()-before)+" m)");
        // Multiple events in one step come back together, in order.
        ReplayClock burst=new ReplayClock(total,ev);burst.seek(1199);burst.rate(16);
        List<Integer> b=burst.step(.12);
        check(b.size()>=3&&b.get(0)==2&&b.get(1)==3&&b.get(2)==4,"burst 1200/1205/1210 in one step "+b);
        // Seek consumes earlier events, pause stops motion, rate cycles 1..16.
        ReplayClock s=new ReplayClock(total,ev);s.seek(6000);
        check(s.fired()==6,"seek consumes events before 6000 m");
        s.paused=true;check(s.step(.1).isEmpty()&&s.progress()==6000,"paused clock holds");
        s.paused=false;
        int[] seen=new int[5];for(int i=0;i<5;i++)seen[i]=s.nextRate();
        check(Arrays.equals(seen,new int[]{2,4,8,16,1}),"rate cycle 2,4,8,16,1");
        try{s.rate(3);check(false,"rate 3 rejected");}catch(IllegalArgumentException e){check(true,"rate 3 rejected");}
        check(new ReplayClock(0,new double[]{0}).step(.1).size()==1,"zero-length route arrives at once");
        // R30 hold: progress waits before a maneuver, the virtual clock keeps running, release resumes.
        ReplayClock h=new ReplayClock(1000,new double[]{500,1000});h.rate(16);h.hold(480);
        for(int i=0;i<40;i++)h.step(.12);
        check(h.progress()==480&&h.fired()==0&&h.holding(),"hold stops at 480 m, event 500 not crossed");
        double vs=h.virtualSeconds();h.step(.12);
        check(h.virtualSeconds()>vs,"virtual clock runs while holding (cooldowns elapse)");
        h.release();List<Integer> after=h.step(.12);
        check(!h.holding()&&h.progress()>480&&after.contains(0),"release resumes and crosses 500 m "+after);
        System.out.println(failed==0?"ALL PASS":"FAILED "+failed);
        System.exit(failed==0?0:1);
    }
}
