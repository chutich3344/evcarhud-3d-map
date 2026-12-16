package com.evcarhud.map3d.pure;

/**
 * R27 Lab: rebuilds the HERE map camera as a pinhole camera in a local metric frame so a Filament
 * layer can draw on top of HERE. Frame: origin at a reference coordinate, x east, y up, z south.
 * Inputs come from HERE each frame: target, bearing, tilt (0 = straight down), camera-to-target
 * distance, the screen position of the target (principal point) and a focal length measured by
 * projecting a point a known distance to the right of the target. Pure Java so it can be tested.
 */
public final class CameraSync {
    static final double R=6378137;
    final double lat0,lon0,cos0;
    /** Camera pose and intrinsics, valid after update(). */
    public double ex,ey,ez, cx,cy,cz, ux,uy,uz, focal, px,py;
    // Orthonormal basis: right, up, back (camera looks along -back).
    double rx,ry,rz, vx,vy,vz, bx,by,bz;

    public CameraSync(double lat0,double lon0){this.lat0=lat0;this.lon0=lon0;cos0=Math.cos(Math.toRadians(lat0));}
    public double x(double lon){return Math.toRadians(lon-lon0)*R*cos0;}
    public double z(double lat){return -Math.toRadians(lat-lat0)*R;}
    public double lon(double x){return lon0+Math.toDegrees(x/(R*cos0));}
    public double lat(double z){return lat0-Math.toDegrees(z/R);}

    /** @param bearing degrees clockwise from north; @param tilt degrees from vertical; @param distance m. */
    public void update(double targetLat,double targetLon,double bearing,double tilt,double distance,double principalX,double principalY,double focalPx){
        double tx=x(targetLon),tz=z(targetLat);
        double b=Math.toRadians(bearing),t=Math.toRadians(tilt);
        double fx=Math.sin(b),fz=-Math.cos(b);          // horizontal forward
        ex=tx-fx*distance*Math.sin(t);ey=distance*Math.cos(t);ez=tz-fz*distance*Math.sin(t);
        cx=tx;cy=0;cz=tz;
        ux=fx*Math.cos(t);uy=Math.sin(t);uz=fz*Math.cos(t);
        focal=focalPx;px=principalX;py=principalY;
        double l=Math.hypot(Math.hypot(ex-cx,ey-cy),ez-cz);
        bx=(ex-cx)/l;by=(ey-cy)/l;bz=(ez-cz)/l;
        // right = up × back
        rx=uy*bz-uz*by;ry=uz*bx-ux*bz;rz=ux*by-uy*bx;
        double rl=Math.hypot(Math.hypot(rx,ry),rz);rx/=rl;ry/=rl;rz/=rl;
        vx=by*rz-bz*ry;vy=bz*rx-bx*rz;vz=bx*ry-by*rx;
    }
    /** Focal length in pixels from the screen offset of a point lateral metres right of the target. */
    public static double focal(double screenDx,double screenDy,double lateral,double distance){
        return Math.hypot(screenDx,screenDy)*distance/lateral;
    }
    /** Screen position of a local point, or null behind the camera. */
    public double[] project(double x,double y,double z){
        double dx=x-ex,dy=y-ey,dz=z-ez;
        double X=dx*rx+dy*ry+dz*rz,Y=dx*vx+dy*vy+dz*vz,Z=dx*bx+dy*by+dz*bz;
        if(Z>-.01)return null;
        return new double[]{px+focal*X/-Z,py-focal*Y/-Z};
    }
    /** Column-major OpenGL projection for a W×H viewport (y down screen principal point). */
    public double[] projection(double w,double h,double near,double far){
        double[] m=new double[16];
        m[0]=2*focal/w;m[5]=2*focal/h;
        m[8]=1-2*px/w;m[9]=2*py/h-1;m[10]=(far+near)/(near-far);m[11]=-1;
        m[14]=2*far*near/(near-far);
        return m;
    }
}
