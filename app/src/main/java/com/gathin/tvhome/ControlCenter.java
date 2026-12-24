package com.gathin.tvhome;

import android.graphics.*;
import android.graphics.drawable.*;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;

/** A remote-friendly quick panel. Only the panel scrolls on short displays. */
final class ControlCenter extends LinearLayout {
    static final String SLIDERS="M4 7 H10 M14 7 H20 M4 17 H13 M17 17 H20 M9 4 A3 3 0 1 0 9 10 A3 3 0 1 0 9 4 M15 14 A3 3 0 1 0 15 20 A3 3 0 1 0 15 14";
    static final String WIFI="M2 9 Q12 0 22 9 M5 12 Q12 6 19 12 M8 15 Q12 12 16 15 M11.5 18 H12.5";
    static final String BT="M6 6 L18 16 L12 21 V3 L18 8 L6 18";
    static final String APPS="M4 4 H10 V10 H4 Z M14 4 H20 V10 H14 Z M4 14 H10 V20 H4 Z M14 14 H20 V20 H14 Z";
    static final String OUTPUT="M3 9 H7 L12 5 V19 L7 15 H3 Z M16 9 Q19 12 16 15 M19 6 Q25 12 19 18";
    static final String INPUT="M3 6 H21 V14 L17 19 H7 L3 14 Z M7 10 H17 M9 10 V13 M12 10 V13 M15 10 V13";
    static final String DOCK="M2 6 H22 V18 H2 Z M7 11 V14 M12 11 V14 M17 11 V14";
    static final String ORDER="M3 8 H20 L16 4 M21 16 H4 L8 20";
    static final String MOON="M20 15 A9 9 0 0 1 9 3 A9 9 0 1 0 20 15 Z";
    static final String POWER="M12 3 V12 M7 6 A8 8 0 1 0 17 6";
    static final String HOME="M2 11 L12 3 L22 11 M5 9 V21 H10 V14 H14 V21 H19 V9";
    private final MainActivity host;
    private final NowPlaying media;
    private final float density;
    private final boolean motion;
    private final LinearLayout body,header;
    private TextView title,artist;
    private ImageView cover,play;
    private View first;
    private PopupWindow popup;
    private Bitmap art;
    private int playIcon;

    int dp(int n){return Math.round(n*density);}
    private LayoutParams cell(int height){return new LayoutParams(0,dp(height),1);}
    private GradientDrawable box(int color,int radius){
        GradientDrawable bg=new GradientDrawable();
        bg.setColor(color); bg.setCornerRadius(dp(radius)); return bg;
    }
    private LinearLayout line(){
        LinearLayout row=new LinearLayout(host);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }
    TextView text(CharSequence value,int size){
        TextView t=new TextView(host);
        t.setText(value);t.setTextColor(Color.WHITE);t.setTextSize(size);
        t.setTypeface(getResources().getFont(R.font.outfit_medium));
        t.setSingleLine();t.setEllipsize(TextUtils.TruncateAt.END);
        t.setGravity(Gravity.CENTER_VERTICAL);
        return t;
    }
    ControlCenter(MainActivity host,NowPlaying media,boolean motion){
        super(host);
        this.host=host;this.media=media;this.motion=motion;
        density=getResources().getDisplayMetrics().density;
        setOrientation(VERTICAL);
        setBackground(new LayerDrawable(new Drawable[]{box(Liquid.tone(0xf3091122),24),new Liquid.Panel()}));
        setPadding(dp(18),dp(14),dp(18),dp(16));
        header=line();
        header.addView(text("Control Center",23),cell(42));
        TextClock clock=new TextClock(host);
        clock.setTextSize(15);clock.setTextColor(0xe5ffffff);
        clock.setTypeface(getResources().getFont(R.font.outfit_medium));
        header.addView(clock);
        addView(header,-1,dp(45));
        ScrollView scroll=new ScrollView(host);
        scroll.setFocusable(false);scroll.setVerticalScrollBarEnabled(false);
        body=new LinearLayout(host);body.setOrientation(VERTICAL);
        scroll.addView(body,-1,-2);addView(scroll,-1,-2);
    }
    void attach(PopupWindow p){popup=p;}
    void button(View v,Runnable action,boolean close,int radius){
        StateListDrawable bg=new StateListDrawable();
        GradientDrawable selected=box(0xfff6f9ff,radius);
        selected.setStroke(dp(1),Color.WHITE);
        bg.addState(new int[]{android.R.attr.state_focused},selected);
        GradientDrawable idle=box(0x20ffffff,radius);
        idle.setStroke(dp(1),0x1dffffff);
        bg.addState(new int[0],idle);
        v.setBackground(bg);
        v.setFocusable(true);
        v.setOnClickListener(x->{
            if(close)popup.dismiss();
            action.run();
        });
        v.setOnFocusChangeListener((x,focused)->{
            if(x instanceof TextView)((TextView)x).setTextColor(focused?0xff122038:Color.WHITE);
            if(x instanceof ImageView)((ImageView)x).setColorFilter(focused?0xff122038:Color.WHITE);
            if(motion){
                float scale=focused?1.035f:1;
                x.animate().scaleX(scale).scaleY(scale).setDuration(125).setInterpolator(Motion.GLIDE).start();
            }
        });
    }
    void power(Runnable action){
        TextView t=text("",15);
        t.setContentDescription(host.getString(R.string.power_menu));
        t.setCompoundDrawables(SettingsSidebar.badge(host,dp(27),0xfffa535c,POWER),null,null,null);
        button(t,action,true,19);
        t.setPadding(dp(5),0,dp(5),0);
        LayoutParams lp=new LayoutParams(dp(37),dp(37));lp.setMarginStart(dp(14));header.addView(t,lp);
    }
    private void append(View row,int height){
        LayoutParams lp=new LayoutParams(-1,dp(height));lp.topMargin=dp(8);
        body.addView(row,lp);
    }
    private LinearLayout pending;
    void tile(CharSequence label,String path,int color,Runnable action){
        if(pending==null){
            pending=line();pending.setClipChildren(false);
            append(pending,54);
        }else pending.addView(new View(host),dp(8),1);
        TextView t=text(label,14);
        t.setContentDescription(label);
        Drawable icon=path==null?host.getDrawable(R.mipmap.astra_icon):SettingsSidebar.badge(host,dp(29),color,path);
        icon.setBounds(0,0,dp(29),dp(29));
        t.setCompoundDrawablesRelative(icon,null,null,null);t.setCompoundDrawablePadding(dp(9));
        button(t,action,!BT.equals(path)&&!WIFI.equals(path)&&!OUTPUT.equals(path),17);
        if(BT.equals(path))bluetoothTile=t;
        if(WIFI.equals(path))wifiTile=t;
        if(OUTPUT.equals(path))outputTile=t;
        t.setPaddingRelative(dp(11),0,dp(6),0);
        pending.addView(t,cell(50));
        if(first==null)first=t;
        if(pending.getChildCount()==3)pending=null;
    }
    void full(CharSequence label,String path,int color,Runnable action){
        pending=null;tile(label,path,color,action);pending=null;
    }
    private BluetoothPane devices;
    private View bluetoothTile;
    boolean inBluetooth(){return devices!=null;}
    private TextView wifiTile,outputTile;
    private LinearLayout detailRows;
    private Runnable showNetworks;
    private boolean joining;
    boolean inDetail(){return detailRows!=null;}
    void focusWifi(){wifiTile.requestFocus();}
    private boolean audioPage;
    boolean inAudio(){return audioPage;}
    void focusOutput(){if(outputTile!=null)outputTile.requestFocus();}
    LinearLayout networkPage(boolean join){return detailPage(join,false);}
    LinearLayout outputPage(){return detailPage(false,true);}
    private LinearLayout detailPage(boolean join,boolean audio){
        audioPage=audio;
        removeCallbacks(sync);
        if(detailRows!=null)body.removeView(detailRows);
        joining=join;
        ((TextView)header.getChildAt(0)).setText(audio?"Audio output":join?"Join network":"Wi-Fi");
        for(int i=0;i<body.getChildCount();i++)body.getChildAt(i).setVisibility(GONE);
        detailRows=new LinearLayout(host);
        detailRows.setOrientation(VERTICAL);
        body.addView(detailRows,-1,-2);
        TextView back=text("‹  "+(join?"Wi-Fi":"Control Center"),15);
        button(back,this::detailBack,false,14);
        back.setPaddingRelative(dp(14),0,0,0);
        detailRows.addView(back,-1,dp(42));
        ((ScrollView)body.getParent()).scrollTo(0,0);
        return detailRows;
    }
    void detailBack(){
        if(joining){showNetworks.run();return;}
        body.removeView(detailRows);
        detailRows=null;
        ((TextView)header.getChildAt(0)).setText("Control Center");
        for(int i=0;i<body.getChildCount();i++)body.getChildAt(i).setVisibility(VISIBLE);
        if(audioPage)focusOutput();else focusWifi();
        audioPage=false;
        post(sync);
    }
    void leaveDetail(){detailRows=null;popup.dismiss();}
    void wifi(Runnable detailRows,Runnable settings){
        showNetworks=detailRows;
        tile("Wi-Fi",WIFI,0xff208aff,detailRows);
        wifiTile.setSingleLine(false);
        wifiTile.setMaxLines(2);
        wifiTile.setOnLongClickListener(v->{popup.dismiss();settings.run();return true;});
    }
    void networkStatus(String status,int color){
        String label = "Wi-Fi".equals(status) ? status : "Wi-Fi\n" + status.replace('\n',' ');
        wifiTile.setText(label);
        wifiTile.setContentDescription(label);
        Drawable icon=SettingsSidebar.badge(host,dp(29),color,WIFI);
        icon.setBounds(0,0,dp(29),dp(29));
        wifiTile.setCompoundDrawablesRelative(icon,null,null,null);
    }
    void bluetooth(){tile("Bluetooth",BT,0xff427dfa,this::openBluetooth);}
    void openBluetooth(){
        if(devices!=null)return;
        removeCallbacks(sync);
        ((TextView)header.getChildAt(0)).setText("Bluetooth");
        for(int i=0;i<body.getChildCount();i++)body.getChildAt(i).setVisibility(GONE);
        devices=new BluetoothPane(host,this,this::closeBluetooth);
        body.addView(devices,-1,-2);
        devices.display();
        ((ScrollView)body.getParent()).scrollTo(0,0);
    }
    private void closeBluetooth(){
        devices.stop();
        body.removeView(devices);
        devices=null;
        ((TextView)header.getChildAt(0)).setText("Control Center");
        for(int i=0;i<body.getChildCount();i++)body.getChildAt(i).setVisibility(VISIBLE);
        bluetoothTile.requestFocus();
        post(sync);
    }
    void player(){
        pending=null;
        LinearLayout row=line();
        row.setBackground(box(0x46040c1b,18));row.setPadding(dp(10),0,dp(10),0);
        cover=new ImageView(host);cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        cover.setBackground(box(0x30ffffff,11));cover.setClipToOutline(true);
        row.addView(cover,dp(49),dp(49));
        LinearLayout info=new LinearLayout(host);info.setOrientation(VERTICAL);
        info.setPadding(dp(10),0,dp(4),0);
        info.addView(title=text("",15));info.addView(artist=text("",13));
        artist.setTextColor(0xbfffffff);row.addView(info,new LayoutParams(0,-2,1));
        String[] names={"Previous","Play","Next"};
        for(int i=0;i<3;i++){
            int index=i;
            ImageView b=new ImageView(host);b.setContentDescription(names[i]);
            b.setColorFilter(Color.WHITE);
            if(i==1)play=b;
            else b.setImageResource(i==0?android.R.drawable.ic_media_previous:android.R.drawable.ic_media_next);
            button(b,()->media.transport(index),false,21);
            b.setPadding(dp(8),dp(8),dp(8),dp(8));
            LayoutParams lp=new LayoutParams(dp(38),dp(38));lp.setMarginStart(dp(5));row.addView(b,lp);
        }
        append(row,72);
    }
    private final Runnable sync=new Runnable(){
        public void run(){
            if(!isAttachedToWindow())return;
            if(!TextUtils.equals(title.getText(),media.title))title.setText(media.title);
            if(!TextUtils.equals(artist.getText(),media.artist))artist.setText(media.artist);
            if(art!=media.cover||cover.getDrawable()==null){
                art=media.cover;
                if(art==null)cover.setImageResource(R.mipmap.astra_icon);
                else cover.setImageBitmap(art);
            }
            int icon=media.playing?android.R.drawable.ic_media_pause:android.R.drawable.ic_media_play;
            if(playIcon!=icon){
                playIcon=icon;play.setImageResource(icon);
                play.setContentDescription(media.playing?"Pause":"Play");
            }
            postDelayed(this,600);
        }
    };
    void show(View root,boolean rtl,boolean animate,boolean reduced){
        popup.showAtLocation(root,Gravity.NO_GRAVITY,0,0);
        first.requestFocus();
        post(sync);
        if(animate){
            setAlpha(0);
            if(!reduced)setTranslationX(dp(rtl?-30:30));
            animate().alpha(1).translationX(0).setDuration(reduced?Motion.REDUCED_MS:190)
                    .setInterpolator(Motion.GLIDE).start();
        }
    }
    @Override protected void onDetachedFromWindow(){removeCallbacks(sync);super.onDetachedFromWindow();}
    @Override protected void onMeasure(int w,int h){
        int max=Math.min(getResources().getDisplayMetrics().heightPixels-dp(56),MeasureSpec.getSize(h));
        super.onMeasure(w,MeasureSpec.makeMeasureSpec(max,MeasureSpec.AT_MOST));
    }
}
