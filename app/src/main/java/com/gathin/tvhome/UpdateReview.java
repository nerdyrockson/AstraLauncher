package com.gathin.tvhome;

import android.app.AlertDialog;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.Locale;

final class UpdateReview {
    private final LauncherSettingsActivity host;
    private final DisplayMetrics metrics;

    UpdateReview(LauncherSettingsActivity host){
        this.host=host;
        metrics=host.getResources().getDisplayMetrics();
    }
    private int dp(int value){return Math.round(value*metrics.density);}
    private TextView text(String value,int size,int color,boolean bold){
        TextView t=new TextView(host);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTypeface(host.getResources().getFont(bold?R.font.outfit_medium:R.font.outfit_regular));
        return t;
    }
    void show(LauncherUpdater.Release release,String installed,String status,String hint,Runnable download){
        LinearLayout body=new LinearLayout(host);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(24),dp(20),dp(24),0);
        LinearLayout header=new LinearLayout(host);
        header.setGravity(Gravity.CENTER_VERTICAL);
        ImageView icon=new ImageView(host);
        icon.setImageResource(R.mipmap.astra_icon);
        header.addView(icon,dp(54),dp(54));
        LinearLayout info=new LinearLayout(host);
        info.setPaddingRelative(dp(12),0,0,0);
        info.setOrientation(LinearLayout.VERTICAL);
        info.addView(text("Astra Launcher  v"+release.version,21,0xffffffff,true));
        String subtitle="Installed v"+installed+"   ·   GitHub";
        if(release.ready())subtitle+=String.format(Locale.ROOT,"   ·   %.1f MB",release.size/1000000f);
        info.addView(text(subtitle,13,0xffc7d6e8,false));
        header.addView(info,new LinearLayout.LayoutParams(0,-2,1));
        TextView badge=text(status,13,0xffaff2ff,true);
        badge.setPadding(dp(13),dp(8),dp(13),dp(8));
        badge.setBackground(new Liquid.Pill());
        header.addView(badge);
        body.addView(header,-1,-2);
        LinearLayout section=new LinearLayout(host);
        section.setGravity(Gravity.CENTER_VERTICAL);
        section.addView(text("What’s new",18,0xffffffff,true),new LinearLayout.LayoutParams(0,-2,1));
        TextView guide=text("↑ ↓  Scroll",13,0xffb5cbe4,false);
        section.addView(guide);
        body.addView(section,-1,dp(43));
        ScrollView scroll=new ScrollView(host);
        scroll.setFocusable(false);
        scroll.setScrollbarFadingEnabled(false);
        GradientDrawable surface=new GradientDrawable();
        surface.setCornerRadius(dp(16));
        surface.setColor(0x60061327);
        surface.setStroke(1,0x45ffffff);
        scroll.setBackground(surface);
        TextView copy=text(release.notes,15,0xfff3f7ff,false);
        SpannableString notes=new SpannableString(release.notes);
        int start=0;
        for(String paragraph:release.notes.split("\n\n")){
            int end=paragraph.indexOf(" — ");
            if(end<0 && paragraph.startsWith("Updating from "))end=paragraph.length();
            if(end>0 && end<=80){
                notes.setSpan(new ForegroundColorSpan(0xffa4edff),start,start+end,0);
                notes.setSpan(new StyleSpan(android.graphics.Typeface.BOLD),start,start+end,0);
            }
            start+=paragraph.length()+2;
        }
        copy.setText(notes);
        scroll.setPadding(dp(16),dp(12),dp(18),dp(12));
        scroll.setClipToPadding(true);
        copy.setLineSpacing(dp(2),1);
        scroll.addView(copy,-1,-2);
        body.addView(scroll,-1,Math.min(dp(200),Math.max(dp(78),metrics.heightPixels-dp(290))));
        if(!hint.isEmpty()){
            TextView detail=text(hint,13,0xffd5e7ff,false);
            detail.setPadding(0,dp(10),0,0);
            body.addView(detail);
        }
        AlertDialog.Builder builder=new AlertDialog.Builder(host,R.style.GlassDialog).setView(body);
        if(download==null)builder.setPositiveButton("Close",null);
        else builder.setNegativeButton("Later",null).setPositiveButton("Download",(d,w)->download.run());
        AlertDialog dialog=builder.create();
        dialog.setOnKeyListener((d,key,event)->{
            if(key!=KeyEvent.KEYCODE_DPAD_UP && key!=KeyEvent.KEYCODE_DPAD_DOWN)return false;
            if(event.getAction()==KeyEvent.ACTION_DOWN){
                int step=Math.max(dp(30),scroll.getHeight()*2/3);
                scroll.smoothScrollBy(0,key==KeyEvent.KEYCODE_DPAD_DOWN?step:-step);
            }
            return true;
        });
        GradientDrawable backing=new GradientDrawable();
        backing.setCornerRadius(dp(23));
        backing.setColor(0xe6091428);
        dialog.getWindow().setBackgroundDrawable(new LayerDrawable(new Drawable[]{backing,new Liquid.Panel()}));
        host.showGlass(dialog);
        dialog.getWindow().setLayout(Math.min(dp(620),metrics.widthPixels-dp(40)),-2);
        dialog.getButton(download==null?AlertDialog.BUTTON_POSITIVE:AlertDialog.BUTTON_NEGATIVE).requestFocus();
        scroll.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->
                guide.setVisibility(copy.getHeight()+v.getPaddingTop()+v.getPaddingBottom()>b-t?View.VISIBLE:View.INVISIBLE));
    }
}
