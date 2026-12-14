package com.evcarhud.map3d.pure;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** R18 lane row under the turn instruction. Hidden (GONE) unless Lanes.visible() returns data:
 * no lane is ever drawn from a guess. Recommended lanes are cyan, the others grey outlines. */
final class LaneStrip extends View {
    final Paint fill=new Paint(Paint.ANTI_ALIAS_FLAG), line=new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path arrow=new Path();
    final float dp;
    Lanes.Snapshot shown;

    LaneStrip(Context c){
        super(c);
        dp=c.getResources().getDisplayMetrics().density;
        line.setStyle(Paint.Style.STROKE);line.setStrokeWidth(2*dp);
        line.setStrokeCap(Paint.Cap.ROUND);line.setStrokeJoin(Paint.Join.ROUND);
        setVisibility(GONE);
    }

    void show(Lanes.Snapshot s){
        if(s==shown)return;
        boolean same=s!=null&&shown!=null&&s.count==shown.count&&s.recommended==shown.recommended&&s.current==shown.current;
        shown=s;
        int v=s==null?GONE:VISIBLE;
        if(getVisibility()!=v)setVisibility(v);
        if(!same)invalidate();
    }

    @Override protected void onMeasure(int w,int h){
        setMeasuredDimension(MeasureSpec.getSize(w),(int)(37*dp));
    }

    @Override protected void onDraw(Canvas c){
        Lanes.Snapshot s=shown;
        if(s==null)return;
        float cell=26*dp,gap=4*dp,height=30*dp,top=2*dp;
        for(int i=0;i<s.count;i++){
            float x=i*(cell+gap);
            boolean on=s.recommended(i);
            fill.setColor(on?0xff00c8ff:0x33ffffff);
            c.drawRoundRect(x,top,x+cell,top+height,6*dp,6*dp,fill);
            line.setColor(on?0xff04263a:0xffa9bccd);
            float cx=x+cell/2;
            arrow.rewind();
            arrow.moveTo(cx,top+height-6*dp);arrow.lineTo(cx,top+7*dp);
            arrow.moveTo(cx-5*dp,top+12*dp);arrow.lineTo(cx,top+7*dp);arrow.lineTo(cx+5*dp,top+12*dp);
            c.drawPath(arrow,line);
            if(i==s.current){
                fill.setColor(0xffffffff);
                c.drawCircle(cx,top+height+1*dp,2.2f*dp,fill);
            }
        }
    }
}
