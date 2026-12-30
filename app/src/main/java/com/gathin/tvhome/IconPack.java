package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;

enum IconPack {
    ORIGINAL, AURORA, GLASS, SMOKED, FLUX, LABELED, CLEAR;
    boolean includesName(){return this==SMOKED || this==LABELED;}
    static IconPack read(Context ctx){
        SharedPreferences p=ctx.getSharedPreferences("appearance",0);
        return resolve(p.getString("icon_pack",null),p.getBoolean("aurora",false));
    }
    static IconPack resolve(String saved, boolean legacy){
        if(saved==null)return legacy?AURORA:ORIGINAL;
        try{return valueOf(saved);}catch(IllegalArgumentException ex){return ORIGINAL;}
    }
    void save(Context ctx){
        ctx.getSharedPreferences("appearance",0).edit().putString("icon_pack",name())
            .putBoolean("aurora",this==AURORA).apply();
    }
}
