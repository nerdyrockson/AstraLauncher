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

    static void cycle(SharedPreferences prefs,String key){
        WidgetStyle next=values()[(read(prefs,key).ordinal()+1)%values().length];
        if(next==SPLIT && !Dashboard.SPOTLIGHT.equals(key))next=STUDIO;
        prefs.edit().remove(key).putString(key+"_style",next.name()).apply();
    }
}
