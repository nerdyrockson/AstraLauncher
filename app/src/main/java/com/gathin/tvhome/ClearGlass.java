package com.gathin.tvhome;

import android.content.res.Resources;
import android.graphics.*;
import android.graphics.drawable.*;

/** Cached reflections for live surfaces and one-time rendering of clear app tiles. */
final class ClearGlass {
    static final int[] PEARL={0xffffffff,0xffdbfaff,0xffabbdd8,0xffffffff,0xffe6f4ff};
    private static final Shader.TileMode CLAMP=Shader.TileMode.CLAMP;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private Shader reflection,rim,bevel;
    private int width,height;
    void draw(Canvas c,int w,int h,float r,float unit,int base,int opacity){
        if(w!=width||h!=height){
            width=w;height=h;
            reflection=new LinearGradient(0,0,w*.64f,h*.77f,
                    new int[]{0x68ffffff,0x11faffff,0x03ffffff,0x1af6ffff,0x03ffffff,0x02ffffff,0x20daefff},
                    new float[]{0,.17f,.27f,.41f,.42f,.77f,1},CLAMP);
            rim=new LinearGradient(0,0,w,h,new int[]{0xffffffff,0xa0faffff,0x29ffffff,0xabd4faff,0x42ffffff,0xffffffff},
                    new float[]{0,.14f,.37f,.59f,.77f,1},CLAMP);
            bevel=new LinearGradient(0,0,0,h,new int[]{0xf5ffffff,0x126abfff,0x11031c48,0x39bfe9ff,0xf5ffffff},
                    new float[]{0,.22f,.51f,.88f,1},CLAMP);
        }
        p.setShader(null);p.setColor(base);p.setAlpha(Color.alpha(base)*opacity/255);
        p.setStyle(Paint.Style.FILL);
        c.drawRoundRect(0,0,w,h,r,r,p);
        p.setShader(reflection);p.setAlpha(opacity);
        c.drawRoundRect(0,0,w,h,r,r,p);
        p.setStyle(Paint.Style.STROKE);
        for(int i=4;i>=1;i--){
            float inset=i*.72f*unit;
            p.setStrokeWidth(2*inset);
            p.setShader(i==1?rim:bevel);
            p.setAlpha(i==1?opacity:opacity*(6-i)/17);
            c.drawRoundRect(inset,inset,w-inset,h-inset,r-inset,r-inset,p);
        }
    }
    static Drawable render(Resources res,Drawable mark){
        if(!(mark instanceof BitmapDrawable))return mark;
        Bitmap tile=Bitmap.createBitmap(320,180,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(tile);
        new ClearGlass().draw(c,320,180,34,2,0x13071223,255);
        Bitmap art=((BitmapDrawable)mark).getBitmap();
        Bitmap mask=art.extractAlpha();
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        paint.setColor(0x95112740);
        c.drawBitmap(mask,null,new RectF(0,4,320,184),paint);
        paint.setColor(Color.WHITE);
        paint.setShader(new LinearGradient(0,30,0,150,PEARL,null,CLAMP));
        c.drawBitmap(mask,null,new RectF(0,0,320,180),paint);
        return new BitmapDrawable(res,tile);
    }
}
