package com.gathin.tvhome;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.View;

/** Lens surfaces drawn at the target size. Shader geometry is reused across frames. */
public class Liquid extends Drawable {
    static final int PANEL=0, PILL=1, ROW=2, CHOICE=3, TILE=4, FOCUS=5, SHELF=6, DOCK=7;
    static final String KEY="liquid_style";
    static boolean soft,frosted,clear;
    private static int accent=0xff5494ff;
    private int preparedAccent, frostAccent;
    // Keep the original opacity and brightness hierarchy. Colour only the cached
    // gradient stops, never the text, app artwork or wallpaper pixels.
    static int tone(int color){
        int l=(54*Color.red(color)+183*Color.green(color)+19*Color.blue(color))>>8;
        int mean=(54*Color.red(accent)+183*Color.green(accent)+19*Color.blue(accent))>>8;
        float weight=.84f*Math.min(l/(float)mean,(255-l)/(float)(255-mean));
        return Color.argb(Color.alpha(color),Math.round(l+weight*(Color.red(accent)-mean)),
            Math.round(l+weight*(Color.green(accent)-mean)),Math.round(l+weight*(Color.blue(accent)-mean)));
    }
    static int[] palette(int... colors){
        for(int i=0;i<colors.length;i++)colors[i]=tone(colors[i]);
        return colors;
    }
    static int style(Context c){
        android.content.SharedPreferences prefs=c.getSharedPreferences("appearance",0);
        return prefs.getInt("glass_variant",prefs.getBoolean(KEY,true)?0:1);
    }
    static boolean active(Context c){return style(c)!=1;}
    static void theme(Context c){
        clear=style(c)==3;
        soft=style(c)==2;
        frosted=style(c)==1;
        accent=BlueWaves.accent(c);
        c.getTheme().applyStyle(R.style.LiquidSurfaces,true);
    }
    public static final class Panel extends Liquid { public Panel(){super(PANEL);} }
    public static final class Pill extends Liquid { public Pill(){super(PILL);} }
    public static final class Row extends Liquid { public Row(){super(ROW);} }
    public static final class Choice extends Liquid { public Choice(){super(CHOICE);} }
    public static final class Tile extends Liquid { public Tile(){super(TILE);} }
    final int kind;
    int opacity=255;
    boolean focus,selected,pressed;
    float unit=Resources.getSystem().getDisplayMetrics().density,round;
    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.DITHER_FLAG);
    final RectF rect=new RectF();
    Shader body,edge,shine,inner;
    Liquid(int type){kind=type;}
    @Override public ConstantState getConstantState(){
        final int type=kind;
        return new ConstantState(){
            public Drawable newDrawable(){return new Liquid(type);}
            public int getChangingConfigurations(){return 0;}
        };
    }
    @Override public boolean isStateful(){return kind==PILL||kind==ROW||kind==CHOICE;}
    private static boolean has(int[] a,int state){for(int x:a)if(x==state)return true;return false;}
    @Override protected boolean onStateChange(int[] states){
        boolean f=has(states,android.R.attr.state_focused),s=has(states,android.R.attr.state_selected)||has(states,android.R.attr.state_activated),p=has(states,android.R.attr.state_pressed);
        if(f==focus&&s==selected&&p==pressed)return false;
        focus=f;selected=s;pressed=p;body=null;invalidateSelf();return true;
    }
    @Override protected void onBoundsChange(Rect b){body=null;}
    @Override public void setAlpha(int a){opacity=a;invalidateSelf();}
    @Override public int getAlpha(){return opacity;}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    @Override public void setColorFilter(ColorFilter f){paint.setColorFilter(f);}
    @Override public void draw(Canvas c){
        Rect b=getBounds();
        float r=kind==PILL?b.height()/2f:(kind==PANEL?23:kind==TILE?16:kind==CHOICE?18:15)*unit;
        render(c,b.left,b.top,b.right,b.bottom,r,unit);
    }
    private WaveLens refraction;
    private Shader frostFill,frostEdge;
    private float frostW,frostH;
    // Dashboard and dock both pass logical coordinates. The wallpaper sampler uses physical units.
    void panel(Canvas c,View owner,float x,float y,float width,float height,float units,boolean liquid){
        if(liquid){
            refract(c,owner,x,y,width,height,24,units);
            render(c,x,y,x+width,y+height,24,1);
            return;
        }
        if(frostFill==null||frostAccent!=accent||width!=frostW||height!=frostH){
            frostAccent=accent;frostW=width; frostH=height;
            frostFill=new LinearGradient(0,0,0,height,palette(0x78dfebff,0x39ccdcff,0x18253558,0x14243876,0x374f76df,0x64799afa),new float[]{0,.045f,.24f,.57f,.89f,1},Shader.TileMode.CLAMP);
            frostEdge=new LinearGradient(0,0,width,height,palette(0xeaf0faff,0x7897adcd,0xb7d2deff,0x8dbad1ff),null,Shader.TileMode.CLAMP);
        }
        c.save();c.translate(x,y);
        paint.setStyle(Paint.Style.FILL);paint.setShader(null);paint.setColor(tone(0xb4233552));
        c.drawRoundRect(0,0,width,height,20,20,paint);
        paint.setColor(Color.WHITE);paint.setShader(frostFill);
        c.drawRoundRect(0,0,width,height,20,20,paint);
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.3f);paint.setShader(frostEdge);
        c.drawRoundRect(0,0,width,height,20,20,paint);
        paint.setShader(null);paint.setColor(0x27ecf4ff);paint.setStrokeWidth(1.4f);
        c.drawRoundRect(2,2,width-2,height-2,18,18,paint);
        c.restore();
    }
    void refract(Canvas c,View owner,float x,float y,float width,float height,float radius,float units){
        if(android.os.Build.VERSION.SDK_INT<33)return;
        if(refraction==null)refraction=new WaveLens();
        refraction.draw(c,owner,x,y,width,height,radius,units);
    }
    int w,h;
    private void prepare(int width,int height){
        w=width;h=height;lensEdge=null;diffusion=null;
        int[] colors;
        if((focus||pressed)&&(kind==PILL||kind==ROW))colors=palette(0xeefaffff,0xccf2faff,0xbae1efff,0xe1ffffff);
        else if(kind==CHOICE && (focus||selected))colors=focus?
            palette(0x89bce5ff,0x684d91c4,0x60265598,0x829edfff):palette(0x9660f4e3,0x6844afbd,0x77227399,0x8840d8c6);
        else if(kind==PANEL)colors=palette(0xe34f719d,0xe2163257,0xea0a1937,0xe5315595);
        else if(kind==ROW)colors=palette(0x16ffffff,0x03ffffff,0x07132557,0x12b9daff);
        else if(kind==FOCUS)colors=palette(0x58ffffff,0x06ffffff,0x00ffffff,0x21c8eeff);
        else if(kind==SHELF)colors=palette(0x667799c8,0x551b3266,0x88051438,0x78305297);
        else if(kind==DOCK)colors=palette(0x8dd8f6ff,0x387fa8fc,0x4c153f9a,0x6399d9ff);
        else colors=palette(0x7284a9db,0x491e457c,0x6c101e47,0x735886bd);
        if(frosted && !focus && !pressed && !selected && kind!=ROW){
            colors=kind==PANEL ? palette(0xf3546791,0xf12a3958,0xf11a2845,0xf2425876)
                              : palette(0xcf8499b4,0xc4354868,0xc6253454,0xc9556989);
        }
        body=new LinearGradient(0,0,0,h,colors,new float[]{0,.17f,.68f,1},Shader.TileMode.CLAMP);
        edge=new LinearGradient(0,0,w,h,palette(0xfcffffff,0x66ccedff,0x2fbad9ff,0xb995ccff,0x55ffffff,0xfeffffff),
                new float[]{0,.18f,.39f,.66f,.81f,1},Shader.TileMode.CLAMP);
        shine=new RadialGradient(.21f*w,-.19f*h,.94f,palette(0x59ffffff,0x00ffffff),null,Shader.TileMode.CLAMP);
        Matrix m=new Matrix();m.setScale(w*.7f,h*.63f,w*.21f,-.19f*h);shine.setLocalMatrix(m);
        inner=new LinearGradient(0,0,0,h,palette(0x99ffffff,0x0affffff,0x18022472,0x9588eaff),new float[]{0,.16f,.77f,1},Shader.TileMode.CLAMP);
    }
    private void coat(Canvas c,float inset,float line,Shader shader,int alpha,float radius){
        rect.set(inset,inset,w-inset,h-inset);
        paint.setStyle(line==0?Paint.Style.FILL:Paint.Style.STROKE);
        paint.setStrokeWidth(line);paint.setShader(shader);paint.setColor(Color.WHITE);
        paint.setAlpha(alpha*opacity/255);
        float r=Math.max(0,radius-inset);
        c.drawRoundRect(rect,r,r,paint);
    }
    private final ClearGlass mirror=new ClearGlass();
    private Shader diffusion, glint, falloff;
    private void softSurface(Canvas c,float radius,float dp){
        boolean hot=kind==FOCUS||focus||pressed;
        boolean pale=hot&&(kind==PILL||kind==ROW);
        boolean quiet=kind==ROW&&!hot;
        if(diffusion==null){
            float span=Math.min(.24f,Math.max(.055f,radius*1.3f/(w+h)));
            float g=Math.max(.018f,span*.38f);
            glint=new LinearGradient(0,0,(w+h)*.5f,(w+h)*.5f,
                palette(0xffffffff,0xfffffbef,0x68fff7ef,0x26ffffff,0x62fff7ef,0xffffffff,0xffffffff),
                new float[]{0,g,span,.49f,1-span,1-g,1},Shader.TileMode.CLAMP);
            falloff=new LinearGradient(0,0,(w+h)*.5f,(w+h)*.5f,
                palette(0xfffff8e9,0x18fff9eb,0x00ffffff,0x0dffffff,0xffffffff),
                new float[]{0,span,.48f,1-span,1},Shader.TileMode.CLAMP);
            int[] tint=kind==PANEL?palette(0xe139485d,0xe7212b42,0xe62b364b):
                kind==SHELF?palette(0x435f6472,0x54283249,0x8c141e39):
                kind==DOCK?palette(0x58f7f3ed,0x35dceaff,0x60b2c8e6):
                kind==FOCUS?palette(0x24ffffff,0x01ffffff,0x0cffffff):
                palette(0x42fffaf0,0x20ecf1ff,0x35f4f4fa);
            diffusion=new LinearGradient(0,0,0,h,tint,null,Shader.TileMode.CLAMP);
        }
        if(quiet)return;
        coat(c,0,0,diffusion,255,radius);
        if(hot||selected){
            paint.setShader(null);paint.setStyle(Paint.Style.FILL);
            paint.setColor(pale?0xc8fffcf8:kind==FOCUS?0x05ffffff:hot?0x33fffdf6:tone(0x3077f3ef));
            c.drawRoundRect(0,0,w,h,radius,radius,paint);
        }
        for(int i=5;i>0;i--){
            float thickness=i*1.55f*dp;
            coat(c,thickness/2,thickness,falloff,23+(5-i)*13,radius);
        }
        coat(c,0,0,falloff,72,radius);
        coat(c,.6f*dp,1.15f*dp,glint,255,radius);
        if(hot||selected){
            paint.setShader(null);paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth((hot?1.3f:1.35f)*dp);
            paint.setColor(hot?0xebffffff:tone(0xbba6ffef));
            c.drawRoundRect(dp,dp,w-dp,h-dp,radius,radius,paint);
            if(kind==FOCUS)coat(c,-1.7f*dp,3.8f*dp,glint,150,radius+dp);
        }
    }
    // Focus is independent of the material underneath it.
    private Shader lensEdge,lensTint,lensInner;
    private void drawSelector(Canvas c,float r,float dp){
        boolean artwork=kind==FOCUS;
        boolean light=kind==ROW||kind==PILL;
        if(lensEdge==null){
            lensEdge=new LinearGradient(0,0,(w+h)*.5f,(w+h)*.5f,
                palette(0xffffffff,0xfffaffff,0xa0def5ff,0x68b6dfff,0xc0e2faff,0xffffffff,0xffffffff),
                new float[]{0,.09f,.24f,.5f,.78f,.93f,1},Shader.TileMode.CLAMP);
            lensInner=new LinearGradient(0,0,0,h,palette(0xdfffffff,0x228ddcff,0x1805204a,0x54a2edff,0xcaffffff),
                new float[]{0,.18f,.55f,.89f,1},Shader.TileMode.CLAMP);
            int[] tint=artwork?palette(0x47ffffff,0x0affffff,0x01ffffff,0x05dcfaff,0x2cebffff):
                light?palette(0xfcffffff,0xe3f6fdff,0xb7d8edff,0xc0bfe4ff,0xf7ffffff):
                palette(0xb298d8ff,0x9b528fcc,0x883764aa,0x965689c9,0xc2b0eeff);
            lensTint=new LinearGradient(0,0,0,h,tint,new float[]{0,.13f,.56f,.86f,1},Shader.TileMode.CLAMP);
        }
        if(artwork){
            paint.setShader(null);paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(4*dp);paint.setColor(0x59203b6d);
            c.drawRoundRect(0,0,w,h,r,r,paint);
            coat(c,-.4f*dp,3.8f*dp,lensInner,110,r);
        }
        coat(c,0,0,lensTint,255,r);
        coat(c,0,0,shine,artwork?65:155,r);
        coat(c,2.1f*dp,3.5f*dp,lensInner,145,r);
        coat(c,1.9f*dp,.65f*dp,lensInner,200,r);
        coat(c,.8f*dp,1.55f*dp,lensEdge,255,r);
    }
    void render(Canvas c,float l,float t,float right,float bottom,float radius,float dp){
        int width=Math.round(right-l),height=Math.round(bottom-t);
        if(width<=0||height<=0)return;
        if(body==null||width!=w||height!=h||preparedAccent!=accent){preparedAccent=accent;prepare(width,height);}
        c.save();c.translate(l,t);
        if(kind==FOCUS||focus||pressed){drawSelector(c,radius,dp);c.restore();return;}
        if(frosted && kind!=ROW){
            coat(c,0,0,body,255,radius);
            coat(c,.8f*dp,1.35f*dp,edge,selected?255:174,radius);
            coat(c,2.4f*dp,1.1f*dp,inner,95,radius);
            c.restore();return;
        }
        if(clear && kind!=ROW && !selected){
            mirror.draw(c,w,h,radius,dp,kind==PANEL?0x92071123:kind==SHELF?0x4507162a:0x1607162a,opacity);
            c.restore();return;
        }
        if(soft){softSurface(c,radius,dp);c.restore();return;}
        boolean quiet=kind==ROW&&!focus&&!pressed;
        boolean hot=kind==FOCUS||focus||pressed;
        if(hot && kind==FOCUS){
            coat(c,-2*dp,5*dp,inner,145,radius);
            coat(c,-1*dp,2*dp,edge,230,radius);
        }
        coat(c,0,0,body,255,radius);
        if(!quiet){
            coat(c,0,0,shine,kind==FOCUS?80:150,radius);
            coat(c,2.7f*dp,3.8f*dp,inner,kind==FOCUS?184:107,radius);
            coat(c,1.9f*dp,1*dp,inner,170,radius);
            coat(c,.8f*dp,1.5f*dp,edge,kind==CHOICE&&!focus?141:242,radius);
            if(hot||selected){
                paint.setShader(null);paint.setColor(selected&&!focus?tone(0xff77ffe3):0xeaffffff);
                paint.setStrokeWidth((hot?1.3f:1.4f)*dp);
                c.drawRoundRect(dp,dp,w-dp,h-dp,radius,radius,paint);
            }
        }
        c.restore();
    }
}
