package com.gathin.tvhome;

import android.graphics.*;
import android.graphics.drawable.*;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;

/** A remote-friendly quick panel. Only the panel scrolls on short displays. */
// Created in code with runtime dependencies, never inflated from XML.
@android.annotation.SuppressLint("ViewConstructor")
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
    private final StudioDisc record = new StudioDisc();
    private String recordTrack;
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
    private final TextView heading;
    private final LinearLayout clocks;
    ControlCenter(MainActivity host,NowPlaying media,boolean motion){
        super(host);
        this.host=host;this.media=media;this.motion=motion;
        density=getResources().getDisplayMetrics().density;
        setOrientation(VERTICAL);
        setElevation(dp(18));
        setPadding(dp(16),dp(10),dp(16),dp(16));
        header=line();header.setPadding(dp(7),0,dp(4),0);
        heading=text("",21);
        header.addView(heading,cell(45));
        clocks=new LinearLayout(host);
        clocks.setOrientation(VERTICAL);
        TextClock clock=new TextClock(host);
        clock.setTextSize(25);clock.setTextColor(Color.WHITE);
        clock.setTypeface(getResources().getFont(R.font.outfit_medium));
        clocks.addView(clock,-1,dp(31));
        TextClock date=new TextClock(host);
        date.setFormat12Hour("EEE, d MMMM");date.setFormat24Hour("EEE, d MMMM");
        date.setTextColor(0xe5ffffff);date.setTextSize(13);
        date.setTypeface(getResources().getFont(R.font.outfit_medium));
        clocks.addView(date,-1,dp(18));
        header.addView(clocks,cell(50));
        heading(null);
        addView(header,-1,dp(50));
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
    private LinearLayout groups;
    void startGroups(){
        groups=line();
        append(groups,62);
    }
    void endGroups(){groups=null;}

    private void heading(String name){
        heading.setText(name);
        heading.setVisibility(name==null?GONE:VISIBLE);
        clocks.setVisibility(name==null?VISIBLE:GONE);
    }
    void attach(PopupWindow p){popup=p;}
    void button(View v,Runnable action,boolean close,int radius){
        StateListDrawable bg=new StateListDrawable();
        bg.addState(new int[]{android.R.attr.state_focused},surface(radius,0xffffffff,0xc3ebf5ff,0xffffffff));
        bg.addState(new int[0],surface(radius,0x3cffffff,0x14ffffff,0x43ffffff));
        v.setBackground(bg);
        v.setFocusable(true);
        v.setOnClickListener(x->{
            if(close)popup.dismiss();
            action.run();
        });
        v.setOnFocusChangeListener((x,focused)->{
            if(focused && hint!=null && !inDetail() && !inBluetooth())hint.setText(x.getContentDescription());
            if(x==smart){
                title.setTextColor(focused?0xff122038:Color.WHITE);
                artist.setTextColor(focused?0xff122038:Color.WHITE);
            }
            if(x instanceof TextView)((TextView)x).setTextColor(focused?0xff122038:Color.WHITE);
            if(x instanceof ImageView){
                boolean power=TextUtils.equals(host.getString(R.string.power_menu),x.getContentDescription());
                ((ImageView)x).setColorFilter(focused?0xff122038:power?0xffff6868:Color.WHITE);
            }
            if(motion){
                float scale=focused?1.015f:1;
                x.animate().scaleX(scale).scaleY(scale).setDuration(host.motion.ms(125)).setInterpolator(host.motion.focus(false)).start();
            }
        });
    }
    void power(Runnable action){tile(host.getString(R.string.power_menu),POWER,0xfffa535c,action);}
    private void append(View row,int height){
        LayoutParams lp=new LayoutParams(-1,dp(height));lp.topMargin=dp(8);
        body.addView(row,lp);
    }
    private final java.util.List<View> shortcuts = new java.util.ArrayList<>();
    private TextView hint;

    void tile(CharSequence label,String path,int color,Runnable action){
        if(WIFI.equals(path)||BT.equals(path)){
            TextView t=text(label,14);
            t.setContentDescription(label);
            t.setCompoundDrawablesRelative(SettingsSidebar.badge(host,dp(31),color,path,12),null,null,null);
            t.setCompoundDrawablePadding(dp(7));
            t.setPaddingRelative(dp(8),0,dp(6),0);
            button(t,action,false,31);
            if(WIFI.equals(path)){wifiTile=t;first=t;}
            else {bluetoothTile=t;groups.addView(new View(host),dp(8),1);}
            groups.addView(t,cell(62));
            return;
        }
        ImageView icon=new ImageView(host);
        icon.setContentDescription(label);
        icon.setScaleType(ImageView.ScaleType.CENTER);
        if(path==null) icon.setPadding(dp(9),dp(9),dp(9),dp(9));
        if(path==null)icon.setImageResource(R.drawable.ic_settings);
        else icon.setImageDrawable(SettingsSidebar.badge(host,dp(36),0,path,12));
        icon.setColorFilter(POWER.equals(path)?0xffff6868:Color.WHITE);
        button(icon,action,!OUTPUT.equals(path),30);
        if(path==null)header.addView(icon,dp(44),dp(44));
        else {
            if(OUTPUT.equals(path))outputTile=icon;
            shortcuts.add(icon);
        }
    }

    private void arrangeShortcuts(){
        int count=shortcuts.size();
        int columns=4;
        for(int start=0;start<count;start+=columns){
            LinearLayout row=line();
            append(row,58);
            int end=Math.min(start+columns,count);
            for(int i=start;i<end;i++){
                FrameLayout slot=new FrameLayout(host);
                int size=58;
                slot.addView(shortcuts.get(i),new FrameLayout.LayoutParams(dp(size),dp(size),Gravity.CENTER));
                row.addView(slot,cell(58));
            }
        }
        hint=text("",13);
        hint.setGravity(Gravity.CENTER);
        append(hint,21);
    }

    void full(CharSequence label,String path,int color,Runnable action){
        if(HOME.equals(path)){
            TextView update=text(label,14);
            update.setGravity(Gravity.CENTER);
            button(update,action,true,20);
            append(update,40);
        }else tile(label,path,color,action);
    }
    private BluetoothPane devices;
    private View bluetoothTile;
    boolean inBluetooth(){return devices!=null;}
    private TextView wifiTile;
    private View outputTile;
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
        heading(audio?"Audio output":join?"Join network":"Wi-Fi");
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
        heading(null);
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
        heading("Bluetooth");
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
        heading(null);
        for(int i=0;i<body.getChildCount();i++)body.getChildAt(i).setVisibility(VISIBLE);
        bluetoothTile.requestFocus();
        post(sync);
    }
    private LinearLayout smart,controls;
    private final ImageView[] transportButtons = new ImageView[3];

    private void updateTransport(){
        if(showingWeather) return;
        for(int i=0;i<transportButtons.length;i++){
            ImageView b=transportButtons[i];
            boolean available=media.canTransport(i);
            if(b.isEnabled()!=available){
                b.setEnabled(available);
                b.setAlpha(available?1f:.38f);
                b.setFocusable(available);
            }
        }
        if(play.isFocused()) hint.setText(play.getContentDescription());
    }

    private Level brightness,volume;
    private boolean showingWeather=true;
    private Drawable weatherSource;
    void player(){
        LinearLayout row=line();
        append(row,132);
        smart=new LinearLayout(host);
        smart.setGravity(Gravity.CENTER);
        smart.setPadding(dp(9),dp(8),dp(9),dp(8));
        smart.setOrientation(VERTICAL);
        button(smart,()->{
            View weather=host.findViewById(R.id.btnWeather);
            if(weather!=null)weather.performClick();
        },true,27);
        smart.setContentDescription("Weather");
        row.addView(smart,new LayoutParams(0,dp(132),2.1f));
        cover=new ImageView(host){
            @Override protected void onDraw(Canvas canvas){
                if(showingWeather){
                    super.onDraw(canvas);
                    return;
                }
                if(!TextUtils.equals(recordTrack,media.track)){
                    recordTrack=media.track;
                    record.spin.reset();
                }
                boolean moving=media.recordPlaying() && isShown() && getWindowVisibility()==VISIBLE;
                record.draw(canvas,this,media.cover,moving,getWidth()/2f,getHeight()/2f,
                        Math.min(getWidth(),getHeight()));
            }
            @Override protected void onVisibilityChanged(View changed,int visibility){
                super.onVisibilityChanged(changed,visibility);
                if(visibility!=VISIBLE)record.spin.pause();
            }
        };
        cover.setScaleType(ImageView.ScaleType.FIT_CENTER);
        smart.addView(cover,dp(40),dp(40));
        title=text("",23);
        artist=text("",12);
        artist.setAlpha(.8f);
        for(TextView t:new TextView[]{title,artist}){
            t.setGravity(Gravity.CENTER);
            t.setPadding(dp(6),0,dp(6),0);
            smart.addView(t,-1,dp(t==title?28:18));
        }
        controls=line();
        controls.setClipChildren(false);
        // Keep Down on the primary action even when the network label changes width.
        wifiTile.setOnKeyListener((v,key,event)->{
            if(key!=KeyEvent.KEYCODE_DPAD_DOWN || showingWeather || event.getAction()!=KeyEvent.ACTION_DOWN)
                return false;
            return play.requestFocus();
        });
        controls.setVisibility(GONE);
        String[] names={"Previous","Play","Next"};
        for(int i=0;i<3;i++){
            int index=i;
            ImageView b=new ImageView(host);
            transportButtons[i]=b;
            b.setContentDescription(names[i]);
            b.setColorFilter(Color.WHITE);
            if(i==1)play=b;
            else b.setImageDrawable(SettingsSidebar.badge(host,dp(24),0,
                i==0?"M6 5V19 M18 5L8 12L18 19Z":"M18 5V19 M6 5L16 12L6 19Z",0));
            button(b,()->{
                if(media.canTransport(index))media.transport(index);
                removeCallbacks(sync);
                postDelayed(sync,120);
            },false,18);
            b.setPadding(dp(6),dp(6),dp(6),dp(6));
            if(i>0)controls.addView(new View(host),dp(5),1);
            controls.addView(b,cell(34));
        }
        smart.addView(controls,-1,dp(36));
        brightness=new Level(false);
        volume=new Level(true);
        for(Level level:new Level[]{brightness,volume}){
            row.addView(new View(host),dp(8),1);
            row.addView(level,cell(132));
        }
    }

    private final class Level extends View {
        final boolean sound;
        final android.media.AudioManager audio;
        final View home;
        boolean external;
        int previous=-1;
        final Runnable checkVolume=()->{
            if(isAttachedToWindow() && isFocused() && previous>=0){
                external=previous==currentVolume();
                previous=-1;
                refresh();
            }
        };
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        final Drawable glyph;
        final int stream=android.media.AudioManager.STREAM_MUSIC;
        float value;
        boolean editing;

        Level(boolean volumeControl){
            super(ControlCenter.this.host);
            sound=volumeControl;
            audio=host.getSystemService(android.media.AudioManager.class);
            home=host.findViewById(android.R.id.content);

            glyph=SettingsSidebar.badge(host,dp(27),0,sound?OUTPUT:
                "M12 2V5 M12 19V22 M2 12H5 M19 12H22 M5 5L7 7 M17 17L19 19 M5 19L7 17 M17 7L19 5 M12 7A5 5 0 1 1 11.99 7",12);
            setFocusable(true);
            setOnClickListener(v->{
                if(sound && (fixed() || external)){
                    try{
                        host.startActivity(SystemSettings.intent(host,android.provider.Settings.ACTION_SOUND_SETTINGS));
                        popup.dismiss();
                    }catch(android.content.ActivityNotFoundException | SecurityException e){
                        hint.setText(R.string.status_use_the_tv_volume_buttons);
                    }
                    return;
                }
                editing=!editing;
                refresh();
            });
            setOnFocusChangeListener((v,f)->{
                removeCallbacks(checkVolume);
                previous=-1;
                editing=external=false;
                refresh();
            });
        }

        int minimum(){
            return android.os.Build.VERSION.SDK_INT>=28 ? audio.getStreamMinVolume(stream) : 0;
        }

        boolean fixed(){
            return audio==null || audio.isVolumeFixed() || audio.getStreamMaxVolume(stream)<=minimum();
        }

        int currentVolume(){
            return audio.isStreamMute(stream)?0:audio.getStreamVolume(stream);
        }

        void refresh(){
            boolean locked=sound && (fixed() || external);
            value=sound ? (audio==null?0f:Math.max(0,currentVolume()-minimum())/
                (float)Math.max(1,audio.getStreamMaxVolume(stream)-minimum())) : home.getAlpha();
            String label=locked?"TV volume  ·  OK for sound settings":
                (sound?"Volume":"Home brightness")+"   "+Math.round(value*100)+"%   "+
                (editing?"↑ ↓  ·  OK to finish":"·  OK to adjust");
            setContentDescription(label);
            if(isFocused())hint.setText(label);
            invalidate();
        }

        @Override public boolean onKeyDown(int code,KeyEvent event){
            if(!editing || (code!=KeyEvent.KEYCODE_DPAD_UP && code!=KeyEvent.KEYCODE_DPAD_DOWN))
                return super.onKeyDown(code,event);
            int direction=code==KeyEvent.KEYCODE_DPAD_UP?1:-1;
            if(sound){
                // Some HDMI routes accept adjustments but keep the local stream at full scale.
                // Keep D-pad events inside the slider even when the receiver owns the level.
                if(fixed())return true;
                int before=currentVolume();
                removeCallbacks(checkVolume);
                previous=-1;
                try{
                    audio.adjustStreamVolume(stream,direction,android.media.AudioManager.FLAG_SHOW_UI);
                    if(direction>0 ? before<audio.getStreamMaxVolume(stream) : before>minimum()){
                        previous=before;
                        postDelayed(checkVolume,400);
                    }
                    if(currentVolume()!=before)external=false;
                }catch(SecurityException e){
                    external=true;
                }
            }else home.setAlpha(Math.min(1f,Math.max(.3f,home.getAlpha()+direction*.1f)));
            refresh();
            return true;
        }

        @Override protected void onDraw(Canvas canvas){
            int w=getWidth(),h=getHeight(),r=w/2;
            float b=isFocused()?dp(2):1;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x55ffffff);
            canvas.drawRoundRect(b,b,w-b,h-b,r,r,paint);
            canvas.save();
            canvas.clipRect(0,h*(1-value),w,h);
            paint.setColor(0xf5ffffff);
            canvas.drawRoundRect(b,b,w-b,h-b,r,r,paint);
            canvas.restore();
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2*b);
            paint.setColor(editing?0xff3497ff:isFocused()?Color.WHITE:0x50ffffff);
            canvas.drawRoundRect(b,b,w-b,h-b,r,r,paint);
            glyph.setTint(value>.24f?0xff122038:Color.WHITE);
            glyph.setBounds(r-dp(15),h-dp(46),r+dp(15),h-dp(16));
            glyph.draw(canvas);
        }
    }
    private final Runnable sync=new Runnable(){
        public void run(){
            if(!isAttachedToWindow())return;
            volume.refresh();
            brightness.refresh();
            boolean idle=media.current==null;
            if(idle!=showingWeather){
                boolean hadFocus=smart.hasFocus();
                showingWeather=idle;
                controls.setVisibility(idle?GONE:VISIBLE);
                smart.setFocusable(idle);
                smart.setClickable(idle);
                smart.setContentDescription(idle?"Weather":null);
                // Media needs 40 + 22 + 18 + 36 dp inside the padded card.
                LayoutParams titleSize=(LayoutParams)title.getLayoutParams();
                titleSize.height=dp(idle?28:22);
                title.setLayoutParams(titleSize);
                title.setTextSize(idle?23:14);
                weatherSource=null;
                cover.setImageDrawable(null);
                record.spin.pause();
                if(hadFocus)(idle?smart:play).requestFocus();
            }
            if(idle){
                TextView weather=host.findViewById(R.id.btnWeather);
                String value=weather==null?"":weather.getText().toString();
                int sep=value.indexOf(" · ");
                title.setText(value.isEmpty()?"—":sep<0?value:value.substring(0,sep));
                String city=WeatherPill.city(host);
                artist.setText(city.isEmpty()?"Set weather city":city);
                Drawable icon=weather==null?null:weather.getCompoundDrawablesRelative()[0];
                if(icon!=weatherSource){
                    weatherSource=icon;
                    cover.setImageDrawable(icon!=null && icon.getConstantState()!=null
                        ? icon.getConstantState().newDrawable(getResources()) : null);
                }
            }else{
                title.setText(media.title);
                artist.setText(media.artist);
            }
            if(!idle)cover.invalidate();
            int icon=media.playing?android.R.drawable.ic_media_pause:android.R.drawable.ic_media_play;
            if(playIcon!=icon){
                playIcon=icon;
                play.setImageDrawable(SettingsSidebar.badge(host,dp(24),0,
                        media.playing?"M8 5V19 M16 5V19":"M6 4L19 12L6 20Z",0));
                play.setContentDescription(media.playing?"Pause":"Play");
            }
            updateTransport();
            postDelayed(this,600);
        }
    };
    void show(View root,boolean rtl,boolean animate,boolean reduced){
        backdrop(root,rtl);
        arrangeShortcuts();
        popup.showAtLocation(root,Gravity.NO_GRAVITY,0,0);
        first.requestFocus();
        post(sync);
        if(animate){
            setAlpha(0);
            if(!reduced)setTranslationX(dp(rtl?-18:18));
            animate().alpha(1).translationX(0).setDuration(reduced?Motion.REDUCED_MS:host.motion.ms(165))
                    .setInterpolator(host.motion.glide()).start();
        }
    }
    @Override protected void onDetachedFromWindow(){removeCallbacks(sync);super.onDetachedFromWindow();}
    @Override protected void onMeasure(int w,int h){
        int max=Math.min(getResources().getDisplayMetrics().heightPixels-dp(56),MeasureSpec.getSize(h));
        super.onMeasure(w,MeasureSpec.makeMeasureSpec(max,MeasureSpec.AT_MOST));
    }
}
