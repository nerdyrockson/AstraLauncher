package com.gathin.tvhome;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.graphics.*;
import android.view.*;

// Created in code with runtime dependencies, never inflated from XML.
@android.annotation.SuppressLint("ViewConstructor")
final class AstraSplash extends View {
    private static boolean shown;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Bitmap icon;
    private final RectF tile=new RectF(-66,-66,66,66);
    private final Path mask=new Path();
    static final String KEY="splash_enabled";
    private final WallpaperPlayer wallpaper;
    private final Liquid card=new Liquid(Liquid.PANEL);
    private final Liquid frame=new Liquid(Liquid.TILE);
    private final Shader light=new LinearGradient(-48,0,48,0,new int[]{0x00ffffff,0x68ffffff,0x00ffffff},null,Shader.TileMode.CLAMP);
    private long start=-1;
    private boolean fading;
    private final Runnable begin=()->{
        if(isAttachedToWindow() && hasWindowFocus() && start<0){
            start=android.os.SystemClock.uptimeMillis();
            invalidate();
        }
    };
    @Override public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);
        if(focused && start<0)invalidate();
    }
    private final Runnable remove=this::dismiss;

    static AstraSplash show(Activity host,WallpaperPlayer wallpaper){
        if(shown || !ValueAnimator.areAnimatorsEnabled())return null;
        shown=true;
        if(!host.getSharedPreferences(Config.SETTINGS_NAME,0).getBoolean(KEY,true))return null;
        AstraSplash splash=new AstraSplash(host,wallpaper);
        ViewGroup parent=host.findViewById(android.R.id.content);
        parent.addView(splash,-1,-1);
        return splash;
    }
    private AstraSplash(Activity host,WallpaperPlayer wallpaper){
        super(host);
        this.wallpaper=wallpaper;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        BitmapFactory.Options opts=new BitmapFactory.Options();
        opts.inScaled=false;
        icon=BitmapFactory.decodeResource(getResources(),R.mipmap.astra_icon,opts);
        mask.addRoundRect(tile,32,32,Path.Direction.CW);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(getResources().getFont(R.font.outfit_medium));
        p.setTextSize(32);
    }
    void dismiss(){
        removeCallbacks(remove);
        if(getParent() instanceof ViewGroup parent)parent.removeView(this);
        removeCallbacks(begin);
    }
    private static float smooth(float t){
        return TileOptics.smooth(t);
    }
    @Override protected void onDraw(Canvas c){
        float t=start<0?0:(android.os.SystemClock.uptimeMillis()-start)/1000f;
        wallpaper.drawSplashBackground(c);
        c.drawColor(0x26041023);
        c.translate(getWidth()/2f,getHeight()/2f);
        float scale=Math.min(getWidth()/960f,getHeight()/540f);
        c.scale(scale,scale);
        p.setShader(null);p.setColor(Color.WHITE);p.setStyle(Paint.Style.FILL);
        float reveal=1-smooth(t/.55f);
        c.save();
        float zoom=1-.08f*reveal;
        c.scale(zoom,zoom);
        card.render(c,-164,-141,164,141,42,1);
        c.save();c.translate(0,-32+20*reveal);
        c.scale(1-.24f*reveal,1-.24f*reveal);
        frame.render(c,-73,-73,73,73,38,1);
        c.save();c.clipPath(mask);
        c.drawBitmap(icon,null,tile,p);
        c.translate(-145+290*smooth((t-.12f)/.8f),0);
        c.rotate(22);p.setShader(light);c.drawRect(-49,-110,49,110,p);
        c.restore();
        c.restore();
        float label=smooth((t-.24f)/.36f);
        p.setStyle(Paint.Style.FILL);p.setShader(null);p.setAlpha((int)(255*label));
        c.drawText("Astra Launcher",0,95-12*label,p);
        c.restore();
        if(start<0)postOnAnimation(begin);
        else if(t<.94f)postInvalidateOnAnimation();
        else if(!fading){
            fading=true;
            animate().alpha(0).setDuration(240).withEndAction(remove).start();
        }
    }
}
