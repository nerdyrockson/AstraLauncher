package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;

enum IconPack {
    ORIGINAL, AURORA, GLASS, SMOKED, CLEAR;
    boolean includesName(){return this==SMOKED;}
    boolean usesBareMark(){return this==CLEAR || this==GLASS || this==SMOKED;}
    static IconPack read(Context ctx){
        SharedPreferences p=ctx.getSharedPreferences("appearance",0);
        return resolve(p.getString("icon_pack",null),p.getBoolean("aurora",false));
    }
    static IconPack resolve(String saved, boolean legacy){
        if(saved==null)return legacy?AURORA:ORIGINAL;
        if("FLUX".equals(saved) || "LABELED".equals(saved))return AURORA;
        if("ICON_TEXT".equals(saved))return SMOKED;
        try{return valueOf(saved);}catch(IllegalArgumentException ex){return ORIGINAL;}
    }
    void save(Context ctx){
        ctx.getSharedPreferences("appearance",0).edit().putString("icon_pack",name())
            .putBoolean("aurora",this==AURORA).apply();
    }
}
