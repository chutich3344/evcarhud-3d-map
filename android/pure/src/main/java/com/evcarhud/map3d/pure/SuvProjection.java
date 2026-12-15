package com.evcarhud.map3d.pure;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.io.*;
import java.util.Arrays;

/** One cached rear view of the bundled triangulated OBJ for heading-up follow.
 * The camera and vehicle rotate together. Free view keeps the HERE 3D marker.
 * R14.8: per-face Lambert + Blinn-Phong shading, 2x supersampling, emissive lamps
 * and a night variant with a soft brake-light halo. Rendered once off the UI thread.
 */
final class SuvProjection {
    static final int SIZE=256, SS=2, W=SIZE*SS;
    final int[] pixels=new int[W*W];
    final double[] depth=new double[pixels.length];
    final boolean[] lamp=new boolean[pixels.length];
    // Viewer direction (side, forward, up): behind the SUV, 20 degrees above.
    static final double ANGLE=Math.toRadians(20), SIN=Math.sin(ANGLE), COS=Math.cos(ANGLE);
    static final double[] VIEW={0,-COS,SIN};
    // Key light from above, behind and to the left of the camera.
    static final double[] LIGHT=unit(-.42,-.52,.75);
    static final double[] HALF=unit(LIGHT[0]+VIEW[0],LIGHT[1]+VIEW[1],LIGHT[2]+VIEW[2]);
    // Brake lights, indicators and DRL swatches from tools/touring.py stay unlit.
    static final int[] EMISSIVE={0xb00b24,0xff1a38,0xff7964,0xffc131,0x0dd0dd};

    static double[] unit(double x,double y,double z){double l=Math.sqrt(x*x+y*y+z*z);return new double[]{x/l,y/l,z/l};}

    /** R16: PBR body layers baked by the Filament prototype (android/fila, Bake.java) with the same
     * projection at 512 px. The runtime only adds the contact shadow and night halo, no 3D engine. */
    static final String[] BAKED={"suv_pbr_day.png","suv_pbr_night.png"};
    boolean baked;

    Bitmap[] render(AssetManager assets) throws IOException {
        try{
            Bitmap[] out=new Bitmap[2];
            for(int v=0;v<2;v++){
                Bitmap b;
                try(InputStream in=assets.open(BAKED[v])){b=BitmapFactory.decodeStream(in);}
                if(b==null||b.getWidth()!=W||b.getHeight()!=W)throw new IOException("bad bake "+BAKED[v]);
                b.getPixels(pixels,0,W,0,0,W,W);b.recycle();
                Arrays.fill(lamp,true);
                out[v]=compose(v==1);
            }
            baked=true;
            return out;
        }catch(IOException e){
            android.util.Log.w("EVPure","suv bake unavailable, software raster: "+e.getMessage());
        }
        return raster(assets);
    }

    Bitmap[] raster(AssetManager assets) throws IOException {
        Arrays.fill(lamp,false);Arrays.fill(pixels,0);
        Arrays.fill(depth,Double.NEGATIVE_INFINITY);
        try (InputStream texture=assets.open("touring.png");
             BufferedReader model=new BufferedReader(new InputStreamReader(assets.open("touring.obj"),"UTF-8"))) {
            Bitmap palette=BitmapFactory.decodeStream(texture);
            // Each face of this mesh owns three consecutive vertices and a flat UV.
            double[] x=new double[3],y=new double[3],z=new double[3],s=new double[3],f=new double[3],u=new double[3];
            int n=0,color=0;
            for(String line;(line=model.readLine())!=null;){
                if(line.startsWith("v ")){
                    String[] p=line.split(" ");
                    double side=Double.parseDouble(p[1]),forward=Double.parseDouble(p[2]),up=Double.parseDouble(p[3]);
                    s[n]=side;f[n]=forward;u[n]=up;
                    x[n]=(128+76*side)*SS;
                    y[n]=(194-76*(forward*SIN+up*COS))*SS;
                    z[n]=up*SIN-forward*COS;
                    n++;
                }else if(line.startsWith("vt ")){
                    double t=Double.parseDouble(line.split(" ")[1]);
                    color=palette.getPixel((int)(t*palette.getWidth()),palette.getHeight()/2);
                }else if(line.startsWith("f ")){
                    if(n==3)triangle(x,y,z,shade(s,f,u,color),emissive(color));
                    n=0;
                }
            }
        }
        return new Bitmap[]{compose(false),compose(true)};
    }

    static boolean emissive(int color){
        int rgb=color&0xffffff;
        for(int e:EMISSIVE)if(e==rgb)return true;
        return false;
    }

    /** Flat shade of one face. Two-sided: the normal is turned towards the viewer. */
    static int shade(double[] s,double[] f,double[] u,int color){
        if(emissive(color))return color;
        double ax=s[1]-s[0],ay=f[1]-f[0],az=u[1]-u[0],bx=s[2]-s[0],by=f[2]-f[0],bz=u[2]-u[0];
        double nx=ay*bz-az*by,ny=az*bx-ax*bz,nz=ax*by-ay*bx,l=Math.sqrt(nx*nx+ny*ny+nz*nz);
        if(l<1e-12)return color;
        nx/=l;ny/=l;nz/=l;
        if(nx*VIEW[0]+ny*VIEW[1]+nz*VIEW[2]<0){nx=-nx;ny=-ny;nz=-nz;}
        double diffuse=Math.max(0,nx*LIGHT[0]+ny*LIGHT[1]+nz*LIGHT[2]);
        double spec=Math.pow(Math.max(0,nx*HALF[0]+ny*HALF[1]+nz*HALF[2]),28);
        int r=(color>>16)&255,g=(color>>8)&255,b=color&255;
        // Bright paint and glass get more sheen than tyres and trim.
        double gloss=(r+g+b)/765.*.34+.06;
        double k=.60+.52*diffuse;
        r=clamp(r*k+255*gloss*spec);g=clamp(g*k+255*gloss*spec);b=clamp(b*k+255*gloss*spec);
        return 0xff000000|r<<16|g<<8|b;
    }
    static int clamp(double v){return (int)Math.max(0,Math.min(255,Math.round(v)));}

    void triangle(double[] x,double[] y,double[] z,int color,boolean light){
        double a=x[1]-x[0],b=y[1]-y[0],c=x[2]-x[0],d=y[2]-y[0];
        double det=a*d-b*c;
        if(Math.abs(det)<1e-6)return;
        int left=Math.max(0,(int)Math.min(x[0],Math.min(x[1],x[2])));
        int top=Math.max(0,(int)Math.min(y[0],Math.min(y[1],y[2])));
        double right=Math.min(W-1,Math.max(x[0],Math.max(x[1],x[2])));
        double bottom=Math.min(W-1,Math.max(y[0],Math.max(y[1],y[2])));
        for(int j=top;j<=bottom;j++)for(int i=left;i<=right;i++){
            // Sample at pixel centres for clean shared edges.
            double px=i+.5,py=j+.5;
            double u=((px-x[0])*d-(py-y[0])*c)/det;
            double v=((py-y[0])*a-(px-x[0])*b)/det;
            if(u<0||v<0||u+v>1)continue;
            double h=z[0]+u*(z[1]-z[0])+v*(z[2]-z[0]);
            int index=j*W+i;
            if(h>depth[index]){depth[index]=h;pixels[index]=color;lamp[index]=light;}
        }
    }

    /** Downsample 2x2, then put the contact shadow (and the night halo) underneath. */
    Bitmap compose(boolean night){
        int[] out=new int[SIZE*SIZE];
        float[] glow=night?halo():null;
        for(int j=0;j<SIZE;j++)for(int i=0;i<SIZE;i++){
            int a=0,r=0,g=0,b=0;
            for(int dy=0;dy<SS;dy++)for(int dx=0;dx<SS;dx++){
                int p=pixels[(j*SS+dy)*W+i*SS+dx],pa=p>>>24;
                a+=pa;r+=((p>>16)&255)*pa;g+=((p>>8)&255)*pa;b+=(p&255)*pa;
            }
            // Ground contact fades outside the rear tires.
            double e=Math.pow((i-128)/108.,2)+Math.pow((j-206)/47.,2);
            double sa=Math.max(j>=135&&e<1?171*(1-e)/255.:0,contact(i,j));
            double ca=a/(255.*SS*SS);
            double cr=a>0?r/(double)a:0,cg=a>0?g/(double)a:0,cb=a>0?b/(double)a:0;
            // Shadow colour 0x071224 under the body (premultiplied "over").
            double outA=ca+sa*(1-ca);
            double outR=cr*ca+0x07*sa*(1-ca),outG=cg*ca+0x12*sa*(1-ca),outB=cb*ca+0x24*sa*(1-ca);
            if(glow!=null&&glow[j*SIZE+i]>0){
                // Additive red halo around brake lights, only visible on the dark map.
                double h=glow[j*SIZE+i]*(1-ca*.7);
                outR+=255*h*.95;outG+=36*h;outB+=52*h;outA=Math.min(1,outA+h*.75);
            }
            if(outA<=0){out[j*SIZE+i]=0;continue;}
            out[j*SIZE+i]=clamp(outA*255)<<24|clamp(outR/outA)<<16|clamp(outG/outA)<<8|clamp(outB/outA);
        }
        return Bitmap.createBitmap(out,SIZE,SIZE,Bitmap.Config.ARGB_8888);
    }

    /** R21 grounding: soft ground shadow under the rear half reaching past the bumper (the body ends near
     * row 236 of 256), plus dark contact patches under the rear tyres so the SUV sits on the road. */
    static double contact(int i,int j){
        double soft=Math.pow((i-128)/120.,2)+Math.pow((j-232)/27.,2);
        double a=soft<1?.6*Math.pow(1-soft,1.1):0;
        for(int x:new int[]{56,200}){
            double t=Math.pow((i-x)/21.,2)+Math.pow((j-238)/8.5,2);
            if(t<1)a=Math.max(a,.86*Math.sqrt(1-t));
        }
        return a;
    }

    /** Box-blurred mask of the visible red lamps, at output resolution. */
    float[] halo(){
        float[] m=new float[SIZE*SIZE];
        for(int j=0;j<SIZE;j++)for(int i=0;i<SIZE;i++){
            int count=0;
            for(int dy=0;dy<SS;dy++)for(int dx=0;dx<SS;dx++){
                int k=(j*SS+dy)*W+i*SS+dx;
                if(lamp[k]&&((pixels[k]>>16)&255)>150&&((pixels[k]>>8)&255)<140)count++;
            }
            m[j*SIZE+i]=count/(float)(SS*SS);
        }
        for(int pass=0;pass<3;pass++)m=blur(m,5);
        for(int k=0;k<m.length;k++)m[k]=Math.min(.62f,m[k]*7f);
        return m;
    }
    static float[] blur(float[] m,int r){
        float[] t=new float[m.length],o=new float[m.length];
        for(int j=0;j<SIZE;j++)for(int i=0;i<SIZE;i++){
            float sum=0;for(int d=-r;d<=r;d++){int x=Math.max(0,Math.min(SIZE-1,i+d));sum+=m[j*SIZE+x];}
            t[j*SIZE+i]=sum/(2*r+1);
        }
        for(int j=0;j<SIZE;j++)for(int i=0;i<SIZE;i++){
            float sum=0;for(int d=-r;d<=r;d++){int y=Math.max(0,Math.min(SIZE-1,j+d));sum+=t[y*SIZE+i];}
            o[j*SIZE+i]=sum/(2*r+1);
        }
        return o;
    }
}
