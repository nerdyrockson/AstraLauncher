package com.gathin.tvhome;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.ColorDrawable;
import android.view.*;
import android.widget.*;
import java.util.Locale;
import org.json.JSONObject;

final class WeatherDetails extends Dialog {
    private final SharedPreferences cache;
    private final TextView temperature,conditions,footer;
    private final TextView[] values=new TextView[4];
    private final float scale;
    private final Runnable request;
    private static final String[] names={"Wind","Humidity","Precipitation","Pressure"};
    private static final String[] paths={
        "M2 8H12A3 3 0 1 0 9 5 M2 12H19A3 3 0 1 0 16 9 M4 16H13A3 3 0 1 1 10 19",
        "M2 7 Q4.5 4 7 7 T12 7 T17 7 T22 7 M2 12 Q4.5 9 7 12 T12 12 T17 12 T22 12 M2 17 Q4.5 14 7 17 T12 17 T17 17 T22 17",
        "M12 2 C10 6 5 10 5 15 A7 7 0 0 0 19 15 C19 10 14 6 12 2 Z M15.5 15 Q15.5 17 13 18",
        "M12 2 A10 10 0 1 0 12.01 2 M6 13 L7 13 M12 6 V7 M18 13 H17 M12 13 L16 8 M10.5 13 A1.5 1.5 0 1 0 13.5 13 A1.5 1.5 0 1 0 10.5 13"};
    private int dp(int n){return Math.round(n*scale);}
    private LinearLayout group(int axis){
        LinearLayout l=new LinearLayout(getContext());l.setOrientation(axis);l.setGravity(Gravity.CENTER_VERTICAL);return l;
    }
    private TextView text(String s,int size,int font,int color){
        TextView t=new TextView(getContext());t.setText(s);t.setTextSize(size);t.setTypeface(getContext().getResources().getFont(font));
        t.setTextColor(color);t.setSingleLine();t.setIncludeFontPadding(false);return t;
    }
    private View symbol(int i){
        Path path=androidx.core.graphics.PathParser.createPathFromPathData(paths[i]);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.7f);
        p.setColor(0xeaffffff);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
        return new View(getContext()){
            protected void onDraw(Canvas c){c.scale(getWidth()/24f,getHeight()/24f);c.drawPath(path,p);}
        };
    }
    WeatherDetails(Activity a,SharedPreferences prefs,Runnable refresh){
        super(a,android.R.style.Theme_Material_Dialog_NoActionBar);
        setOwnerActivity(a);cache=prefs;request=refresh;scale=a.getResources().getDisplayMetrics().density;
        Window win=getWindow();win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));win.setDimAmount(.41f);
        LinearLayout body=group(1);body.setBackground(new Liquid.Panel());
        body.setPadding(dp(27),dp(20),dp(27),dp(19));
        LinearLayout top=group(0),city=group(1);
        city.addView(text(WeatherPill.city(a),28,R.font.outfit_medium,Color.WHITE));
        conditions=text(WeatherPill.region(a),16,R.font.outfit_regular,0xddeaf3ff);
        city.addView(conditions);top.addView(city,new LinearLayout.LayoutParams(0,-2,1));
        temperature=text("—°C",52,R.font.outfit_light,Color.WHITE);top.addView(temperature);
        body.addView(top,-1,dp(77));
        for(int row=0;row<2;row++){
            LinearLayout strip=group(0);strip.setGravity(Gravity.TOP);
            for(int col=0;col<2;col++){
                int i=row*2+col;
                LinearLayout card=group(1),title=group(0);
                card.setBackground(Liquid.active(a)?new Liquid.Choice():a.getDrawable(R.drawable.settings_choice_bg));
                card.setPadding(dp(18),0,dp(12),0);
                title.addView(symbol(i),dp(20),dp(20));
                TextView name=text(names[i],16,R.font.outfit_regular,0xeaffffff);
                name.setPadding(dp(9),0,0,0);title.addView(name);
                card.addView(title,-1,dp(28));
                values[i]=text("—",27,R.font.outfit_regular,Color.WHITE);card.addView(values[i],-1,dp(37));
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(94),1);
                lp.setMargins(col*dp(6),dp(12),(1-col)*dp(6),0);strip.addView(card,lp);
            }
            body.addView(strip,-1,-2);
        }
        footer=text("",13,R.font.outfit_regular,0xddeaf3ff);footer.setGravity(Gravity.CENTER);
        footer.setPadding(0,dp(16),0,0);body.addView(footer,-1,dp(42));
        setContentView(body);win.setLayout(dp(524),-2);
        setOnKeyListener((dialog,key,event)->{
            if(key!=KeyEvent.KEYCODE_DPAD_CENTER && key!=KeyEvent.KEYCODE_ENTER)return false;
            if(event.getAction()==KeyEvent.ACTION_UP)request.run();
            return true;
        });
        View home=a.findViewById(android.R.id.content);
        android.graphics.drawable.Drawable prior=home.getForeground();
        setOnShowListener(dialog->home.setForeground(new BlueWaves(a)));
        setOnDismissListener(dialog->home.setForeground(prior));
        render(true,false);
    }
    static String description(int n){
        if(n==0)return "Clear";
        if(n==1)return "Mostly clear";
        if(n==2)return "Partly cloudy";
        if(n==3)return "Overcast";
        if(n<50)return "Fog";
        if(n<60)return "Drizzle";
        if(n>=95)return "Thunderstorms";
        if(n>=85||n>=71&&n<=77)return "Snow";
        return n>=80?"Showers":"Rain";
    }
    void render(boolean loading,boolean failed){
        String time="";
        try{
            if(System.currentTimeMillis()-cache.getLong("when",0)>7200000)throw new Exception();
            String cached = cache.getString("details",null);
            JSONObject w=new JSONObject(cached==null ? "{}" : cached);
            temperature.setText(getContext().getString(R.string.celsius, Math.round(w.getDouble("temperature_2m"))));
            conditions.setText(getContext().getString(R.string.setting_pair, WeatherPill.region(getContext()), description(w.getInt("weather_code"))));
            values[0].setText(String.format(Locale.US,"%.1f m/s",w.getDouble("wind_speed_10m")));
            values[1].setText(getContext().getString(R.string.humidity_percent, w.getInt("relative_humidity_2m")));
            values[2].setText(w.isNull("precipitation_probability")?w.getString("precipitation")+" mm":w.getInt("precipitation_probability")+"% chance");
            values[3].setText(getContext().getString(R.string.pressure_mmhg, Math.round(w.getDouble("surface_pressure")*0.75006168)));
            time=w.getString("time").substring(11,16);
        }catch(Exception e){if(!loading)failed=true;}
        String status=loading?"Updating…":failed?(time.isEmpty()?"Unavailable":"Cached "+time):time+" local";
        footer.setText(getContext().getString(R.string.weather_footer, status));
    }
}
