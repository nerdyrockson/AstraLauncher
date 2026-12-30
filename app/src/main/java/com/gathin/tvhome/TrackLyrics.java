package com.gathin.tvhome;

import android.graphics.*;
import android.text.*;
import java.util.*;
import java.util.regex.*;
import org.json.JSONObject;

final class TrackLyrics {
    final NowPlaying player;
    final TreeMap<Long,String> cues=new TreeMap<>();
    final Runnable tick=this::advance;
    final TextPaint paint=new TextPaint(Paint.ANTI_ALIAS_FLAG);
    String key,source="";
    volatile int generation;
    long last=Long.MIN_VALUE;
    StaticLayout layout;
    TrackLyrics(NowPlaying p){
        player=p;
        paint.setTypeface(p.view.host.getResources().getFont(R.font.outfit_medium));
        paint.setColor(Color.WHITE);
    }
    void close(){
        generation++;
        player.handler.removeCallbacks(tick);
        player.lyrics=null;
        player.view.invalidate();
    }
    StaticLayout preview;
    private StaticLayout fit(String text,int size,int maxLines,int maxHeight,int color){
        TextPaint ink=new TextPaint(paint);
        ink.setColor(color);
        StaticLayout result;
        do {
            ink.setTextSize(size--);
            result=StaticLayout.Builder.obtain(text,0,text.length(),ink,209)
                .setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(false)
                .setMaxLines(maxLines).setEllipsize(TextUtils.TruncateAt.END).build();
        }while(size>=11 && (result.getHeight()>maxHeight ||
                result.getEllipsisCount(result.getLineCount()-1)>0));
        return result;
    }
    void message(String text){
        preview=null;
        layout=fit(text,16,3,61,Color.WHITE);
        player.view.invalidate();
    }
    void showCue(Long stamp){
        Long next=stamp==null?cues.firstKey():cues.higherKey(stamp);
        // Instrumental breaks have a timestamp but no words to preview.
        while(next!=null && "♪".equals(cues.get(next)))next=cues.higherKey(next);
        String current=stamp==null?"♪":cues.get(stamp);
        if(next==null){message(current);return;}
        layout=fit(current,16,2,36,Color.WHITE);
        preview=fit(cues.get(next),13,2,57-layout.getHeight(),0xbfffffff);
        player.view.invalidate();
    }
    void draw(Canvas c){
        player.view.label(c,source,169,33,10,64,false);
        if(player.spotlight)player.view.label(c,player.title,30,69,12,187,false);
        else player.view.label(c,player.title,20,54,12,205,false);
        if(layout==null)return;
        int height=layout.getHeight()+(preview==null?0:5+preview.getHeight());
        c.save();
        if(player.spotlight){c.translate(29,106-height*.46f);c.scale(.9f,.92f);}
        else c.translate(19,92-height/2f);
        layout.draw(c);
        if(preview!=null){
            c.translate(0,layout.getHeight()+5);
            preview.draw(c);
        }
        c.restore();
    }
    void refresh(){
        if(player.current==null){close();return;}
        if(player.track.equals(key)){if(!cues.isEmpty())advance();return;}
        key=player.track;
        int version=++generation;
        player.handler.removeCallbacks(tick);cues.clear();last=Long.MIN_VALUE;
        String title=player.title,artist=player.performer,id=key;
        long duration=player.duration;
        source="";
        String album=player.album;
        if(!player.embeddedLyrics.isEmpty()){
            TimedLyrics local=parse(player.embeddedLyrics,"Player");
            if(!local.lines.isEmpty()){load(local);return;}
        }
        TimedLyrics cached=TimedLyrics.cache().get(id);
        if(cached!=null){load(cached);return;}
        if(artist.isEmpty()){message("Artist details unavailable");return;}
        message("Finding synced lyrics…");
        Dashboard.pool.execute(()->{
            TimedLyrics result=null;
            try{
                JSONObject row=TrackData.match(title,artist,duration,true);
                if(row!=null)result=parse(row.optString("syncedLyrics",""),"LRCLIB");
            }catch(Exception ignored){}
            if(result==null || result.lines.isEmpty()){
                if(version!=generation)return;
                try{result=TimedLyrics.better(title,artist,album,duration);}catch(Exception ignored){}
            }
            TimedLyrics ready=result;
            if(ready!=null&&!ready.lines.isEmpty())TimedLyrics.cache().put(id,ready);
            player.handler.post(()->{if(version==generation)load(ready);});
        });
    }
    static TimedLyrics parse(String lrc,String name){
        TimedLyrics result=new TimedLyrics(name);
        Pattern stamp=Pattern.compile("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?\\]");
        for(String line:lrc.split("\\r\\n|[\\r\\n]")){
            Matcher m=stamp.matcher(line);
            String words=m.replaceAll("").trim();m.reset();
            while(m.find()){
                long t=60000L*Integer.parseInt(m.group(1))+1000L*Integer.parseInt(m.group(2));
                if(m.group(3)!=null)t+=Integer.parseInt((m.group(3)+"000").substring(0,3));
                result.lines.put(t,words.isEmpty()?"♪":words);
            }
        }
        return result;
    }
    void load(TimedLyrics data){
        if(data==null){message("Lyrics unavailable. Reopen to retry.");return;}
        cues.putAll(data.lines);
        source=data.source;
        if(cues.isEmpty()){message("No synced lyrics for this track");return;}
        advance();
    }
    void advance(){
        player.handler.removeCallbacks(tick);
        if(cues.isEmpty()||player.lyrics!=this)return;
        long pos=player.position();
        Long stamp=cues.floorKey(pos);
        long now=pos<0?-2:stamp==null?-1:stamp;
        if(now!=last){
            last=now;
            if(pos<0)message("Timing unavailable");else showCue(stamp);
        }
        if(player.playing && pos>=0){
            Long next=cues.higherKey(pos);
            float speed=player.state.getPlaybackSpeed();
            long wait=next==null || speed<=0?500:Math.round((next-pos)/speed);
            player.handler.postDelayed(tick,Math.min(500,Math.max(16,wait)));
        }
    }
}
