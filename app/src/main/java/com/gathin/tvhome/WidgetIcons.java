package com.gathin.tvhome;

import android.graphics.*;
import android.graphics.drawable.*;
import android.widget.TextView;
import androidx.core.graphics.PathParser;

/** Shared pre-rendered artwork for dashboard headings and header pills. */
final class WidgetIcons {
    private final Bitmap music, video;
    private final Paint sampler=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final RectF target=new RectF();

    WidgetIcons(IconPack pack){
        music=make(pack,true);
        video=make(pack,false);
    }

    void draw(Canvas c,boolean note){
        float x=note?16:284;
        target.set(x,13,x+26,39);
        c.drawBitmap(note?music:video,null,target,sampler);
    }

    static Paint mediaTint(IconPack pack,boolean warm){
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        tint(p,pack,warm,null,-13);
        return p;
    }

    private static void tint(Paint p,IconPack pack,boolean note,String weather,float offset){
        Shader.TileMode clamp=Shader.TileMode.CLAMP;
        boolean original=pack==IconPack.ORIGINAL;
        boolean aurora=pack==IconPack.AURORA || pack==IconPack.LABELED;
        if(pack==IconPack.FLUX){
            int[] colors=weather!=null?new int[]{0xffffefa0,0xffffa26e,0xffff78bb}
                    :note?new int[]{0xffffbff1,0xffff78cd,0xffbd9aff}
                         :new int[]{0xffa4fff3,0xff53ecff,0xff89aaff};
            p.setShader(new LinearGradient(3+offset,3+offset,23+offset,23+offset,colors,null,clamp));
        }else if(pack==IconPack.CLEAR){
            p.setShader(new LinearGradient(0,offset,0,26+offset,ClearGlass.PEARL,null,clamp));
        }else if(pack==IconPack.GLASS){
            p.setShader(new LinearGradient(5+offset,2+offset,18+offset,24+offset,new int[]{0xffffffff,0xffc7e4ff,0xffffffff},null,clamp));
        }
        p.setColor(aurora?(note?0xffffb6ed:0xff83e6ff):Color.WHITE);
        if(original)p.setShader(new LinearGradient(5+offset,2+offset,18+offset,24+offset,
                new int[]{0xff59deff,0xffa58cff,0xffff80b1},null,clamp));
        if(aurora && weather!=null)p.setColor(0xffffd990);
    }

    private static Bitmap make(IconPack pack,boolean note){
        return make(pack,note,null,null,false);
    }

    static void pill(TextView button,int id,String weather){
        IconPack pack=IconPack.read(button.getContext());
        Drawable mark=id==0?null:button.getContext().getDrawable(id).mutate();
        int size=Math.round(22*button.getResources().getDisplayMetrics().density);
        StateListDrawable states=new StateListDrawable();
        boolean warm=id==R.drawable.ic_settings || id==R.drawable.ic_home_settings_pill;
        for(boolean focus:new boolean[]{true,false}){
            Bitmap icon=make(pack,warm,mark,weather,focus);
            icon.setDensity(button.getResources().getDisplayMetrics().densityDpi);
            // Keep the full render for Control Center. The pill already constrains its bounds.
            BitmapDrawable d=new BitmapDrawable(button.getResources(),icon);
            d.setFilterBitmap(true);
            states.addState(focus?new int[]{android.R.attr.state_focused}:new int[0],d);
        }
        states.setBounds(0,0,size,size);
        button.setCompoundDrawableTintList(null);
        button.setCompoundDrawablesRelative(states,null,null,null);
    }

    private static Bitmap make(IconPack pack,boolean note,Drawable mark,String weather,boolean focus){
        Bitmap result=Bitmap.createBitmap(104,104,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(result);
        c.scale(4,4);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        c.scale(.92f,.92f,13,13);
        tint(p,pack,note,weather,0);
        if(mark!=null || weather!=null){
            if(focus){p.setShader(null);p.setColor(0xff172841);}
            if(mark!=null){
                int layer=c.saveLayer(0,0,26,26,null);
                mark.setBounds(0,0,26,26);
                mark.draw(c);
                p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
                c.drawRect(0,0,26,26,p);
                c.restoreToCount(layer);
            }else{
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(2.2f);
                p.setStrokeJoin(Paint.Join.ROUND);
                p.setStrokeCap(Paint.Cap.ROUND);
                String path;
                switch(weather){
                    case "☀":path="M13,7 A6,6 0 1,0 13.01,7 M13,1 V4 M13,22 V25 M1,13 H4 M22,13 H25 M4,4 L6,6 M20,20 L22,22 M4,22 L6,20 M20,6 L22,4";break;
                    case "☾":path="M16,2 A11,11 0 1,0 24,17 A10,10 0 0,1 16,2 Z";break;
                    case "≋":path="M3,7 H19 M6,13 H23 M3,19 H19";break;
                    case "ϟ":path="M15,2 L5,15 H12 L10,24 L22,10 H15 Z";break;
                    case "❄":path="M13,2 V24 M3,7 L23,19 M3,19 L23,7 M10,4 L13,7 L16,4 M10,22 L13,19 L16,22";break;
                    case "☂":path="M7,15 A4.5,4.5 0 0,1 7,6 A7,7 0 0,1 20,7 A4,4 0 0,1 20,15 Z M8,19 L6,23 M14,19 L12,23 M20,19 L18,23";break;
                    default:path="M7,20 A5,5 0 0,1 6,10 A7,7 0 0,1 20,11 A4.5,4.5 0 0,1 20,20 Z";
                }
                c.drawPath(PathParser.createPathFromPathData(path),p);
            }
        }else if(note){
            c.drawPath(PathParser.createPathFromPathData(
                "M9,5 L23,2 V17 C23,22 15,23 15,18 C15,16 18,14 20.5,15 V7 L11.5,9 V20 C11.5,25 3.5,26 3.5,21 C3.5,19 6.5,17 9,18 Z"),p);
        }else{
            c.drawPath(PathParser.createPathFromPathData(
                    "M5,4 Q5,1 8,2.5 L23,11 Q26,13 23,15 L8,23.5 Q5,25 5,22 Z"),p);
        }
        return result;
    }
}
