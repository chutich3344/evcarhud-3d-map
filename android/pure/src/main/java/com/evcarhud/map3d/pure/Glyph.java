package com.evcarhud.map3d.pure;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Vector controls drawn in a 24 dp viewport, with no icon font dependency. */
final class Glyph extends Drawable {
    final String name;
    final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path=new Path();
    Glyph(String name,int color,int side){
        this.name=name;setBounds(0,0,side,side);
        ink.setStyle(Paint.Style.STROKE);ink.setColor(color);ink.setStrokeWidth(1.85f);
        ink.setStrokeCap(Paint.Cap.ROUND);ink.setStrokeJoin(Paint.Join.ROUND);
    }
    void line(Canvas c,float... pts){
        path.rewind();path.moveTo(pts[0],pts[1]);
        for(int i=2;i<pts.length;i+=2)path.lineTo(pts[i],pts[i+1]);
        c.drawPath(path,ink);
    }
    @Override public void draw(Canvas c){
        Rect b=getBounds();c.save();c.translate(b.left,b.top);c.scale(b.width()/24f,b.height()/24f);
        switch(name){
            case "satellite":
                c.rotate(-42,12,12);c.drawRect(9,7,15,15,ink);
                c.drawRect(2,9,7,13,ink);c.drawRect(17,9,22,13,ink);
                line(c,7,11,9,11);line(c,15,11,17,11);
                c.drawArc(8,13,16,19,35,110,false,ink);c.drawArc(5,12,19,22,45,90,false,ink);break;
            case "layers":
                line(c,2,8,12,3,22,8,12,13,2,8);line(c,2,12,12,17,22,12);line(c,2,16,12,21,22,16);break;
            case "search": c.drawCircle(10,10,6.5f,ink);line(c,15,15,21,21);break;
            case "grid":
                for(int x=4;x<22;x+=10)for(int y=4;y<22;y+=10)c.drawRoundRect(x,y,x+6,y+6,1.5f,1.5f,ink);
                break;
            case "target":
                c.drawCircle(12,12,7.5f,ink);c.drawCircle(12,12,2,ink);
                line(c,12,2,12,5);line(c,12,19,12,22);line(c,2,12,5,12);line(c,19,12,22,12);break;
            case "home":line(c,2,11,12,3,22,11);line(c,5,10,5,21,10,21,10,15,14,15,14,21,19,21,19,10);break;
            case "work":
                c.drawRoundRect(2,7,22,20,3,3,ink);line(c,8,7,8,4,16,4,16,7);line(c,3,12,21,12);line(c,12,12,12,14);break;
            case "saved":line(c,5,3,19,3,19,21,12,16,5,21,5,3);break;
            case "history":c.drawArc(4,4,21,21,-145,289,false,ink);line(c,3,4,3,9,8,9);line(c,12,8,12,13,16,15);break;
        }
        c.restore();
    }
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    @Override public void setAlpha(int a){ink.setAlpha(a);}
    @Override public void setColorFilter(ColorFilter f){ink.setColorFilter(f);}
}
