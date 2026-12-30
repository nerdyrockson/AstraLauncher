package com.gathin.tvhome;

import android.net.Uri;
import java.io.StringReader;
import java.util.*;
import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;

final class TimedLyrics {
    private static final class Cache {
        static final android.util.LruCache<String,TimedLyrics> INSTANCE=new android.util.LruCache<>(6);
    }
    static android.util.LruCache<String,TimedLyrics> cache(){ return Cache.INSTANCE; }
    final String source;
    final TreeMap<Long,String> lines=new TreeMap<>();
    TimedLyrics(String source){this.source=source;}
    static long millis(String time){
        if(time==null)return -1;
        try{
            if(time.endsWith("ms"))return Long.parseLong(time.substring(0,time.length()-2));
            if(time.endsWith("s"))time=time.substring(0,time.length()-1);
            double result=0;
            for(String part:time.split(":"))result=result*60+Double.parseDouble(part);
            return Math.round(result*1000);
        }catch(NumberFormatException e){return -1;}
    }
    static TimedLyrics better(String title,String artist,String album,long duration)throws Exception{
        Uri.Builder request=Uri.parse("https://api.betterlyrics.org/getLyrics").buildUpon()
            .appendQueryParameter("s",title).appendQueryParameter("a",artist);
        if(!album.isEmpty())request.appendQueryParameter("al",album);
        if(duration>0)request.appendQueryParameter("d",Long.toString(Math.round(duration/1000d)));
        JSONObject data=new JSONObject(new String(TrackData.fetch(request.build().toString(),1500000),"UTF-8"));
        String xml=data.optString("ttml","");
        TimedLyrics out=new TimedLyrics("Better Lyrics");
        if(xml.isEmpty()||xml.contains("<!DOCTYPE"))return out;
        XmlPullParser parser=android.util.Xml.newPullParser();
        parser.setInput(new StringReader(xml));
        StringBuilder text=null;
        long start=-1;
        for(int e=parser.next();e!=XmlPullParser.END_DOCUMENT;e=parser.next()){
            if(e==XmlPullParser.START_TAG){
                if("p".equals(parser.getName())){
                    text=new StringBuilder();start=millis(parser.getAttributeValue(null,"begin"));
                }else if(text!=null && start<0) start=millis(parser.getAttributeValue(null,"begin"));
            }else if(e==XmlPullParser.TEXT && text!=null)text.append(parser.getText());
            else if(e==XmlPullParser.END_TAG && "p".equals(parser.getName()) && text!=null){
                String line=text.toString().trim().replaceAll("\\s+"," ");
                if(start>=0&&!line.isEmpty())out.lines.put(start,line);
                text=null;
            }
        }
        return out;
    }
}
