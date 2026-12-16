package com.evcarhud.map3d.pure;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

/** R27 Lab camera rebuild + runtime glTF writer. Compile with CameraSync.java and Glb.java. */
public final class CameraSyncTest {
    static int failed;
    static void check(boolean ok,String label){System.out.println((ok?"PASS ":"FAIL ")+label);if(!ok)failed++;}

    public static void main(String[] a){
        CameraSync c=new CameraSync(10.79,106.72);
        // Round trip local metres <-> degrees.
        double x=c.x(106.73),z=c.z(10.80);
        check(Math.abs(c.lon(x)-106.73)<1e-9&&Math.abs(c.lat(z)-10.80)<1e-9,"local frame round trip");
        check(z<0&&x>0,"north is -z, east is +x");
        // VF7 calibration from the device log: bearing 39.3, tilt 62, 150 m, principal 1280,1042, f 3090.2.
        c.update(10.79,106.72,39.3,62,150,1280,1042,3090.2);
        double[] t=c.project(c.x(106.72),0,c.z(10.79));
        check(Math.abs(t[0]-1280)<1e-6&&Math.abs(t[1]-1042)<1e-6,"target projects to the principal point");
        double br=Math.toRadians(39.3);
        double[] f40=c.project(c.x(106.72)+Math.sin(br)*40,0,c.z(10.79)-Math.cos(br)*40);
        double[] f100=c.project(c.x(106.72)+Math.sin(br)*100,0,c.z(10.79)-Math.cos(br)*100);
        double[] f250=c.project(c.x(106.72)+Math.sin(br)*250,0,c.z(10.79)-Math.cos(br)*250);
        // HERE's own geoToViewCoordinates on the device: 728, 433, 63.
        check(Math.abs(f40[0]-1280)<.5&&Math.abs(f40[1]-728)<1.5,"40 m ahead matches HERE (y="+Math.round(f40[1])+")");
        check(Math.abs(f100[1]-433)<1.5,"100 m ahead matches HERE (y="+Math.round(f100[1])+")");
        check(Math.abs(f250[1]-63)<1.5,"250 m ahead matches HERE (y="+Math.round(f250[1])+")");
        // A point to the right lands right of centre; behind the camera returns null.
        double[] r=c.project(c.x(106.72)+Math.cos(br)*20,0,c.z(10.79)+Math.sin(br)*20);
        check(r[0]>1280&&Math.abs(r[1]-1042)<1e-6,"right of target projects right on the same row");
        check(c.project(c.ex-Math.sin(br)*5,c.ey,c.ez+Math.cos(br)*5)==null,"behind camera -> null");
        // The OpenGL projection used by Filament gives the same pixel as project().
        double w=2560,h=1488;double[] m=c.projection(w,h,1,5000);
        double px=c.x(106.72)+Math.sin(br)*100,pz=c.z(10.79)-Math.cos(br)*100;
        double dx=px-c.ex,dy=-c.ey,dz=pz-c.ez;
        double X=dx*c.rx+dy*c.ry+dz*c.rz,Y=dx*c.vx+dy*c.vy+dz*c.vz,Z=dx*c.bx+dy*c.by+dz*c.bz;
        double cx=m[0]*X+m[8]*Z,cy=m[5]*Y+m[9]*Z,cw=-Z,cz=m[10]*Z+m[14];
        double sx=(cx/cw+1)/2*w,sy=(1-cy/cw)/2*h;
        check(Math.abs(sx-f100[0])<1e-6&&Math.abs(sy-f100[1])<1e-6,"projection matrix == project()");
        check(Math.abs(cz/cw)<1,"depth inside clip range");
        check(Math.abs(CameraSync.focal(309.02,0,10,100)-3090.2)<1e-9,"focal from lateral offset");

        // Glb: valid header, 4-byte aligned chunks, JSON lists accessors with min/max.
        Glb g=new Glb();int mat=g.material(.1,.1,.1,0,.9,0,0,0);
        Glb.Strip s=new Glb.Strip();s.quad(0,0,1,0,1,1,0,1,.05);s.quad(1,0,2,0,2,1,1,1,.05);
        check(s.addTo(g,mat),"strip mesh added");
        check(!new Glb.Strip().addTo(g,mat),"empty strip skipped");
        ByteBuffer b=g.build().order(ByteOrder.LITTLE_ENDIAN);
        int len=b.remaining();
        check(b.getInt(0)==0x46546C67&&b.getInt(4)==2&&b.getInt(8)==len,"GLB header magic/version/length");
        int jl=b.getInt(12);check(b.getInt(16)==0x4E4F534A&&jl%4==0,"JSON chunk aligned");
        byte[] j=new byte[jl];b.position(20);b.get(j);String json=new String(j,StandardCharsets.UTF_8).trim();
        check(json.contains("\"count\":8,\"type\":\"VEC3\",\"min\"")&&json.contains("\"componentType\":5125,\"count\":12"),"accessors: 8 vertices, 12 indices");
        int bl=b.getInt(20+jl);check(b.getInt(24+jl)==0x004E4942&&20+jl+8+bl==len&&bl%4==0,"BIN chunk aligned and complete");
        check(new Glb().build()==null,"no mesh -> no asset");
        System.out.println(failed==0?"ALL PASS":"FAILED "+failed);
        System.exit(failed==0?0:1);
    }
}
