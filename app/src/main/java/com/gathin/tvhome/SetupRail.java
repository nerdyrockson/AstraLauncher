package com.gathin.tvhome;

import android.graphics.Color;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import java.util.function.IntConsumer;

/** Step navigation stays separate from the form, so browsing never saves a setting. */
final class SetupRail {
    private static final String[] LABELS={"Greeting","Weather","Wallpaper","Glass style","Icon pack","Permissions","Default Home"};
    private static final int[] COLORS={0xff318fff,0xff38bfff,0xff3ac985,0xffa777ff,0xffff9950,0xff70849f,0xfff55887};
    private static final String[] ICONS={
        "M12 3 A4 4 0 1 0 12 11 A4 4 0 1 0 12 3 M4 21 Q4 14 12 14 Q20 14 20 21 Z",
        "M6 19 A4 4 0 0 1 6 11 A6 6 0 0 1 18 11 A4 4 0 0 1 18 19 Z",
        "M3 5 H21 V19 H3 Z M3 16 L9 10 L14 15 L17 12 L21 16 M16 8 H17",
        "M12 3 A9 9 0 1 0 12 21 A9 9 0 1 0 12 3 M12 3 V21 M16 7 V17",
        "M4 4 H10 V10 H4 Z M14 4 H20 V10 H14 Z M4 14 H10 V20 H4 Z M14 14 H20 V20 H14 Z",
        "M12 2 L20 5 V11 Q20 18 12 22 Q4 18 4 11 V5 Z M8 12 L11 15 L16 9",
        "M2 11 L12 3 L22 11 M5 9 V21 H10 V14 H14 V21 H19 V9"};
    private final LauncherSettingsActivity host;
    private final TextView[] tabs=new TextView[LABELS.length];
    private final LinearLayout rail;
    private final View action;
    private int current=-1;

    private int dp(int n){return Math.round(n*host.getResources().getDisplayMetrics().density);}
    private GradientDrawable box(int color){
        GradientDrawable bg=new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(11));
        return bg;
    }
    private TextView label(String name,int size){
        TextView t=new TextView(host);
        t.setText(name);
        t.setTextSize(size);
        t.setTextColor(Color.WHITE);
        t.setTypeface(host.getResources().getFont(R.font.outfit_medium));
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPaddingRelative(dp(11),0,dp(9),0);
        t.setCompoundDrawablePadding(dp(11));
        return t;
    }
    SetupRail(LauncherSettingsActivity host,IntConsumer select){
        this.host=host;
        rail=host.findViewById(R.id.setupRail);
        action=host.findViewById(R.id.stepAction);
        GradientDrawable tint=box(0x4308172d);
        float r=dp(24);
        tint.setCornerRadii(new float[]{r,r,0,0,0,0,r,r});
        rail.setBackground(tint);
        TextView title=label("Astra Launcher",19);
        Drawable logo=host.getDrawable(R.mipmap.astra_icon);
        logo.setBounds(0,0,dp(34),dp(34));
        title.setCompoundDrawablesRelative(logo,null,null,null);
        rail.addView(title,-1,dp(45));
        TextView caption=label("SETUP",12);
        caption.setLetterSpacing(.15f);
        caption.setTextColor(0xbeffffff);
        rail.addView(caption,-1,dp(48));
        for(int i=0;i<tabs.length;i++){
            int index=i;
            TextView t=tabs[i]=label(LABELS[i],16);
            t.setCompoundDrawablesRelative(SettingsSidebar.badge(host,dp(26),COLORS[i],ICONS[i]),null,null,null);
            StateListDrawable bg=new StateListDrawable();
            bg.addState(new int[]{android.R.attr.state_focused},box(0xff1379eb));
            bg.addState(new int[]{android.R.attr.state_selected},box(0x35ffffff));
            t.setBackground(bg);
            t.setFocusable(true);
            t.setOnFocusChangeListener((v,focused)->{if(focused && current!=index)select.accept(index);});
            t.setOnClickListener(v->{select.accept(index);action.requestFocus();});
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,0,1);
            lp.bottomMargin=dp(4);
            rail.addView(t,lp);
        }
        StateListDrawable next=new StateListDrawable();
        GradientDrawable focused=box(0xff0871df);
        focused.setStroke(dp(2),Color.WHITE);
        next.addState(new int[]{android.R.attr.state_focused},focused);
        next.addState(new int[]{},box(0xff1266ca));
        host.findViewById(R.id.stepNext).setBackground(next);
    }

    void update(int step){
        if(step==current)return;
        current=step;
        for(int i=0;i<tabs.length;i++)tabs[i].setSelected(i==step);
        LinearLayout progress = host.findViewById(R.id.setupProgress);
        if (progress.getChildCount() == 0) {
            for (int i=0; i<tabs.length; i++) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,-1,1);
                if (i>0) lp.setMarginStart(dp(5));
                progress.addView(new View(host), lp);
            }
        }
        for (int i=0; i<tabs.length; i++)
            progress.getChildAt(i).setBackground(box(i==step ? Color.WHITE : i<step ? 0xff54acff : 0x35ffffff));
        TextView section = host.findViewById(R.id.setupSection);
        section.setText(step<2 ? "Personalization" : step<5 ? "Appearance" : "System");
        ImageView logo=host.findViewById(R.id.stepLogo);
        logo.setImageDrawable(step==0?host.getDrawable(R.mipmap.astra_icon):
                SettingsSidebar.badge(host,dp(60),COLORS[step],ICONS[step]));
    }

    boolean key(KeyEvent event){
        if(event.getAction()!=KeyEvent.ACTION_DOWN)return false;
        int code=event.getKeyCode();
        boolean rtl=rail.getLayoutDirection()==View.LAYOUT_DIRECTION_RTL;
        if(rail.hasFocus()){
            if(code==(rtl?21:22))return action.requestFocus();
            if(code==19 || code==20){
                tabs[Math.max(0,Math.min(tabs.length-1,current+(code==19?-1:1)))].requestFocus();
                return true;
            }
        }else if(code==(rtl?22:21) && !host.findViewById(R.id.stepNext).isFocused()){
            return tabs[current].requestFocus();
        }
        return false;
    }
}
