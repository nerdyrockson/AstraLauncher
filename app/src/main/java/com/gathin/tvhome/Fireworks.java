package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;
import java.util.Random;

/** Two staggered rockets with preallocated spark trajectories, in screen-height units. */
final class Fireworks extends View {
    static final String KEY="home_fireworks";
    private static final int[] COLORS={0xffffc45d,0xff54eaff,0xffff709e,0xffac94ff,0xff65ffbd};
    private static final int[] DAYLIGHT={0xffea6312,0xff0071d6,0xffd91066,0xff7433df,0xff008275};
    private final boolean daylight;
    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random random=new Random();
    private final Shell[] shells={new Shell(),new Shell()};
    private boolean running;
    private long started;

    Fireworks(Context context){
        super(context);
        daylight=BlueWaves.white(context);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        ink.setStrokeCap(Paint.Cap.ROUND);
    }

    void running(boolean enabled){
        running=enabled;
        started=SystemClock.uptimeMillis();
        shells[0].launch(0);
        shells[1].launch(1.75f);
        invalidate();
    }
    @Override public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);
        invalidate();
    }
    @Override protected void onDraw(Canvas canvas){
        if(!running || !hasWindowFocus() || getHeight()==0)return;
        float time=(SystemClock.uptimeMillis()-started)*.001f;
        int save=canvas.save();
        canvas.scale(getHeight(),getHeight());
        for(Shell shell:shells)shell.draw(canvas,time,getWidth()/(float)getHeight());
        canvas.restoreToCount(save);
        postInvalidateDelayed(32);
    }

    private final class Shell {
        final float[] dx=new float[64],dy=new float[64];
        float start,rise,peak,center,origin;
        int color;
        void launch(float at){
            start=at;
            rise=1.05f+random.nextFloat()*.32f;
            peak=.113f+random.nextFloat()*.065f;
            center=(this==shells[0]?.385f:.49f)+random.nextFloat()*.075f;
            origin=this==shells[0]?.035f:.965f;
            color=(daylight?DAYLIGHT:COLORS)[random.nextInt(COLORS.length)];
            for(int i=0;i<dx.length;i++){
                double angle=i*2.39996+random.nextFloat()*.08;
                float speed=(i%3==0?.135f:.245f)*(.75f+.3f*random.nextFloat());
                dx[i]=(float)Math.cos(angle)*speed;
                dy[i]=(float)Math.sin(angle)*speed;
            }
        }
        float y(float t){
            float remaining=1-t;
            return peak+(1.025f-peak)*remaining*(.32f+.68f*remaining);
        }
        void draw(Canvas c,float now,float width){
            float age=now-start;
            if(age<0)return;
            float x=center*width;
            float drift=(center-origin)*width;
            if(age<rise){
                float t=age/rise;
                for(int i=10;i>=0;i--){
                    float a=t-i*.014f,b=a-.014f;
                    ink.setColor(color);
                    ink.setAlpha(190-i*17);
                    ink.setStrokeWidth(.004f-i*.0003f);
                    c.drawLine(x-drift*(1-a),y(a),x-drift*(1-b),y(b),ink);
                }
                glow(c,x-drift*(1-t),y(t),.004f,230);
                return;
            }
            float t=age-rise;
            if(t>=1.8f){launch(now+.45f+random.nextFloat()*.65f);return;}
            float fade=1-t/1.8f;
            float radius=t/(1+.88f*t);
            float earlier=Math.max(0,t-.085f*fade);
            float tail=earlier/(1+.88f*earlier);
            if(t<.32f)glow(c,x,peak,.012f*(1-t/.32f),(int)(190*(1-t/.32f)));
            for(int i=0;i<dx.length;i++){
                float sx=x+dx[i]*radius,sy=peak+dy[i]*radius+.058f*t*t;
                int alpha=(int)(225*fade*((i+(int)(t*12))%5==0?.55f:1f));
                ink.setColor(i%3==0?(daylight?0xffdc5400:0xffffe8ae):color);
                ink.setAlpha(alpha/2);
                ink.setStrokeWidth(.005f*fade+.001f);
                float tx=x+dx[i]*tail,ty=peak+dy[i]*tail+.058f*earlier*earlier;
                c.drawLine(tx,ty,sx,sy,ink);
                ink.setStrokeWidth(.0022f*fade+.0007f);
                ink.setAlpha(alpha);
                c.drawLine(tx,ty,sx,sy,ink);
                if(i%2==0){
                    ink.setColor(daylight?color:0xfffcfaff);
                    ink.setAlpha(alpha);
                    c.drawCircle(sx,sy,.00175f*fade,ink);
                }
            }
        }
        void glow(Canvas c,float x,float y,float size,int alpha){
            ink.setColor(color);
            ink.setAlpha(alpha/6);
            c.drawCircle(x,y,size*3,ink);
            ink.setAlpha(alpha/2);
            c.drawCircle(x,y,size*1.6f,ink);
            ink.setColor(0xfffff5dc);
            ink.setAlpha(alpha);
            c.drawCircle(x,y,size,ink);
        }
    }
}
