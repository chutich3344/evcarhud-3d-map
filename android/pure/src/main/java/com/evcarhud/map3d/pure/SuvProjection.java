package com.evcarhud.map3d.pure;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.io.*;
import java.util.Arrays;

/** One cached rear view of the bundled triangulated OBJ for heading-up follow.
 * The camera and vehicle rotate together. Free view keeps the HERE 3D marker.
 */
final class SuvProjection {
    static final int SIZE=256;
    final int[] pixels=new int[SIZE*SIZE];
    final double[] depth=new double[pixels.length];

    Bitmap render(AssetManager assets) throws IOException {
        Arrays.fill(depth,Double.NEGATIVE_INFINITY);
        // Ground contact fades outside the rear tires. Drawn once behind the depth buffer.
        for(int j=135;j<SIZE;j++)for(int i=0;i<SIZE;i++){
            double r=Math.pow((i-128)/108.,2)+Math.pow((j-206)/47.,2);
            if(r<1)pixels[j*SIZE+i]=((int)(171*(1-r))<<24)|0x071224;
        }
        try (InputStream texture=assets.open("touring.png");
             BufferedReader model=new BufferedReader(new InputStreamReader(assets.open("touring.obj"),"UTF-8"))) {
            Bitmap palette=BitmapFactory.decodeStream(texture);
            // Each face of this mesh owns three consecutive vertices and a flat UV.
            double[] x=new double[3],y=new double[3],z=new double[3];
            double angle=Math.toRadians(20),sin=Math.sin(angle),cos=Math.cos(angle);
            int n=0,color=0;
            for(String line;(line=model.readLine())!=null;){
                if(line.startsWith("v ")){
                    String[] p=line.split(" ");
                    double side=Double.parseDouble(p[1]),forward=Double.parseDouble(p[2]),up=Double.parseDouble(p[3]);
                    x[n]=128+76*side;
                    y[n]=194-76*(forward*sin+up*cos);
                    z[n]=up*sin-forward*cos;
                    n++;
                }else if(line.startsWith("vt ")){
                    double u=Double.parseDouble(line.split(" ")[1]);
                    color=palette.getPixel((int)(u*palette.getWidth()),palette.getHeight()/2);
                }else if(line.startsWith("f ")){
                    triangle(x,y,z,color);
                    n=0;
                }
            }
        }
        return Bitmap.createBitmap(pixels,SIZE,SIZE,Bitmap.Config.ARGB_8888);
    }

    void triangle(double[] x,double[] y,double[] z,int color){
        double a=x[1]-x[0],b=y[1]-y[0],c=x[2]-x[0],d=y[2]-y[0];
        double det=a*d-b*c;
        if(Math.abs(det)<1e-6)return;
        int left=Math.max(0,(int)Math.min(x[0],Math.min(x[1],x[2])));
        int top=Math.max(0,(int)Math.min(y[0],Math.min(y[1],y[2])));
        double right=Math.min(SIZE-1,Math.max(x[0],Math.max(x[1],x[2])));
        double bottom=Math.min(SIZE-1,Math.max(y[0],Math.max(y[1],y[2])));
        for(int j=top;j<=bottom;j++)for(int i=left;i<=right;i++){
            double u=((i-x[0])*d-(j-y[0])*c)/det;
            double v=((j-y[0])*a-(i-x[0])*b)/det;
            if(u<0||v<0||u+v>1)continue;
            double h=z[0]+u*(z[1]-z[0])+v*(z[2]-z[0]);
            int index=j*SIZE+i;
            if(h>depth[index]){depth[index]=h;pixels[index]=color;}
        }
    }
}
