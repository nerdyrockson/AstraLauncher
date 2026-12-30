package com.gathin.tvhome;

import android.app.Activity;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import androidx.core.graphics.PathParser;

final class SettingsSidebar {
    private static final String[] NAMES={"Appearance","Personalization","Dock & Apps","Widgets","Effects","System"};
    private static final int[] PAGES={R.id.appearancePage,R.id.personalPage,R.id.dockPage,R.id.widgetsPage,R.id.effectsPage,R.id.systemPage};
    private static final int[] COLORS={0xffad6bfa,0xff338efe,0xffff8c39,0xff25b8a4,0xffef548c,0xff818da3};
    private static final String[] MARKS={
        "M12 3 A9 9 0 1 0 12 21 A9 9 0 1 0 12 3 M12 3 V21 M15 6 V18 M18 8 V16",
        "M12 4 A3.5 3.5 0 1 0 12 11 A3.5 3.5 0 1 0 12 4 M5 20 Q5 14 12 14 Q19 14 19 20 Z",
        "M3 6 H21 V18 H3 Z M7 11 V14 M12 11 V14 M17 11 V14",
        "M4 4 H10 V10 H4 Z M14 4 H20 V10 H14 Z M4 14 H10 V20 H4 Z M14 14 H20 V20 H14 Z",
        "M10 5 Q10 13 3 14 Q10 14 10 21 Q11 14 17 14 Q10 13 10 5 Z M18 3 V9 M15 6 H21",
        "M3 6 H8 M12 6 H21 M3 12 H13 M17 12 H21 M3 18 H6 M10 18 H21 M10 4 A2 2 0 1 0 10 8 A2 2 0 1 0 10 4 M15 10 A2 2 0 1 0 15 14 A2 2 0 1 0 15 10 M8 16 A2 2 0 1 0 8 20 A2 2 0 1 0 8 16"};
    final Activity host;
    final LinearLayout rail;
    final ScrollView scroll;
    final TextView[] tabs=new TextView[PAGES.length];
    final float density;
    int page=-1;
    int dp(float n){return Math.round(n*density);}
    GradientDrawable box(int color,float radius){
        GradientDrawable bg=new GradientDrawable();bg.setColor(color);bg.setCornerRadius(dp(radius));return bg;
    }
    Drawable badge(int n){
        return badge(host,dp(26),COLORS[n],MARKS[n]);
    }
    static Drawable badge(Activity host,int size,int color,String path){
        return badge(host,size,color,path,6);
    }
    static Drawable badge(Activity host,int size,int color,String path,int radius){
        return new Glyph(size,color,path,radius);
    }

    /** Keep paths in the 24-unit design space until the view has its final bounds. */
    private static final class Glyph extends Drawable {
        private final Path path;
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint background = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int size, radius;
        private final boolean badge;

        Glyph(int size, int color, String data, int radius) {
            this.size = size;
            this.radius = radius;
            badge = color != 0;
            path = PathParser.createPathFromPathData(data);
            if (badge) {
                int bottom = Color.rgb(Color.red(color)*3/4, Color.green(color)*3/4, Color.blue(color)*3/4);
                background.setShader(new LinearGradient(0,0,0,24,color,bottom,Shader.TileMode.CLAMP));
            }
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setColor(Color.WHITE);
            stroke.setStrokeWidth(1.85f);
            stroke.setStrokeCap(Paint.Cap.ROUND);
            stroke.setStrokeJoin(Paint.Join.ROUND);
            setBounds(0,0,size,size);
        }

        @Override public int getIntrinsicWidth(){return size;}
        @Override public int getIntrinsicHeight(){return size;}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
        @Override public void setAlpha(int alpha){
            stroke.setAlpha(alpha);
            background.setAlpha(alpha);
            invalidateSelf();
        }
        @Override public void setTint(int color){
            if (stroke.getColor()!=color) { stroke.setColor(color); invalidateSelf(); }
        }
        @Override public void setColorFilter(ColorFilter filter){
            stroke.setColorFilter(filter);
            invalidateSelf();
        }
        @Override public void draw(Canvas canvas){
            Rect bounds = getBounds();
            float scale = Math.min(bounds.width(),bounds.height()) / 24f;
            int save = canvas.save();
            canvas.translate(bounds.exactCenterX()-12*scale,bounds.exactCenterY()-12*scale);
            canvas.scale(scale,scale);
            if (badge) canvas.drawRoundRect(0,0,24,24,radius,radius,background);
            canvas.scale(.83f,.83f,12,12);
            canvas.drawPath(path,stroke);
            canvas.restoreToCount(save);
        }
    }
    TextView text(String title,int size){
        TextView v=new TextView(host);v.setText(title);v.setTextSize(size);v.setTextColor(Color.WHITE);
        v.setTypeface(host.getResources().getFont(R.font.outfit_medium));v.setGravity(Gravity.CENTER_VERTICAL);
        v.setPadding(dp(11),0,dp(8),0);return v;
    }
    SettingsSidebar(Activity a,int initial){
        host=a;density=a.getResources().getDisplayMetrics().density;
        rail=a.findViewById(R.id.sideRail);scroll=a.findViewById(R.id.paneScroll);
        GradientDrawable tint=box(0x4308172d,0);
        float r=dp(24);tint.setCornerRadii(new float[]{r,r,0,0,0,0,r,r});
        rail.setBackground(tint);
        TextView brand=text("Astra Launcher",19);
        Drawable icon=a.getDrawable(R.mipmap.astra_icon);icon.setBounds(0,0,dp(34),dp(34));
        brand.setCompoundDrawables(icon,null,null,null);brand.setCompoundDrawablePadding(dp(11));
        rail.addView(brand,-1,dp(45));
        TextView title=text("SETTINGS",12);title.setLetterSpacing(.15f);title.setTextColor(0xbeffffff);
        rail.addView(title,-1,dp(48));
        for(int i=0;i<tabs.length;i++){
            int index=i;
            TextView v=tabs[i]=text(NAMES[i],16);v.setFocusable(true);
            v.setCompoundDrawables(badge(i),null,null,null);v.setCompoundDrawablePadding(dp(11));
            StateListDrawable bg=new StateListDrawable();
            bg.addState(new int[]{android.R.attr.state_focused},box(0xff1379eb,11));
            bg.addState(new int[]{android.R.attr.state_selected},box(0x35ffffff,11));
            v.setBackground(bg);
            v.setOnFocusChangeListener((view,focus)->{if(focus)select(index);});
            v.setOnClickListener(view->{select(index);enter();});
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(46));lp.bottomMargin=dp(5);rail.addView(v,lp);
        }
        TextView hint=text("OK   Open     /     Back   Close",12);hint.setTextColor(0xcaffffff);
        rail.addView(new View(host),new LinearLayout.LayoutParams(-1,0,1));rail.addView(hint,-1,dp(28));
        select(initial);tabs[initial].requestFocus();
    }
    void select(int n){
        if(n==page)return;
        page=n;
        for(int i=0;i<tabs.length;i++){
            tabs[i].setSelected(i==n);
            host.findViewById(PAGES[i]).setVisibility(i==n?View.VISIBLE:View.GONE);
        }
        ((TextView)host.findViewById(R.id.paneTitle)).setText(NAMES[n]);
        scroll.scrollTo(0,0);
    }
    void enter(){
        View pane=host.findViewById(PAGES[page]);
        for(View v:pane.getFocusables(View.FOCUS_FORWARD))if(v.isEnabled() && v.requestFocus())return;
    }
    boolean key(KeyEvent event){
        if(event.getAction()!=KeyEvent.ACTION_DOWN)return false;
        int k=event.getKeyCode();
        boolean rtl=rail.getLayoutDirection()==View.LAYOUT_DIRECTION_RTL;
        if(rail.hasFocus()){
            if(k==(rtl?21:22)){enter();return true;}
            if(k==19 || k==20){
                tabs[Math.max(0,Math.min(tabs.length-1,page+(k==19?-1:1)))].requestFocus();return true;
            }
        }else if(k==(rtl?22:21)){
            View v=host.getCurrentFocus();
            if(v!=null && v.getParent() instanceof LinearLayout line && line.getOrientation()==LinearLayout.HORIZONTAL){
                if(line.indexOfChild(v)>0)return false;
            }
            tabs[page].requestFocus();return true;
        }
        return false;
    }
}
