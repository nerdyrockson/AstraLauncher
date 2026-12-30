package com.gathin.tvhome;

import android.content.*;
import android.graphics.*;
import android.media.*;
import android.media.session.*;
import android.os.*;
import android.view.KeyEvent;
import java.util.List;

final class NowPlaying {
    static final String SPOTLIGHT="now_playing_spotlight";
    final boolean spotlight,studio;
    final Dashboard view;
    final MediaSessionManager manager;
    final ComponentName access;
    final Handler handler=new Handler(Looper.getMainLooper());
    final MediaSessionManager.OnActiveSessionsChangedListener listener=this::sessionsChanged;
    private void sessionsChanged(List<MediaController> sessions){
        choose(sessions);
        view.refreshWatching();
    }
    MediaController current;
    boolean listening,playing;
    int button=1;
    String title,artist;
    Bitmap cover;
    String track="",performer="",artKey="";
    int artVersion;
    String album="",embeddedLyrics="";
    TrackLyrics lyrics;
    long position(){
        if(state==null || state.getPosition()<0)return -1;
        double pos=state.getPosition();
        if(state.getState()==PlaybackState.STATE_PLAYING && state.getLastPositionUpdateTime()>0)
            pos+=(SystemClock.elapsedRealtime()-state.getLastPositionUpdateTime())*state.getPlaybackSpeed();
        return Math.max(0,(long)pos);
    }
    void requestArt(android.net.Uri uri){
        String key=track+"|"+uri;
        if(key.equals(artKey))return;
        artKey=key;
        int token=++artVersion;
        cover=TrackData.art.get(key);
        if(cover!=null || (uri==null && performer.isEmpty()))return;
        String song=title,artistName=performer;
        long length=duration;
        Context ctx=view.host.getApplicationContext();
        Dashboard.pool.execute(()->{
            Bitmap result=TrackData.artwork(ctx,uri,song,artistName,length);
            if(result!=null)TrackData.art.put(key,result);
            handler.post(()->{if(token==artVersion){cover=result;view.invalidate();}});
        });
    }
    long duration;
    PlaybackState state;
    final Runnable tick=this::progress;
    final MediaController.Callback callback=new MediaController.Callback(){
        @Override public void onPlaybackStateChanged(PlaybackState s){sync();}
        @Override public void onMetadataChanged(MediaMetadata m){update();view.refreshWatching();}
        @Override public void onSessionDestroyed(){sync();view.refreshWatching();}
    };
    NowPlaying(Dashboard v){
        view=v;
        IconPack pack=IconPack.read(v.host);
        primaryTint=WidgetIcons.mediaTint(pack,true);
        secondaryTint=WidgetIcons.mediaTint(pack,false);
        WidgetStyle style=WidgetStyle.read(v.host.getSharedPreferences(Config.SETTINGS_NAME,0),SPOTLIGHT);
        spotlight=style==WidgetStyle.SPOTLIGHT;
        studio=style==WidgetStyle.STUDIO;
        manager=v.host.getSystemService(MediaSessionManager.class);
        access=new ComponentName(v.host,PlaybackAccess.class);
    }
    void start(){
        if(!listening)try{
            manager.addOnActiveSessionsChangedListener(listener,access,handler);
            listening=true;
        }catch(SecurityException ignored){}
        sync();
    }
    void stop(){
        spin.pause();
        if(lyrics!=null)lyrics.close();
        artVersion++;artKey="";
        if(listening)manager.removeOnActiveSessionsChangedListener(listener);
        listening=false;
        if(current!=null)current.unregisterCallback(callback);
        current=null;
        handler.removeCallbacks(tick);
    }
    void sync(){
        if(listening)try{choose(manager.getActiveSessions(access));return;}
        catch(SecurityException ignored){}
        choose(null);
    }
    static boolean active(PlaybackState s){
        return s!=null && (s.getState()==PlaybackState.STATE_PLAYING || s.getState()==PlaybackState.STATE_BUFFERING || s.getState()==PlaybackState.STATE_CONNECTING);
    }
    void choose(List<MediaController> list){
        MediaController best=null;
        if(list!=null)for(MediaController m:list){
            PlaybackState s=m.getPlaybackState();
            if(active(s)){best=m;break;}
            if(best==null && s!=null && s.getState()==PlaybackState.STATE_PAUSED)best=m;
        }
        if(current==null || best==null || !best.getSessionToken().equals(current.getSessionToken())){
            if(current!=null)current.unregisterCallback(callback);
            current=best;
            if(current!=null)current.registerCallback(callback,handler);
        }
        update();
    }
    void update(){
        title="Nothing playing";artist="Play to resume";duration=0;performer="";
        album="";embeddedLyrics="";
        Bitmap embedded=null;android.net.Uri uri=null;
        state=current==null?null:current.getPlaybackState();
        playing=active(state);
        if(!rotating())spin.pause();
        if(current!=null){
            String app=current.getPackageName();
            try{
                android.content.pm.PackageManager pm=view.host.getPackageManager();
                app=pm.getApplicationLabel(pm.getApplicationInfo(app,0)).toString();
            }catch(android.content.pm.PackageManager.NameNotFoundException ignored){}
            title=app;artist=playing?"Playing":"Paused";
            MediaMetadata meta=current.getMetadata();
            if(meta!=null){
                MediaDescription d=meta.getDescription();
                String record=meta.getString(MediaMetadata.METADATA_KEY_ALBUM);
                if(record!=null)album=record;
                for(String field:new String[]{"android.media.metadata.LYRICS","android.media.metadata.SYNCED_LYRICS","lyrics"}){
                    String value=meta.getString(field);
                    if(value!=null && value.startsWith("[") && value.length()<200000){embeddedLyrics=value;break;}
                }
                if(!android.text.TextUtils.isEmpty(d.getTitle())){
                    title=d.getTitle().toString();
                    artist=android.text.TextUtils.isEmpty(d.getSubtitle())?app:d.getSubtitle().toString();
                }
                embedded=meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
                if(embedded==null)embedded=meta.getBitmap(MediaMetadata.METADATA_KEY_ART);
                if(embedded==null)embedded=d.getIconBitmap();
                uri=d.getIconUri();
                String raw=meta.getString(MediaMetadata.METADATA_KEY_ARTIST);
                if(raw==null||raw.trim().isEmpty())raw=meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST);
                if(raw==null && d.getSubtitle()!=null)raw=d.getSubtitle().toString();
                if(raw!=null && d.getTitle()!=null)performer=raw.replaceFirst("(?i) - topic$","").trim();
                if(!performer.isEmpty())artist=performer;
                duration=meta.getLong(MediaMetadata.METADATA_KEY_DURATION);
            }
        }
        String previousTrack=track;
        track=(current==null?"":current.getPackageName())+"|"+title+"|"+performer+"|"+album+"|"+duration+"|"+embeddedLyrics.hashCode();
        if(!track.equals(previousTrack))spin.reset();
        if(embedded!=null && !embedded.isRecycled()){
            artVersion++;artKey="";cover=embedded;
        }else requestArt(uri);
        if(lyrics!=null)lyrics.refresh();
        describe();progress();
    }
    void progress(){
        handler.removeCallbacks(tick);
        view.invalidate();
        if(playing && duration>0 && listening)handler.postDelayed(tick,1000);
    }
    void describe(){
        if(view.mediaFocus)view.setContentDescription("Now Playing, "+title+", "+(button==3?(lyrics==null?"Synced lyrics":"Show artwork"):button==0?"Previous":button==2?"Next":playing?"Pause":"Play"));
    }
    boolean key(int k){
        if(k==21||k==22){
            if(k==22 && button==3){view.focusPanel(false);return true;}
            button=Math.max(0,button+(k==21?-1:1));describe();view.invalidate();return true;
        }
        if(k!=23 && k!=66 && k!=KeyEvent.KEYCODE_BUTTON_A)return false;
        if(button==3){
            if(current==null)android.widget.Toast.makeText(view.host,"Play a song to see synced lyrics",android.widget.Toast.LENGTH_SHORT).show();
            else if(lyrics==null){lyrics=new TrackLyrics(this);lyrics.refresh();}
            else lyrics.close();
            describe();
            return true;
        }
        transport(button);
        return true;
    }
    boolean canTransport(int button){
        if(current==null || state==null)return false;
        long actions=state.getActions();
        return supportsAction(actions,button,playing);
    }

    static boolean supportsAction(long actions,int button,boolean playing){
        // Some TV apps omit the action mask but accept direct transport commands.
        if(actions==0)return true;
        long needed=button==0 ? PlaybackState.ACTION_SKIP_TO_PREVIOUS
                : button==2 ? PlaybackState.ACTION_SKIP_TO_NEXT
                : PlaybackState.ACTION_PLAY_PAUSE | (playing ? PlaybackState.ACTION_PAUSE : PlaybackState.ACTION_PLAY);
        return (actions & needed)!=0;
    }

    void transport(int button){
        int code=button==0?KeyEvent.KEYCODE_MEDIA_PREVIOUS:button==2?KeyEvent.KEYCODE_MEDIA_NEXT:KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE;
        MediaController session=current;
        try{
            if(session==null){
                AudioManager audio=view.host.getSystemService(AudioManager.class);
                if(audio!=null){
                    audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,code));
                    audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,code));
                }
                return;
            }
            PlaybackState latest=session.getPlaybackState();
            long actions=latest==null?0:latest.getActions();
            boolean pause=latest==null?playing:active(latest);
            MediaController.TransportControls controls=session.getTransportControls();
            if(button==0)controls.skipToPrevious();
            else if(button==2)controls.skipToNext();
            else if((actions & PlaybackState.ACTION_PLAY_PAUSE)!=0 &&
                    (actions & (pause?PlaybackState.ACTION_PAUSE:PlaybackState.ACTION_PLAY))==0){
                session.dispatchMediaButtonEvent(new KeyEvent(KeyEvent.ACTION_DOWN,code));
                session.dispatchMediaButtonEvent(new KeyEvent(KeyEvent.ACTION_UP,code));
            }else if(pause)controls.pause();
            else controls.play();
        }catch(SecurityException | IllegalStateException unavailable){
            // The session may have ended or notification access may have changed.
            sync();
        }
    }

    private final Paint wavePaint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path wavePath=new Path();
    private void drawWave(Canvas c){
        long ms=position();
        boolean timed=duration>0 && ms>=0;
        float length=timed?207f*Math.min(1f,ms/(float)duration):207f;
        float y=132f,head=20f+length;
        wavePaint.setStyle(Paint.Style.STROKE);
        wavePaint.setStrokeWidth(2.5f);
        wavePaint.setStrokeCap(Paint.Cap.ROUND);
        wavePaint.setColor(0x54ffffff);
        if(timed && head+7<227)c.drawLine(head+7,y,227,y,wavePaint);
        wavePaint.setColor(timed?Liquid.tone(0xffc7f7ff):0x60ffffff);
        wavePath.rewind();
        wavePath.moveTo(20,y);
        // Taper both ends so the marker stays level even on short tracks.
        for(int i=1;i<length;i++){
            float fade=Math.min(1f,Math.min(i,length-i)/8f);
            float offset=(timed?3.5f:1.75f)*fade*(float)Math.sin(i*Math.PI/10);
            wavePath.lineTo(20+i,y+offset);
        }
        wavePath.lineTo(head,y);
        c.drawPath(wavePath,wavePaint);
        if(timed){
            wavePaint.setStyle(Paint.Style.FILL);
            wavePaint.setColor(Color.WHITE);
            c.drawCircle(head,y,4,wavePaint);
        }
    }
    private final RectF hero=new RectF(18,50,229,204);
    private final Rect crop=new Rect();
    private final Path mask=new Path();
    private final Shader shade=new LinearGradient(0,51,0,204,
            new int[]{0x05040a16,0x99040a16,0xe9040a16,0xf5040a16},
            new float[]{0,.32f,.62f,1},Shader.TileMode.CLAMP);
    private final Shader idle=new LinearGradient(18,50,210,177,
            Liquid.palette(0xff466884,0xff1a334e,0xff14223a),null,Shader.TileMode.CLAMP);
    private final StudioDisc record = new StudioDisc();
    final RecordSpin spin = record.spin;
    boolean recordPlaying(){
        return listening && state!=null && state.getState()==PlaybackState.STATE_PLAYING
                && state.getPlaybackSpeed()!=0;
    }
    private boolean rotating(){
        return studio && recordPlaying() && lyrics==null && view.isShown()
                && view.getWindowVisibility()==android.view.View.VISIBLE;
    }
    private void drawStudio(Canvas c){
        record.draw(c,view,cover,rotating(),58,89,80);
        view.label(c,title,109,75,16,121,true);
        view.label(c,artist,109,95,13,121,false);
        long ms=position();
        if(duration>0 && ms>=0){
            String times=String.format(java.util.Locale.US,"%d:%02d  /  %d:%02d",
                ms/60000,ms/1000%60,duration/60000,duration/1000%60);
            view.label(c,times,109,116,12,120,false);
        }
    }
    private void drawSpotlight(Canvas c){
        Paint p=view.p;
        if(mask.isEmpty())mask.addRoundRect(hero,14,14,Path.Direction.CW);
        c.save();c.clipPath(mask);
        p.setColor(Color.WHITE);
        if(cover!=null && !cover.isRecycled()){
            int w=cover.getWidth(),h=cover.getHeight();
            float scale=Math.max(hero.width()/w,hero.height()/h);
            int x=(int)((w-hero.width()/scale)*.5f);
            int y=(int)((h-hero.height()/scale)*.26f);
            crop.set(x,y,w-x,Math.min(h,y+Math.round(hero.height()/scale)));
            c.drawBitmap(cover,crop,hero,p);
        }else{
            p.setShader(idle);c.drawRect(hero,p);p.setShader(null);
            for(int i=0;i<32;i++){
                float h=6+26*(float)Math.abs(Math.sin(.42*i)*Math.cos(.17*i));
                view.box(c,29+6*i,74-h/2,3,h,1.5f,0x69ffffff);
            }
        }
        p.setColor(Color.WHITE);
        p.setShader(shade);c.drawRect(hero,p);p.setShader(null);
        if(lyrics!=null)c.drawColor(0xa1101728);
        c.restore();
        if(lyrics!=null)lyrics.draw(c);
        else{
            view.label(c,title,30,104,18,187,true);
            view.label(c,artist,30,123,13,187,false);
            if(duration>0 && position()>=0){
                long left=Math.max(0,duration-position())/1000;
                view.label(c,String.format(java.util.Locale.US,"−%d:%02d",left/60,left%60),179,33,12,54,false);
            }
        }
    }
    void draw(Canvas c){
        Paint p=view.p;
        view.headers.draw(c,true);
        view.label(c,"Now Playing",47,34,19,117,true);
        if(lyrics!=null || cover==null || cover.isRecycled())spin.pause();
        if(spotlight)drawSpotlight(c);
        else if(lyrics!=null){
            lyrics.draw(c);
        }else if(studio){
            drawStudio(c);
        }else{
            view.box(c,20,51,60,60,12,0x5108152a);
            if(cover!=null && !cover.isRecycled()){
                RectF dst=new RectF(20,51,80,111);
                Path clip=new Path();clip.addRoundRect(dst,12,12,Path.Direction.CW);
                int w=cover.getWidth(),h=cover.getHeight(),size=Math.min(w,h);
                c.save();c.clipPath(clip);p.setColor(Color.WHITE);
                c.drawBitmap(cover,new Rect((w-size)/2,(h-size)/2,(w+size)/2,(h+size)/2),dst,p);c.restore();
            }else{
                int[] heights={12,25,36,19,28};
                for(int i=0;i<5;i++)view.box(c,32+8*i,81-heights[i]*.5f,4.5f,heights[i],2, Liquid.tone(0xffa5e5ff));
            }
            view.label(c,title,91,77,15,142,true);
            view.label(c,artist,91,98,12,138,false);
        }
        if(spotlight){
            c.save();c.translate(0,14);c.scale(.885f,1,123.5f,132);drawWave(c);c.restore();
            c.save();c.translate(0,3);c.scale(.87f,.82f,123.5f,175);
        }else if(studio){
            c.save();c.translate(0,7);drawWave(c);c.restore();
        }else drawWave(c);
        for(int i=0;i<4;i++)drawControl(c,i);
        if(spotlight)c.restore();
    }
    private final Paint primaryTint,secondaryTint;
    private final Paint control=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path playMark=androidx.core.graphics.PathParser.createPathFromPathData(
        "M-7,-8 Q-7,-12 -3.5,-10 L10,-2 Q13,0 10,2 L-3.5,10 Q-7,12 -7,8 Z");
    private final Path bubble=androidx.core.graphics.PathParser.createPathFromPathData(
        "M-7,-9 H7 Q11,-9 11,-5 V3 Q11,7 7,7 H0 L-5,11 V7 H-7 Q-11,7 -11,3 V-5 Q-11,-9 -7,-9 Z");
    private final Shader surface=new LinearGradient(0,-21,0,21,0x30ffffff,0x0affffff,Shader.TileMode.CLAMP);
    private final Shader edge=new LinearGradient(-19,-20,19,20,
        new int[]{0x80ffffff,0x20ffffff,0x12ffffff,0x56ffffff},null,Shader.TileMode.CLAMP);
    private void drawControl(Canvas c,int i){
        boolean selected=view.hasFocus() && view.mediaFocus && button==i;
        boolean active=i==3 && lyrics!=null;
        float half=i==1?23:20;
        float r=half;
        c.save();c.translate(41+55*i,175);
        Paint p=control;
        p.setShader(null);p.setStyle(Paint.Style.FILL);
        p.setColor(selected?0xfff6fbff:active?Liquid.tone(0x99569cca):i==1?0x65ffffff:0x21102135);
        c.drawRoundRect(-half,-half,half,half,r,r,p);
        p.setColor(Color.WHITE);
        if(!selected){
            p.setShader(surface);
            c.drawRoundRect(-half,-half,half,half,r,r,p);
            p.setShader(edge);
        }
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(selected?1.6f:1f);
        float b=half+(selected?3:0);
        c.drawRoundRect(-b,-b,b,b,r+b-half,r+b-half,p);
        Paint tint=i==1 || i==3?primaryTint:secondaryTint;
        p.setShader(selected?null:tint.getShader());
        p.setColor(selected?0xff112135:tint.getColor());
        p.setStyle(Paint.Style.FILL);
        if(i==3){
            p.setStyle(Paint.Style.STROKE);p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(1.9f);
            c.drawPath(bubble,p);
            c.drawLine(-5.5f,-3.5f,5.5f,-3.5f,p);
            c.drawLine(-5.5f,1.3f,2,1.3f,p);
            if(active){
                p.setStyle(Paint.Style.FILL);p.setShader(null);p.setColor(Color.WHITE);
                c.drawRoundRect(-5,26,5,29,1.5f,1.5f,p);
            }
        }else if(i==1 && playing){
            c.drawRoundRect(-8,-10,-2,10,2,2,p);
            c.drawRoundRect(2,-10,8,10,2,2,p);
        }else{
            if(i!=1){
                if(i==0)c.scale(-1,1);
                c.drawRoundRect(6,-8,9,8,1.5f,1.5f,p);
                c.translate(-3,0);c.scale(.79f,.79f);
            }
            c.drawPath(playMark,p);
        }
        c.restore();
    }
}
