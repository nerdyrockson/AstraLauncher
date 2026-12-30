package com.gathin.tvhome;

import android.content.SharedPreferences;
import android.widget.TextView;
import android.app.Activity;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.InputStream;
import java.util.Scanner;
import org.json.JSONObject;

final class WeatherPill {
    static SharedPreferences settings(android.content.Context ctx){
        return ctx.getSharedPreferences(Config.SETTINGS_NAME,0);
    }
    static String city(android.content.Context ctx){
        return settings(ctx).getString("weather_city","");
    }
    static String region(android.content.Context ctx){
        return settings(ctx).getString("weather_region","");
    }
    static SharedPreferences cache(TextView v){
        String coords=settings(v.getContext()).getString("weather_coords","");
        return v.getContext().getSharedPreferences("forecast_"+coords,0);
    }
    private static String forecast(String coords){return "https://api.open-meteo.com/v1/forecast?latitude="+coords+"&current=temperature_2m,weather_code,is_day,wind_speed_10m,relative_humidity_2m,precipitation,precipitation_probability,surface_pressure&wind_speed_unit=ms&timezone=auto&temperature_unit=celsius";}
    private static int generation;
    private static SharedPreferences busy;
    private static final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
    private static java.lang.ref.WeakReference<TextView> current;
    private static void display(String label) {
        TextView target=current.get();
        if(target!=null)bind(target,label);
    }
    private static void bind(TextView target,String label){
        int split=label.indexOf(' ');
        String condition=split>0?label.substring(0,split).replace("\uFE0E",""):"";
        if(split>0)label=label.substring(split+1);
        WidgetIcons.pill(target,0,condition);
        target.setCompoundDrawablePadding(Math.round(6*target.getResources().getDisplayMetrics().density));
        target.setText(target.getContext().getString(R.string.weather_summary, label, city(target.getContext())));
    }
    private static java.lang.ref.WeakReference<WeatherDetails> modal=new java.lang.ref.WeakReference<>(null);
    static void close(Activity a){
        WeatherDetails d=modal.get();
        if(d!=null && d.getOwnerActivity()==a)d.dismiss();
    }
    private static void update(boolean loading,boolean failed){
        WeatherDetails d=modal.get();
        if(d!=null && d.isShowing())d.render(loading,failed);
    }
    static void showSaver(TextView v) {
        current=new java.lang.ref.WeakReference<>(v);
        if(city(v.getContext()).isEmpty()){v.setVisibility(android.view.View.GONE);return;}
        v.setVisibility(android.view.View.VISIBLE);
        refresh(v,cache(v),false);
    }
    static void show(Activity a,TextView v) {
        if(v==null)return;
        current=new java.lang.ref.WeakReference<>(v);
        if(city(a).isEmpty()){
            v.setText(R.string.status_set_weather_city);
            v.setOnClickListener(x->a.startActivity(new android.content.Intent(a,LauncherSettingsActivity.class)));
            return;
        }
        SharedPreferences p=cache(v);
        v.setOnClickListener(x->{
            WeatherDetails d=new WeatherDetails(a,p,()->refresh(v,p,true));
            modal=new java.lang.ref.WeakReference<>(d);
            d.show();
            refresh(v,p,true);
        });
        refresh(v,p,false);
    }
    private static void refresh(TextView v,SharedPreferences p,boolean force) {
        long age=System.currentTimeMillis()-p.getLong("when",0);
        String cached=age>=0 && age<7200000?p.getString("now",null):null;
        bind(v,cached==null?"—°":cached);
        if(busy==p || (!force && cached!=null && age<1800000))return;
        if(!force && System.currentTimeMillis()-p.getLong("attempt",0)<60000)return;
        p.edit().putLong("attempt",System.currentTimeMillis()).apply();
        final int request=++generation;
        final String coords=settings(v.getContext()).getString("weather_coords","");
        busy=p;
        update(true,false);
        new Thread(()->{
            HttpURLConnection c=null;
            try {
                c=(HttpURLConnection)new URL(forecast(coords)).openConnection();
                c.setConnectTimeout(6000); c.setReadTimeout(7000);
                try(InputStream in=c.getInputStream(); Scanner sc=new Scanner(in,"UTF-8")) {
                    JSONObject w=new JSONObject(sc.useDelimiter("\\A").next()).getJSONObject("current");
                    int code=w.getInt("weather_code");
                    String icon=code<2?(w.getInt("is_day")==1?"☀":"☾"):code<4?"☁":code<50?"≋":code>=95?"ϟ":(code>=71&&code<=77)||code>=85?"❄":"☂";
                    long temp=Math.round(w.getDouble("temperature_2m"));
                    String label=icon+"\uFE0E "+temp+"°";
                    long now=System.currentTimeMillis();
                    p.edit().putLong("when",now).putString("now",label).putString("details",w.toString())
                        .putString("detail",temp+"°C · "+new java.text.SimpleDateFormat("HH:mm",java.util.Locale.ITALY).format(new java.util.Date(now))).apply();
                    main.post(()->{if(generation!=request || current.get()==null || cache(current.get())!=p)return;display(label);update(false,false);});
                }
            } catch(Exception e) {
                android.util.Log.w("WeatherPill","Weather unavailable",e);
                main.post(()->{if(generation==request)update(false,true);});

            } finally {
                if(c!=null)c.disconnect();
                main.post(()->{if(generation==request)busy=null;});
            }
        },"WeatherPill").start();
    }
}
