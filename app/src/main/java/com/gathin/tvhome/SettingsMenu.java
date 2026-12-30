package com.gathin.tvhome;

import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import java.util.function.IntConsumer;

final class SettingsMenu {
    private final LauncherSettingsActivity host;
    private PopupWindow window;

    SettingsMenu(LauncherSettingsActivity host) { this.host = host; }

    private int dp(int size) {
        return Math.round(size * host.getResources().getDisplayMetrics().density);
    }

    private GradientDrawable surface(int color, int radius) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(radius));
        return bg;
    }

    void dismiss() { if (window != null) window.dismiss(); }

    void show(View anchor, String[] choices, int current, int previewStart, IntConsumer save) {
        if (window != null || host.isFinishing() || !anchor.isShown() || choices.length == 0) return;
        LinearLayout rows = new LinearLayout(host);
        rows.setOrientation(LinearLayout.VERTICAL);
        rows.setPadding(dp(6),dp(6),dp(6),dp(6));
        ScrollView scroll = new ScrollView(host);
        scroll.addView(rows,-1,-2);
        scroll.setBackground(new LayerDrawable(new Drawable[]{surface(0xf0122035,20),new Liquid.Panel()}));
        int height = Math.min(dp(12+choices.length*46),anchor.getRootView().getHeight()-dp(48));
        int width = Math.min(anchor.getWidth(),dp(380));
        PopupWindow popup = new PopupWindow(scroll,width,height,true);
        window = popup;
        popup.setBackgroundDrawable(new ColorDrawable(0));
        popup.setElevation(dp(14));
        popup.setOutsideTouchable(true);
        popup.setOnDismissListener(()->{ window = null; anchor.requestFocus(); });
        for(int i=0;i<choices.length;i++){
            int index=i;
            TextView item=new TextView(host);
            item.setText(choices[i]);
            item.setTextColor(0xffffffff);
            item.setTextSize(15);
            item.setTypeface(host.getResources().getFont(R.font.outfit_medium));
            item.setGravity(Gravity.CENTER_VERTICAL);
            item.setPaddingRelative(dp(12),0,dp(12),0);
            item.setMaxLines(2);
            item.setEllipsize(android.text.TextUtils.TruncateAt.END);
            item.setFocusable(true);
            StateListDrawable bg=new StateListDrawable();
            bg.addState(new int[]{android.R.attr.state_focused},surface(0xff1379eb,13));
            bg.addState(new int[]{},surface(i==current?0x30ffffff:0,13));
            item.setBackground(bg);
            Drawable preview=null;
            int k=i-previewStart;
            if(previewStart>=0 && k>=0 && k<BlueWaves.NAMES.length){
                preview=new BitmapDrawable(host.getResources(),new BlueWaves(k).preview());
                preview.setBounds(0,0,dp(48),dp(27));
            }
            Drawable check=i==current?host.getDrawable(R.drawable.settings_check):null;
            if(check!=null)check.setBounds(0,0,dp(20),dp(20));
            item.setCompoundDrawablesRelative(preview,null,check,null);
            item.setCompoundDrawablePadding(dp(10));
            item.setOnClickListener(v->{popup.dismiss();save.accept(index);});
            rows.addView(item,-1,dp(46));
        }
        int[] pos=new int[2];
        anchor.getLocationInWindow(pos);
        int y=Math.max(dp(24),Math.min(pos[1],anchor.getRootView().getHeight()-height-dp(24)));
        popup.showAtLocation(anchor,Gravity.TOP|Gravity.START,pos[0]+anchor.getWidth()-width,y);
        rows.getChildAt(current>=0 && current<choices.length?current:0).requestFocus();
    }
}
