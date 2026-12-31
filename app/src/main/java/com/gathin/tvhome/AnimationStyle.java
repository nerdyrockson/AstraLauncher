package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.animation.Interpolator;

enum AnimationStyle {
    CLASSIC("Classic",1f), SNAPPY("Snappy",.65f), SMOOTH("Smooth",1.45f), SPRING("Spring",1.25f);

    static final String KEY="animation_style";
    final String label;
    final float speedFactor;
    AnimationStyle(String label,float factor){this.label=label;speedFactor=factor;}
    static AnimationStyle resolve(String saved){
        for(AnimationStyle s:values())if(s.name().equals(saved))return s;
        return CLASSIC;
    }
    static AnimationStyle read(SharedPreferences prefs){
        return resolve(prefs.getString(KEY,null));
    }
    static AnimationStyle home(Context context,boolean reduced){
        return reduced?CLASSIC:read(context.getSharedPreferences(Config.SETTINGS_NAME,0));
    }
    int ms(int base){return Math.round(base*speedFactor);}
    Interpolator glide(){
        return this==SMOOTH?Motion.SMOOTH:this==SNAPPY?Motion.SNAP:Motion.GLIDE;
    }
    Interpolator focus(boolean overshoot){
        if(this==SPRING)return Motion.BOUNCE;
        return this==CLASSIC && overshoot?Motion.LIFT:glide();
    }
    float stiffness(boolean overshoot){
        if(this==SNAPPY)return 9200f;
        if(this==SMOOTH)return 1950f;
        if(this==SPRING)return 2800f;
        return overshoot?3900f:4100f;
    }
    float damping(boolean overshoot){
        return this==SPRING?.68f:this==CLASSIC && overshoot?.88f:1f;
    }
}
