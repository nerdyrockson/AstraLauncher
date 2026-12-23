package com.gathin.tvhome;

import android.content.Context;
import android.graphics.*;
import android.net.Uri;
import java.io.*;
import java.net.*;
import java.util.*;
import org.json.*;

final class TrackData {
    static final android.util.LruCache<String,Bitmap> art=new android.util.LruCache<>(6);

    static byte[] read(InputStream input,int limit) throws IOException {
        try(InputStream in=input;ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];
            for(int n;(n=in.read(buf))!=-1;){
                if(out.size()+n>limit)throw new IOException();
                out.write(buf,0,n);
            }
            return out.toByteArray();
        }
    }
    static byte[] fetch(String url,int limit)throws IOException{
        HttpURLConnection conn=(HttpURLConnection)new URL(url).openConnection();
        try{
            conn.setConnectTimeout(5000);conn.setReadTimeout(7000);
            conn.setRequestProperty("User-Agent","CleanYourTV-NowPlaying/1.0");
            return read(conn.getInputStream(),limit);
        }finally{conn.disconnect();}
    }
    static String norm(String text){
        return text.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]","");
    }
    static JSONObject match(String title,String artist,long duration,boolean lyrics)throws Exception{
        String url=lyrics?"https://lrclib.net/api/search?track_name="+Uri.encode(title)+"&artist_name="+Uri.encode(artist):
            "https://itunes.apple.com/search?entity=song&limit=12&term="+Uri.encode(artist+" "+title);
        String json=new String(fetch(url,2000000),"UTF-8");
        JSONArray rows=lyrics?new JSONArray(json):new JSONObject(json).getJSONArray("results");
        JSONObject best=null;double score=Double.MAX_VALUE;
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.getJSONObject(i);
            if(!norm(title).equals(norm(row.optString("trackName"))))continue;
            String a=norm(artist),b=norm(row.optString("artistName"));
            if(b.isEmpty()||a.isEmpty()||!(a.equals(b)||a.startsWith(b)||b.startsWith(a)))continue;
            if(lyrics && (row.isNull("syncedLyrics")||row.optString("syncedLyrics").trim().isEmpty()))continue;
            double seconds=lyrics?row.optDouble("duration",0):row.optDouble("trackTimeMillis",0)/1000;
            double delta=duration>0 && seconds>0?Math.abs(duration/1000d-seconds):0;
            if(lyrics && delta>12)continue;
            double rank=delta+(a.equals(b)?0:5);
            if(rank<score){score=rank;best=row;}
        }
        return best;
    }
    static Bitmap decode(byte[] bytes){
        BitmapFactory.Options opts=new BitmapFactory.Options();
        opts.inSampleSize=1;opts.inJustDecodeBounds=true;
        BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
        while(Math.max(opts.outWidth,opts.outHeight)/opts.inSampleSize>512)opts.inSampleSize*=2;
        opts.inJustDecodeBounds=false;
        return BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
    }
    static Bitmap artwork(Context ctx,Uri uri,String title,String artist,long duration){
        if(uri!=null)try{
            byte[] bytes=null;
            if("content".equals(uri.getScheme())||"android.resource".equals(uri.getScheme()))
                bytes=read(ctx.getContentResolver().openInputStream(uri),5000000);
            else if("https".equals(uri.getScheme()))bytes=fetch(uri.toString(),5000000);
            if(bytes!=null){Bitmap bitmap=decode(bytes);if(bitmap!=null)return bitmap;}
        }catch(Exception ignored){}
        if(!artist.isEmpty())try{
            JSONObject song=match(title,artist,duration,false);
            if(song!=null){
                String link=song.getString("artworkUrl100").replace("100x100bb","300x300bb");
                if(link.startsWith("https://"))return decode(fetch(link,2000000));
            }
        }catch(Exception ignored){}
        return null;
    }
}

