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
    private final HomeScreenActivity host;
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
    ControlCenter(HomeScreenActivity host,NowPlaying media,boolean motion){
        super(host);
        this.host=host;this.media=media;this.motion=motion;
        density=getResources().getDisplayMetrics().density;
        setOrientation(VERTICAL);
        setElevation(dp(18));
        setPadding(dp(16),dp(10),dp(16),dp(16));
        header=line();header.setPadding(dp(7),0,dp(4),0);
        header.addView(text("Control Center",22),cell(42));
        TextClock clock=new TextClock(host);
        clock.setTextSize(15);clock.setTextColor(0xe5ffffff);
        clock.setTypeface(getResources().getFont(R.font.outfit_medium));
        header.addView(clock);
        addView(header,-1,dp(45));
        ScrollView scroll=new ScrollView(host);
        scroll.setClipChildren(false);scroll.setFocusable(false);scroll.setVerticalScrollBarEnabled(false);
        body=new LinearLayout(host);body.setOrientation(VERTICAL);body.setClipChildren(false);
        scroll.addView(body,-1,-2);addView(scroll,-1,-2);
    }
    // A small, filtered backdrop stays fixed behind the controls while the user navigates.
    private void backdrop(View root,boolean rtl){
        int w=root.getWidth(),h=root.getHeight();
        if(w<=0||h<=0)return;
        Bitmap small=Bitmap.createBitmap(96,54,Bitmap.Config.ARGB_8888);
        Canvas sample=new Canvas(small);
        sample.scale(96f/w,54f/h);
        try{root.draw(sample);}catch(IllegalArgumentException unsupported){small.eraseColor(Liquid.tone(0xff263656));}
        Bitmap blur=Bitmap.createScaledBitmap(small,36,21,true);
        BitmapShader shader=new BitmapShader(blur,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);
        Matrix matrix=new Matrix();
        FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)getLayoutParams();
        matrix.setScale(w/36f,h/21f);
        matrix.postTranslate(rtl?-lp.leftMargin:lp.width+lp.rightMargin-w,-lp.topMargin);
        shader.setLocalMatrix(matrix);
        setBackground(new FrostedPane(shader,dp(32),density));
    }
    private static final class FrostedPane extends Drawable {
        private final Paint glass=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        private final Paint tint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint rim=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float radius,unit;
        FrostedPane(Shader sample,float radius,float unit){
            this.radius=radius;this.unit=unit;
            glass.setShader(sample);
            rim.setStyle(Paint.Style.STROKE);
        }
        @Override protected void onBoundsChange(Rect b){
            if(b.isEmpty())return;
            tint.setShader(new LinearGradient(0,0,0,b.height(),
                    Liquid.clear?new int[]{0x61657886,0x73212a38,0x8c101729,0x5d657682}:Liquid.palette(0x9f4b5970,0xa820293d,0xc4111c30,0x97374764),
                    new float[]{0,.12f,.78f,1},Shader.TileMode.CLAMP));
            rim.setShader(new LinearGradient(0,0,b.width(),b.height(),
                    new int[]{0xfaffffff,0x36ffffff,0x74ffffff,0x22ffffff,0xeaffffff},
                    null,Shader.TileMode.CLAMP));
        }
        @Override public void draw(Canvas canvas){
            Rect b=getBounds();
            canvas.drawRoundRect(0,0,b.width(),b.height(),radius,radius,glass);
            canvas.drawRoundRect(0,0,b.width(),b.height(),radius,radius,tint);
            for(int i=4;i>=1;i--){
                float inset=i*.55f*unit;
                rim.setStrokeWidth(2*inset);
                rim.setAlpha(i==1?255:Liquid.clear?43:24);
                canvas.drawRoundRect(inset,inset,b.width()-inset,b.height()-inset,radius-inset,radius-inset,rim);
            }
        }
        @Override public void getOutline(Outline outline){outline.setRoundRect(getBounds(),radius);}
        @Override public void setAlpha(int alpha){glass.setAlpha(alpha);}
        @Override public void setColorFilter(ColorFilter filter){glass.setColorFilter(filter);}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
    private GradientDrawable surface(int radius,int top,int bottom,int edge){
        GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{top,bottom});
        g.setCornerRadius(dp(radius));g.setStroke(Math.max(1,dp(1)),edge);
        return g;
    }
    private LinearLayout groups,group;
    void startGroups(){
        pending=null;
        groups=line();groups.setClipChildren(false);append(groups,115);
        nextGroup();
    }
    void nextGroup(){
        if(group!=null)groups.addView(new View(host),dp(10),1);
        group=new LinearLayout(host);group.setOrientation(VERTICAL);
        group.setPadding(dp(4),dp(4),dp(4),dp(4));
        group.setBackground(surface(24,0x45ffffff,0x14ffffff,0x48ffffff));
        groups.addView(group,cell(115));
    }
    void endGroups(){group=null;groups=null;}
    void attach(PopupWindow p){popup=p;}
    void button(View v,Runnable action,boolean close,int radius){
        StateListDrawable bg=new StateListDrawable();
        bg.addState(new int[]{android.R.attr.state_focused},surface(radius,0xffffffff,0xc3ebf5ff,0xffffffff));
        bg.addState(new int[0],group==null?surface(radius,0x3cffffff,0x14ffffff,0x43ffffff):box(0,radius));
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
                float scale=focused?1.015f:1;
                x.animate().scaleX(scale).scaleY(scale).setDuration(125).setInterpolator(Motion.GLIDE).start();
            }
        });
    }
    void power(Runnable action){
        TextView t=text("",15);
        t.setContentDescription(host.getString(R.string.power_menu));
        t.setCompoundDrawables(SettingsSidebar.badge(host,dp(27),0xfffa535c,POWER,12),null,null,null);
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
        if(group==null){
            if(pending==null){
                pending=line();pending.setClipChildren(false);
                append(pending,54);
            }else pending.addView(new View(host),dp(8),1);
        }
        TextView t=text(label,14);
        t.setContentDescription(label);
        Drawable icon=path==null?host.getDrawable(R.mipmap.astra_icon):SettingsSidebar.badge(host,dp(31),color,path,12);
        icon.setBounds(0,0,dp(31),dp(31));
        t.setCompoundDrawablesRelative(icon,null,null,null);t.setCompoundDrawablePadding(dp(9));
        button(t,action,!BT.equals(path)&&!WIFI.equals(path)&&!OUTPUT.equals(path),22);
        if(BT.equals(path))bluetoothTile=t;
        if(WIFI.equals(path))wifiTile=t;
        if(OUTPUT.equals(path))outputTile=t;
        t.setPaddingRelative(dp(group==null?12:7),0,dp(6),0);
        if(first==null)first=t;
        if(group!=null){
            group.addView(t,new LayoutParams(-1,0,1));
        }else{
            pending.addView(t,cell(50));
            if(pending.getChildCount()==3)pending=null;
        }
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
        android.text.SpannableString caption=new android.text.SpannableString(label);
        if(label.length()>6)caption.setSpan(new android.text.style.RelativeSizeSpan(.86f),6,label.length(),0);
        wifiTile.setText(caption);
        wifiTile.setContentDescription(label);
        Drawable icon=SettingsSidebar.badge(host,dp(31),color,WIFI,12);
        icon.setBounds(0,0,dp(31),dp(31));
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
        row.setBackground(surface(25,0x62091324,0x240e152b,0x57ffffff));row.setPadding(dp(10),0,dp(10),0);
        cover=new ImageView(host);cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        cover.setBackground(box(0x30ffffff,11));cover.setClipToOutline(true);
        row.addView(cover,dp(52),dp(52));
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
        append(row,74);
    }
    private final Runnable sync=new Runnable(){
        public void run(){
            if(!isAttachedToWindow())return;
            if(!TextUtils.equals(title.getText(),media.title))title.setText(media.title);
            if(!TextUtils.equals(artist.getText(),media.artist))artist.setText(media.artist);
            if(art!=media.cover||cover.getDrawable()==null){
                art=media.cover;
                if(art==null)cover.setImageDrawable(SettingsSidebar.badge(host,dp(52),0xffea426c,
                        "M9 17 V6 L19 4 V15 M9 9 L19 7 M9 17 A2.7 2.2 0 1 1 8.99 16.9 M19 15 A2.7 2.2 0 1 1 18.99 14.9",6));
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
        backdrop(root,rtl);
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
