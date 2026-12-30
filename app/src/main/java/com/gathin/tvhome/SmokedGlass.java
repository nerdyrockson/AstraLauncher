package com.gathin.tvhome;

import android.content.res.Resources;
import android.graphics.*;
import android.graphics.drawable.*;
import android.text.TextPaint;
import android.text.TextUtils;

/** Compose the monochrome mark and caption once, when an app first becomes visible. */
final class SmokedGlass {
    static Drawable render(Resources res, String name, Drawable mark) {
        Bitmap tile=Bitmap.createBitmap(320,180,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(tile);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        Shader.TileMode clamp=Shader.TileMode.CLAMP;
        p.setShader(new LinearGradient(0,0,0,180,new int[]{
            0x4affffff,0x24ffffff,0x0dffffff,0x23ffffff},new float[]{0,.25f,.59f,1},clamp));
        c.drawRoundRect(0,0,320,180,34,34,p);
        p.setShader(new RadialGradient(7,3,118,0x42ffffff,0x00ffffff,clamp));
        c.drawRoundRect(0,0,320,180,34,34,p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.8f);
        p.setShader(new LinearGradient(0,0,320,180,new int[]{
            0xffffffff,0x56ecf3ff,0x23ffffff,0x40ffffff,0xcaffffff},
            new float[]{0,.18f,.54f,.85f,1},clamp));
        c.drawRoundRect(1,1,319,179,33,33,p);
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        Bitmap art=((BitmapDrawable)mark).getBitmap();
        Rect bounds=new Rect(art.getWidth(),art.getHeight(),0,0);
        int[] row=new int[art.getWidth()];
        for(int y=0;y<art.getHeight();y++){
            art.getPixels(row,0,row.length,0,y,row.length,1);
            for(int x=0;x<row.length;x++)if(Color.alpha(row[x])>80){
                bounds.left=Math.min(bounds.left,x);
                bounds.right=Math.max(bounds.right,x+1);
                bounds.top=Math.min(bounds.top,y);
                bounds.bottom=Math.max(bounds.bottom,y+1);
            }
        }
        if(!bounds.isEmpty()){
            float scale=TileOptics.markScale(bounds.width(),bounds.height());
            float x=scale*bounds.width()/2,y=scale*bounds.height()/2;
            p.setColorFilter(new PorterDuffColorFilter(0xfffaf9ff,PorterDuff.Mode.SRC_IN));
            c.drawBitmap(art,bounds,new RectF(160-x,65-y,160+x,65+y),p);
        }
        TextPaint text=new TextPaint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
        text.setTypeface(res.getFont(R.font.outfit_regular));
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(25);
        text.setColor(0xfffaf9ff);
        text.setShadowLayer(3f,0f,1f,0x90354660);
        if(text.measureText(name)>272)text.setTextSize(Math.max(19,25*272/text.measureText(name)));
        String label=TextUtils.ellipsize(name,text,272,TextUtils.TruncateAt.END).toString();
        c.drawText(label,160,151,text);
        return new BitmapDrawable(res,tile);
    }
}
