package com.gathin.tvhome;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.os.SystemClock;

// Created in code with runtime dependencies, never inflated from XML.
@android.annotation.SuppressLint("ViewConstructor")
final class ChristmasLights extends View {
    static final String KEY="christmas_lights";
    private static final int[] COLORS={0xffff414b,0xffffc53c,0xff38df75,0xff469fff};
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path wire=new Path();
    private final Shader[] halo=new Shader[4];
    private final boolean motion;
    private boolean running;
    ChristmasLights(Context context,boolean reduced){
        super(context);
        motion=!reduced && android.animation.ValueAnimator.areAnimatorsEnabled();
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        wire.moveTo(-2,2);
        wire.quadTo(240,41,480,5);
        wire.quadTo(720,41,962,2);
        for(int i=0;i<4;i++)halo[i]=new RadialGradient(0,0,24,
            new int[]{COLORS[i],COLORS[i]&0x77ffffff,COLORS[i]&0xffffff},
            new float[]{0,.44f,1},Shader.TileMode.CLAMP);
    }
    void running(boolean on){running=on;if(on)invalidate();}
    private void bulb(Canvas c,int index,float power){
        int shade=index%4;
        p.setShader(halo[shade]);p.setAlpha((int)(220*power));c.drawCircle(0,0,24,p);p.setShader(null);
        p.setColor(0xff191f27);p.setStrokeWidth(1.45f);
        for(int sign=-1;sign<=1;sign+=2){
            c.drawLine(sign*4.6f,-14,sign*1.6f,-7,p);
            c.drawCircle(sign*4.6f,-14,1.55f,p);
            c.drawCircle(sign*6,7.8f,1.45f,p);
        }
        c.drawRoundRect(-11.8f,-8.7f,11.8f,8.7f,3.8f,3.8f,p);
        p.setColor(COLORS[shade]);p.setAlpha((int)(100+155*power));
        c.drawRoundRect(-10.4f,-7.3f,10.4f,7.3f,2.9f,2.9f,p);
        p.setColor(Color.WHITE);p.setAlpha((int)(38+102*power));
        c.drawRoundRect(-8.1f,-5.1f,8.1f,5.1f,2.1f,2.1f,p);
        p.setAlpha((int)(100+150*power));
        c.drawRoundRect(-6.6f,-4,-2.5f,-2.3f,.85f,.85f,p);
    }
    @Override protected void onDraw(Canvas c){
        c.scale(getWidth()/960f,getHeight()/62f);
        p.setColor(0xff19382e);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.4f);
        c.drawPath(wire,p);p.setStyle(Paint.Style.FILL);
        boolean animate=running && motion && isShown() && hasWindowFocus();
        double time=SystemClock.uptimeMillis()*.001;
        for(int i=0;i<=20;i++){
            float x=6+47.4f*i;
            float u=x<=480?x/480f:(960-x)/480f;
            float y=2+78*u-75*u*u;
            float tilt=(x<=480?1:-1)*(78-150*u)*.12f;
            double pulse=.5+.5*Math.cos(time*2.7-i*1.67+.55*Math.sin(time+i));
            float power=animate?(float)(.36+.64*pulse):.9f;
            c.save();c.translate(x,y);c.rotate(tilt);c.translate(0,14);
            bulb(c,i,power);c.restore();
        }
        if(animate)postInvalidateDelayed(65);
    }
    @Override public void onWindowFocusChanged(boolean focus){
        super.onWindowFocusChanged(focus);invalidate();
    }
}
