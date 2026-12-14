package com.evcarhud.map3d.pure;

/** R14.9 unit checks for the Navigation Event Engine. Run with any JDK 17+:
 * javac -encoding UTF-8 -d out android/pure/src/main/java/com/evcarhud/map3d/pure/NavEvents.java tests/pure/NavEventsTest.java
 * java -cp out com.evcarhud.map3d.pure.NavEventsTest
 */
public final class NavEventsTest {
    static int failed;
    static void check(boolean ok,String label){System.out.println((ok?"PASS ":"FAIL ")+label);if(!ok)failed++;}

    public static void main(String[] args){
        NavEvents e=new NavEvents();
        // Turn: once per maneuver, distance gates, cooldown between different maneuvers.
        check(!e.turn(10,150,false,0),"turn waits until 120 m in town");
        check(e.turn(10,110,false,100),"turn fires at 110 m");
        check(!e.turn(10,60,false,5000),"same maneuver never repeats");
        check(!e.turn(11,90,false,900),"next maneuver respects 1.5 s cooldown");
        check(e.turn(11,90,false,2000),"next maneuver after cooldown");
        check(e.turn(12,280,true,9000),"motorway turn at 280 m");

        // Road names: debounce 1.5 s, first name silent, flicker ignored.
        e.reset();
        check(e.road("Lê Thánh Tôn",0)==null,"first sighting pending");
        check(e.road("Lê Thánh Tôn",1600)==null,"first road of route is silent");
        check(e.road("Pasteur",2000)==null&&e.road("Lê Thánh Tôn",2400)==null,"flicker back is ignored");
        check(e.road("Nam Kỳ Khởi Nghĩa",3000)==null,"new name pending");
        check("Nam Kỳ Khởi Nghĩa".equals(e.road("Nam Kỳ Khởi Nghĩa",4600)),"stable new name announced");
        check(e.road("Hàm Nghi",5000)==null&&e.road("Hàm Nghi",6600)==null,"8 s road cooldown");
        check(e.road("Hàm Nghi",6700)==null,"name accepted silently during cooldown");

        // Speed limits: unknown never fires, change fires, cooldown.
        e.reset();
        check(!e.limit(0,0)&&!e.limit(60,100),"first known limit is silent");
        check(!e.limit(0,200)&&!e.limit(60,300),"unknown gap does not fire");
        check(e.limit(40,5000),"60 to 40 fires");
        check(!e.limit(60,6000),"cooldown 2.5 s");

        // Congestion zones ahead, once each, horizon by road class.
        e.reset();
        double[] start={500,1300,2600},jam={6,9,10};
        check(e.congestion(start,jam,0,false,0)==0,"slow traffic 500 m ahead in town");
        check(e.congestion(start,jam,100,false,1000)==-1,"same zone not repeated");
        check(e.congestion(start,jam,520,false,60000)==1,"next zone after passing the first");
        check(e.congestion(start,jam,1400,false,200000)==-1,"zone beyond 800 m waits in town");
        check(e.congestion(start,jam,1400,true,300000)==2,"blocked road within 2 km on motorway");
        check(NavEvents.jamLabel(4.9)==null&&"Ùn tắc".equals(NavEvents.jamLabel(8.2)),"jam thresholds");

        // Incidents once each, arrival once, traffic freshness.
        e.reset();
        double[] incidents={300,900};
        check(e.incident(incidents,0,false,0)==0&&e.incident(incidents,10,false,100000)==-1,"incident once");
        check(e.arrive(true)&&!e.arrive(true),"arrival once");
        check(NavEvents.fresh(1000,1000+14*60_000L)&&!NavEvents.fresh(1000,1000+16*60_000L)&&!NavEvents.fresh(0,5),"traffic snapshot expires after 15 min");
        System.out.println(failed==0?"ALL PASS":"FAILED "+failed);
        if(failed>0)System.exit(1);
    }
}
