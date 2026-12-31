package com.gathin.tvhome;

import android.content.Context;
import android.graphics.*;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.widget.TextView;

/** Keep the complete label accessible while drawing its value at the trailing edge. */
public final class PreferenceRow extends TextView {
    private final Path clip = new Path();
    private final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final RectF rect=new RectF();
    private final float d;
    private Bitmap thumb;
    private int variant=-1;
    public PreferenceRow(Context context,AttributeSet attrs){
        super(context,attrs);
        d=getResources().getDisplayMetrics().density;
        setSingleLine(true);setTextSize(16);
    }
    void wallpaper(int index){
        if(index==variant)return;
        variant=index;
        thumb=index<0?null:new BlueWaves(index).preview();
        invalidate();
    }
    @Override protected void onDraw(Canvas c){
        String label=getText().toString();
        int split=label.indexOf(0xb7);
        if(split<0)split=label.indexOf(": ");
        String value=split<0?"":label.substring(split+1).trim();
        if(split>=0)label=label.substring(0,split).trim();
        boolean toggle=getId()==R.id.autoUpdateChoice || getId()==R.id.lightsChoice || getId()==R.id.snowChoice || getId()==R.id.splashChoice
            || getId()==R.id.animationsChoice || getId()==R.id.advancedChoice;
        boolean on=value.equals("On") || value.equals(getResources().getString(R.string.on));
        float left=16*d,right=getWidth()-16*d,y=getHeight()/2f;
        if(thumb!=null){
            rect.set(left,y-15*d,left+54*d,y+15*d);
            clip.rewind();clip.addRoundRect(rect,6*d,6*d,Path.Direction.CW);
            c.save();c.clipPath(clip);brush.setColor(Color.WHITE);c.drawBitmap(thumb,null,rect,brush);c.restore();
            left+=66*d;
        }
        if(toggle){
            brush.setColor(on?0xff32c675:0x608c96aa);
            c.drawRoundRect(right-37*d,y-11*d,right,y+11*d,11*d,11*d,brush);
            brush.setColor(Color.WHITE);c.drawCircle(right-(on?11:26)*d,y,8.5f*d,brush);
            right-=50*d;
        }else{
            brush.setColor(0xcfffffff);brush.setStrokeWidth(1.7f*d);brush.setStrokeCap(Paint.Cap.ROUND);
            int id=getId();
            if(id==R.id.wallpaperChoice || id==R.id.glassChoice || id==R.id.packChoice ||
               id==R.id.formatChoice || id==R.id.columnsChoice || id==R.id.rowsChoice ||
               id==R.id.opacityChoice || id==R.id.animationStyle || id==R.id.saverTimeout || id==R.id.saverBrightness || id==R.id.nowLayout ||
               id==R.id.continueLayout || id==R.id.continueSource || id==R.id.openOnStartChoice){
                brush.setStyle(Paint.Style.FILL);brush.setColor(0x33ffffff);
                c.drawCircle(right-10*d,y,11*d,brush);
                brush.setColor(Color.WHITE);
                c.drawLine(right-15*d,y-2*d,right-10*d,y+3*d,brush);
                c.drawLine(right-10*d,y+3*d,right-5*d,y-2*d,brush);
                right-=12*d;
            }else{
                c.drawLine(right-5*d,y-5*d,right,y,brush);
                c.drawLine(right,y,right-5*d,y+5*d,brush);
            }
            right-=18*d;
        }
        Paint p=getPaint();p.setColor(Color.WHITE);
        float base=y-(p.ascent()+p.descent())*.5f;
        if(!toggle && !value.isEmpty()){
            float room=Math.max(0,right-left-p.measureText(label)-16*d);
            value=TextUtils.ellipsize(value,getPaint(),room,TextUtils.TruncateAt.END).toString();
            p.setColor(0xddffffff);right-=p.measureText(value);
            c.drawText(value,right,base,p);right-=12*d;
        }
        p.setColor(Color.WHITE);
        c.drawText(TextUtils.ellipsize(label,getPaint(),Math.max(0,right-left),TextUtils.TruncateAt.END).toString(),left,base,p);
    }
}
