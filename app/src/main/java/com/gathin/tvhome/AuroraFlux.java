package com.gathin.tvhome;

import android.content.res.Resources;
import android.graphics.*;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

/** A single cached tile per app, with two luminous folds behind the logo. */
final class AuroraFlux {
    private static int ink(float hue,float saturation,float value){
        return Color.HSVToColor(new float[]{(hue+360)%360,saturation,value});
    }
    static Drawable render(Resources res,String pkg,int color,Drawable logo){
        float[] hsv=new float[3];
        Color.colorToHSV(color,hsv);
        float hue=hsv[1]<.24f || hsv[2]<.22f ? Math.floorMod(pkg.hashCode(),360) : hsv[0];
        if(pkg.contains("youtube"))hue=355;
        float second=hue+(hue>310 || hue<35 ? 38 : 54);
        Bitmap art=Bitmap.createBitmap(320,180,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(art);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.DITHER_FLAG|Paint.FILTER_BITMAP_FLAG);
        Shader.TileMode clamp=Shader.TileMode.CLAMP;
        p.setShader(new LinearGradient(0,0,320,165,new int[]{ink(hue,.85f,.68f),
                ink(hue,.77f,.27f),ink(second,.79f,.38f)},new float[]{0,.53f,1},clamp));
        c.drawPaint(p);
        for(int i=0;i<2;i++){
            Path curve=new Path();
            curve.moveTo(-2,134+i*22);
            curve.cubicTo(95,16+i*85,226,228-i*101,322,8+i*50);
            Path fold=new Path(curve);
            fold.lineTo(322,182);fold.lineTo(-2,182);fold.close();
            float tone=i==0?hue:second;
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(45,76,108,197,new int[]{ink(tone,.58f,1),
                    ink(tone,.9f,.71f),ink(tone,.86f,.23f)},null,clamp));
            c.drawPath(fold,p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.6f);
            p.setShader(new LinearGradient(0,0,320,0,new int[]{0xbffffffF,0x24ffffff,0xaaffffff},null,clamp));
            c.drawPath(curve,p);
        }
        p.setStyle(Paint.Style.FILL);
        p.setShader(new RadialGradient(160,90,151,0x99050922,0x00050922,clamp));
        c.drawPaint(p);
        p.setShader(null);
        p.setColorFilter(new PorterDuffColorFilter(Color.WHITE,PorterDuff.Mode.SRC_IN));
        p.setShadowLayer(5,0,2,0x7307112a);
        c.drawBitmap(((BitmapDrawable)logo).getBitmap(),null,new Rect(0,0,320,180),p);
        return new BitmapDrawable(res,art);
    }
}
