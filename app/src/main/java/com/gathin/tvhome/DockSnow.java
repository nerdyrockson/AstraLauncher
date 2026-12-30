package com.gathin.tvhome;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.os.SystemClock;
import java.util.Random;

/** Home-only snowfall. Heights and particle coordinates are measured in dp. */
// Created in code with runtime dependencies, never inflated from XML.
@android.annotation.SuppressLint("ViewConstructor")
final class DockSnow extends View {
    static final String KEY="dock_snow";
    private final Random rng=new Random();
    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path crystal=new Path(),bank=new Path();
    private final float scale;
    private final float[] depth=new float[161];
    private final int[] loc=new int[2],origin=new int[2];
    private final View grid, dashboard;
    private final DockDecoration dock;
    private boolean running;
    private long last;
    private float time;
    private static class Flake {float x,y,r,speed,phase;}
    private final Flake[] flakes=new Flake[104];
    DockSnow(Context ctx, View grid, View dashboard, DockDecoration dock){
        super(ctx);
        this.grid=grid;this.dashboard=dashboard;this.dock=dock;
        scale=getResources().getDisplayMetrics().density;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        ink.setStrokeCap(Paint.Cap.ROUND);
        for(int i=0;i<6;i++){
            double a=i*Math.PI/3;
            float x=(float)Math.cos(a),y=(float)Math.sin(a);
            crystal.moveTo(0,0);crystal.lineTo(x,y);
            for(int sign=-1;sign<=1;sign+=2){
                crystal.moveTo(.54f*x,.54f*y);
                crystal.lineTo(.78f*x-sign*.2f*y,.78f*y+sign*.2f*x);
            }
        }
        for(int i=0;i<flakes.length;i++)flakes[i]=new Flake();
    }
    void running(boolean on){running=on;last=0;invalidate();}
    @Override public void onWindowFocusChanged(boolean focus){
        super.onWindowFocusChanged(focus);last=0;invalidate();
    }
    private void reset(Flake f,float w,float y){
        f.x=rng.nextFloat()*w;f.y=y;
        float z=rng.nextFloat();
        f.r=.8f+1.65f*z*z;
        f.speed=24+40*z;f.phase=rng.nextFloat()*6.28f;
    }
    private void settle(int i,float r){
        for(int j=Math.max(0,i-5);j<=Math.min(160,i+5);j++){
            float limit=8+2*(float)Math.sin(j*.24)+1.4f*(float)Math.sin(j*.58);
            float t=1-Math.abs(j-i)/6f;
            depth[j]+=r*.62f*t*t*Math.max(0,1-depth[j]/limit);
        }
    }
    private float height(int i){
        return (1.3f+depth[i])*Math.min(1,Math.min(i,160-i)/4f);
    }
    @Override protected void onDraw(Canvas c){
        if(!running || !isShown())return;
        long now=SystemClock.uptimeMillis();
        float dt=last==0?0:Math.min(.10f,(now-last)*.001f);
        last=now;time+=dt;
        float w=getWidth()/scale,h=getHeight()/scale;
        c.scale(scale,scale);
        boolean shelf=dock!=null && !dock.snowBounds.isEmpty() && dashboard.isShown() && grid.isShown();
        float left=0,right=0,top=0;
        if(shelf){
            grid.getLocationInWindow(loc);getLocationInWindow(origin);
            left=(dock.snowBounds.left+loc[0]-origin[0])/scale+17;
            right=(dock.snowBounds.right+loc[0]-origin[0])/scale-17;
            top=(dock.snowBounds.top+loc[1]-origin[1])/scale;
            shelf=right>left && top>0 && top<h;
        }
        for(Flake f:flakes){
            if(f.r==0)reset(f,w,rng.nextFloat()*(shelf?top:h));
            f.y+=dt*f.speed;
            f.x+=dt*(6+12*(float)Math.sin(time*1.35+f.phase)+6*(float)Math.sin(time*.6));
            if(f.x>w+5)f.x=-5;if(f.x< -5)f.x=w+5;
            if(shelf && f.x>=left && f.x<=right && f.y<top+6){
                int i=Math.round(160*(f.x-left)/(right-left));
                if(f.y+f.r>=top-height(i)){settle(i,f.r);reset(f,w,-5);continue;}
            }
            if(f.y>h+6){reset(f,w,-5);continue;}
            ink.setColor(Color.WHITE);
            ink.setAlpha((int)((50+68*f.r)*(f.y>h*.72f?.32f:1f)));
            if(f.r>2.12f){
                c.save();c.translate(f.x,f.y);c.rotate(time*27+f.phase*57);
                c.scale(1.95f*f.r,1.95f*f.r);
                ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(.25f);c.drawPath(crystal,ink);c.restore();
                ink.setStyle(Paint.Style.FILL);
            }else c.drawCircle(f.x,f.y,f.r,ink);
        }
        if(shelf){
            bank.rewind();bank.moveTo(left,top+1);
            float step=(right-left)/160;
            for(int j=1;j<160;j++)
                bank.quadTo(left+j*step,top-height(j),left+(j+.5f)*step,top-(height(j)+height(j+1))*.5f);
            bank.lineTo(right,top+1);bank.close();
            c.save();c.translate(0,1.6f);ink.setColor(0x9ab8e0ff);c.drawPath(bank,ink);c.restore();
            ink.setColor(0xf4f5fbff);c.drawPath(bank,ink);
        }
        if(hasWindowFocus())postInvalidateDelayed(32);
    }
}
