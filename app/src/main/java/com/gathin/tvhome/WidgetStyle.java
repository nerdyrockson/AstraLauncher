package com.gathin.tvhome;

import android.content.SharedPreferences;

enum WidgetStyle {
    STUDIO("Studio"), ORIGINAL("Original"), SPOTLIGHT("Spotlight"), SPLIT("Split");

    final String label;
    WidgetStyle(String label){this.label=label;}

    static WidgetStyle read(SharedPreferences prefs,String key){
        String name=prefs.getString(key+"_style",null);
        for(WidgetStyle style:values())if(style.name().equals(name))return style;
        if(prefs.contains(key))return prefs.getBoolean(key,true)?SPOTLIGHT:ORIGINAL;
        return STUDIO;
    }

    WidgetStyle next(boolean allowSplit){
        WidgetStyle result=values()[(ordinal()+1)%values().length];
        return result==SPLIT && !allowSplit ? STUDIO : result;
    }

    static void cycle(SharedPreferences prefs,String key){
        WidgetStyle next=read(prefs,key).next(Dashboard.SPOTLIGHT.equals(key));
        prefs.edit().remove(key).putString(key+"_style",next.name()).apply();
    }
}
