package com.gathin.tvhome;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.view.*;
import java.util.*;
import java.util.concurrent.*;
import java.net.*;
import java.io.*;

// Created in code with runtime dependencies, never inflated from XML.
@android.annotation.SuppressLint("ViewConstructor")
final class Dashboard extends View {
    private final RectF watchBounds = new RectF();
    private final Rect watchCrop = new Rect();
    private final Path watchClip = new Path();

    static final String APP="com.nuvio.tv";
    static final ExecutorService pool=Executors.newFixedThreadPool(3);
    static final android.util.LruCache<String,Bitmap> images=new android.util.LruCache<>(12);
    final TextPaint p=new TextPaint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    final Typeface bold=getResources().getFont(R.font.outfit_medium);
    final Typeface body=getResources().getFont(R.font.outfit_regular);
    final Set<String> pending=new HashSet<>();
    final Activity host;
    private final Liquid selector=new Liquid(Liquid.FOCUS);
    final Liquid leftLens=new Liquid(Liquid.SHELF), rightLens=new Liquid(Liquid.SHELF);
    final boolean liquid;
    static final String SPOTLIGHT="continue_spotlight";
    final boolean spotlight,studio,split;
    final Shader fade=new LinearGradient(0,82,0,205,new int[]{0x00040a16,0x99040a16,0xfa040a16},
            new float[]{0,.53f,1},Shader.TileMode.CLAMP);
    final RectF artRect=new RectF();
    final Rect artCrop=new Rect();
    final Path artClip=new Path();

    ArrayList<Item> items=new ArrayList<>();
    int index,first,version;
    final WidgetIcons headers;
    final NowPlaying media;
    boolean mediaFocus;
    boolean loaded;
    private final boolean animatePaging;
    private final android.animation.ValueAnimator page = android.animation.ValueAnimator.ofFloat(1f,0f);
    private float offset;
    private int direction;
    private long lastMove;

    Dashboard(Activity a, boolean animatePaging){
        super(a);host=a;
        this.animatePaging=animatePaging;
        page.setInterpolator(Motion.GLIDE);
        page.addUpdateListener(anim -> {
            offset=direction*(1f-anim.getAnimatedFraction());
            invalidate();
        });
        WidgetStyle style=WidgetStyle.read(a.getSharedPreferences(Config.SETTINGS_NAME,0),SPOTLIGHT);
        split=style==WidgetStyle.SPLIT;
        spotlight=split || style==WidgetStyle.SPOTLIGHT;
        studio=style==WidgetStyle.STUDIO;
        headers=new WidgetIcons(IconPack.read(a));media=new NowPlaying(this);liquid=Liquid.active(a);setFocusable(true);setContentDescription("Nuvio Continue Watching");

    }
    static String value(Cursor c,String key){
        int i=c.getColumnIndex(key);return i<0||c.isNull(i)?"":c.getString(i);
    }
    static long number(Cursor c,String k){try{return Long.parseLong(value(c,k));}catch(Exception e){return 0;}}
    static class Item{
        String title,uri,art,sub;long duration,position,weight;
        Item(Cursor c){
            title=value(c,"title");uri=value(c,"intent_uri");art=value(c,"poster_art_uri");
            duration=number(c,"duration_millis");position=number(c,"last_playback_position_millis");weight=number(c,"weight");
            String season=value(c,"season_display_number"),ep=value(c,"episode_display_number");
            sub=ep.isEmpty()?"Movie":"S"+season+" · E"+ep;
        }
    }
    static final String SOURCE="continue_source";
    String source="";
    String sourceLabel="Nuvio";
    static final class Feed {
        final String pkg,name;
        boolean recognized;
        long recent;
        final ArrayList<Item> previews=new ArrayList<>(),next=new ArrayList<>();
        Feed(String pkg,String name){
            this.pkg=pkg;this.name=name;
            recognized=(pkg+" "+name).toLowerCase(Locale.ROOT).contains("nuvio");
        }
        ArrayList<Item> rows(){return previews.isEmpty()?next:previews;}
    }
    static Cursor read(Context ctx,String table){
        return ctx.getContentResolver().query(Uri.parse("content://android.media.tv/"+table),null,null,null,null);
    }
    static List<Feed> feeds(Context ctx){
        Map<String,Feed> apps=new HashMap<>();
        android.content.pm.PackageManager pm=ctx.getPackageManager();
        for(String category:new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER,Intent.CATEGORY_LAUNCHER}){
            for(android.content.pm.ResolveInfo info:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(category),0)){
                String pkg=info.activityInfo.packageName;
                if(!apps.containsKey(pkg))apps.put(pkg,new Feed(pkg,info.loadLabel(pm).toString()));
            }
        }
        Map<Long,Feed> channels=new HashMap<>();
        try(Cursor c=read(ctx,"channel")){
            while(c!=null && c.moveToNext()){
                Feed f=apps.get(value(c,"package_name"));
                if(f==null)continue;
                String id=value(c,"internal_provider_id").toLowerCase(Locale.ROOT);
                String title=value(c,"display_name").toLowerCase(Locale.ROOT);
                if(id.contains("nuvio") || title.contains("nuvio"))f.recognized=true;
                String key=(id+" "+title).replaceAll("[^a-z0-9]","");
                if(key.contains("continuewatching") || title.contains("continua a guardare"))
                    channels.put(number(c,"_id"),f);
            }
        }catch(Exception e){android.util.Log.w("NuvioRow","Channels unavailable",e);}
        if(!channels.isEmpty())try(Cursor c=read(ctx,"preview_program")){
            while(c!=null && c.moveToNext()){
                Feed f=channels.get(number(c,"channel_id"));
                if(f!=null && f.pkg.equals(value(c,"package_name")) && !value(c,"title").isEmpty())
                    f.previews.add(new Item(c));
            }
        }catch(Exception e){android.util.Log.w("NuvioRow","Previews unavailable",e);}
        try(Cursor c=read(ctx,"watch_next_program")){
            while(c!=null && c.moveToNext()){
                Feed f=apps.get(value(c,"package_name"));
                if(f==null || value(c,"title").isEmpty())continue;
                f.next.add(new Item(c));
                f.recent=Math.max(f.recent,number(c,"last_engagement_time_utc_millis"));
            }
        }catch(Exception e){android.util.Log.w("NuvioRow","Watch Next unavailable",e);}
        List<Feed> list=new ArrayList<>();
        for(Feed f:apps.values())if(f.recognized || !f.rows().isEmpty()){
            f.previews.sort((a,b)->Long.compare(b.weight,a.weight));
            list.add(f);
        }
        list.sort(Comparator.comparing((Feed f)->!f.recognized)
            .thenComparing(f->f.rows().isEmpty())
            .thenComparing((a,b)->Long.compare(b.recent,a.recent))
            .thenComparing(f->!APP.equals(f.pkg)).thenComparing(f->f.pkg));
        return list;
    }
    static Feed choose(List<Feed> feeds,String pinned){
        for(Feed f:feeds)if(f.pkg.equals(pinned))return f;
        if(!pinned.isEmpty())return null;
        for(Feed f:feeds)if(f.recognized)return f;
        return null;
    }
    void refresh(){
        media.start();
        int token=++version;
        pool.execute(()->{
            String pinned=host.getSharedPreferences(Config.SETTINGS_NAME,0).getString(SOURCE,"");
            Feed feed=choose(feeds(host),pinned);
            ArrayList<Item> result=feed==null?new ArrayList<>():feed.rows();
            post(()->{
                if(token!=version)return;
                String pkg=feed==null?"":feed.pkg;
                if(!source.equals(pkg))index=first=0;
                source=pkg;
                sourceLabel=feed==null?"":feed.name;
                items=result;loaded=true;index=Math.max(0,Math.min(index,items.size()-1));first=Math.max(0,Math.min(first,index));
                display();
            });
        });
    }
    String emptyLabel(){
        return source.isEmpty()?"Choose Continue Watching source":"Open "+sourceLabel;
    }
    void display(){
        if(index<first)first=index;
        if(index>=first+3)first=index-2;
        first=Math.min(first,Math.max(0,items.size()-3));
        if(!mediaFocus)setContentDescription(items.isEmpty()?emptyLabel():"Continue Watching, "+items.get(index).title);
        invalidate();
        for(int offset=0;offset<Math.min(3,items.size());offset++){
            int i=spotlight?(index+offset)%items.size():first+offset;
            String url=items.get(i).art;
            if(url.isEmpty()||images.get(url)!=null||!pending.add(url))continue;
            pool.execute(()->{
                HttpURLConnection con=null;
                try{
                    URL u=new URL(url.replace("/t/p/original/","/t/p/w500/"));
                    if(!"https".equals(u.getProtocol())||!"image.tmdb.org".equals(u.getHost()))return;
                    con=(HttpURLConnection)u.openConnection();con.setConnectTimeout(5000);con.setReadTimeout(6000);
                    BitmapFactory.Options opts=new BitmapFactory.Options();opts.inPreferredConfig=Bitmap.Config.RGB_565;
                    try(InputStream in=con.getInputStream()){
                        Bitmap b=BitmapFactory.decodeStream(in,null,opts);if(b!=null)images.put(url,b);
                    }
                }catch(Exception ignored){}finally{
                    if(con!=null)con.disconnect();
                    post(()->{pending.remove(url);invalidate();});
                }
            });
        }
    }
    boolean handle(int k){
        if(mediaFocus)return media.key(k);
        if(k==KeyEvent.KEYCODE_DPAD_LEFT || k==KeyEvent.KEYCODE_DPAD_RIGHT){
            int count=items.size();
            if(count<2)return true;
            int step=k==KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1;
            if(spotlight && animatePaging){
                long now=SystemClock.uptimeMillis();
                page.cancel();
                direction=step;
                page.setDuration(now-lastMove<155 ? 95 : 195);
                lastMove=now;
                page.start();
            }
            index=(index+step+count)%count;
            display();
            return true;
        }
        if(k!=23&&k!=66&&k!=KeyEvent.KEYCODE_BUTTON_A)return false;
        if(source.isEmpty()){
            host.startActivity(new Intent(host,LauncherSettingsActivity.class));
            return true;
        }
        try{
            Intent i=Intent.parseUri(items.get(index).uri,Intent.URI_INTENT_SCHEME);
            if(i.getComponent()!=null&&!source.equals(i.getComponent().getPackageName()))throw new IllegalArgumentException();
            i.setSelector(null);i.setPackage(source);host.startActivity(i);
        }catch(Exception e){
            Intent i=host.getPackageManager().getLeanbackLaunchIntentForPackage(source);
            if(i==null)i=host.getPackageManager().getLaunchIntentForPackage(source);
            if(i!=null)try{host.startActivity(i);}catch(ActivityNotFoundException ignored){refresh();}
        }
        return true;
    }
    void box(Canvas c,float x,float y,float w,float h,float r,int color){
        p.setColor(color);c.drawRoundRect(x,y,x+w,y+h,r,r,p);
    }
    void panel(Canvas c,float x,float w){
        (x<2?leftLens:rightLens).panel(c,this,x,2,w,218,getWidth()/848f,liquid);
    }
    void label(Canvas c,String s,float x,float y,float size,float width,boolean strong){
        p.setTextSize(size);p.setTypeface(strong?bold:body);p.setColor(strong?Color.WHITE:0xfff0f3fa);
        c.drawText(TextUtils.ellipsize(s,p,width,TextUtils.TruncateAt.END).toString(),x,y,p);
    }
    void focusPanel(boolean left){
        mediaFocus=left;
        if(left){media.button=1;media.describe();invalidate();}
        else display();
        requestFocus();
    }
    void artwork(Canvas c,Item item,float x,float y,float width,float height,float radius,boolean hero){
        artRect.set(x,y,x+width,y+height);
        artClip.rewind();artClip.addRoundRect(artRect,radius,radius,Path.Direction.CW);
        c.save();c.clipPath(artClip);
        c.drawColor(0x70051122);
        Bitmap art=images.get(item.art);
        if(art!=null){
            float scale=Math.max(width/art.getWidth(),height/art.getHeight());
            int dx=(int)((art.getWidth()-width/scale)*.5f),dy=(int)((art.getHeight()-height/scale)*.5f);
            artCrop.set(dx,dy,art.getWidth()-dx,art.getHeight()-dy);
            p.setColor(Color.WHITE);c.drawBitmap(art,artCrop,artRect,p);
        }
        if(hero){
            p.setColor(Color.WHITE);p.setShader(fade);c.drawRect(artRect,p);p.setShader(null);
        }
        c.restore();
    }
    void progressBar(Canvas c,Item item,int x,int y,int width){
        if(item.duration<=0)return;
        box(c,x,y,width,4,2,0x50ffffff);
        box(c,x,y,width*Math.max(0,Math.min(1,item.position/(float)item.duration)),4,2,0xfff4f9ff);
    }
    void drawStudio(Canvas c){
        int n=items.size(),count=Math.min(3,n),width=(553/count)-12;
        label(c,(index+1)+" / "+n,769,32,13,65,false);
        for(int k=0;k<count;k++){
            Item item=items.get(first+k);
            int x=286+k*(width+12);
            artwork(c,item,x,50,width,154,15,true);
            if(hasFocus()&&!mediaFocus&&first+k==index)
                selector.render(c,x-3,47,x+width+3,207,18,1);
            if(item.duration>item.position){
                String left=((item.duration-item.position+59999)/60000)+"m left";
                box(c,x+10,60,67,22,11,0xb0081424);
                label(c,left,x+19,75,11,53,true);
            }
            p.setTypeface(bold);p.setTextSize(15);
            String title=item.title;
            int fit=p.breakText(title,true,width-24,null);
            if(fit<title.length()){
                int split=title.lastIndexOf(' ',fit);
                if(split>0){
                    label(c,title.substring(0,split),x+12,136,15,width-24,true);
                    title=title.substring(split+1);
                }
            }
            label(c,title,x+12,154,15,width-24,true);
            label(c,item.sub,x+12,175,13,width-24,false);
            progressBar(c,item,x+12,187,width-24);
        }
    }
    // Keep contrast over bright artwork without a second image or per-frame blur.
    private final Shader cinema=new LinearGradient(0,4,0,218,
            new int[]{0xd009101d,0x3409101d,0x0809101d,0xe809101d,0xf509101d},
            new float[]{0,.26f,.39f,.79f,1},Shader.TileMode.CLAMP);
    private final Shader queueShade=new LinearGradient(0,0,0,94,
            new int[]{0x0807101e,0x9907101e,0xf807101e},new float[]{0,.36f,1},Shader.TileMode.CLAMP);
    private void poster(Canvas c,Item item,int x,int y,int width,int height,int radius,Shader shade){
        c.save();
        c.translate(0,y);
        if(offset!=0){
            artRect.set(x,0,x+width,height);
            artClip.rewind();
            artClip.addRoundRect(artRect,radius,radius,Path.Direction.CW);
            c.clipPath(artClip);
            float bleed=width*.045f*Math.abs(offset);
            artwork(c,item,x-bleed+width*.04f*offset,-bleed*.55f,
                    width+2*bleed,height+bleed*1.1f,0,false);
        }else artwork(c,item,x,0,width,height,radius,false);
        p.setColor(Color.WHITE);
        p.setShader(shade);
        c.drawRoundRect(x,0,x+width,height,radius,radius,p);
        p.setShader(null);
        c.restore();
    }
    private final Shader sideFade=new LinearGradient(271,0,844,0,
            new int[]{0xff090e19,0xff090e19,0xb0090e19,0x10090e19,0x20090e19},
            new float[]{0,.30f,.50f,.76f,1},Shader.TileMode.CLAMP);
    private final Shader footFade=new LinearGradient(0,115,0,217,
            0x00080c16,0xd0080c16,Shader.TileMode.CLAMP);
    private final Path playMark=new Path();
    void drawSpotlight(Canvas c){
        if(split){drawSplit(c);return;}
        Item hero=items.get(index);
        int n=items.size();
        // Keep the landscape image at its natural aspect and fade its left seam into the caption.
        poster(c,hero,438,5,406,212,21,footFade);
        p.setShader(sideFade);
        c.drawRoundRect(271,5,844,217,21,21,p);
        p.setShader(null);
        if(hasFocus()&&!mediaFocus)selector.render(c,269,3,846,219,23,1);
        c.save();
        c.translate(10*offset,0);
        p.setTypeface(bold);p.setTextSize(26);
        String title=hero.title;
        int fit=p.breakText(title,true,296,null);
        if(fit<title.length()){
            int space=title.lastIndexOf(' ',fit);
            if(space>0){
                label(c,title.substring(0,space),290,79,26,296,true);
                title=title.substring(space+1);
            }
        }
        label(c,title,290,108,26,296,true);
        String detail=hero.sub;
        if(hero.duration>hero.position)detail+="  ·  "+((hero.duration-hero.position+59999)/60000)+" min left";
        label(c,detail,291,131,14,290,false);
        c.restore();
        box(c,291,153,34,34,17,0xfaffffff);
        playMark.rewind();playMark.moveTo(304,163);playMark.lineTo(315,170);
        playMark.lineTo(304,177);playMark.close();
        p.setColor(0xff101521);c.drawPath(playMark,p);
        label(c,hero.position>0?"Resume":"Play",335,175,16,112,true);
        progressBar(c,hero,292,198,274);
        if(n==1)return;
        box(c,766,16,65,24,12,0x99080c16);
        String count=(index+1)+" / "+n;
        p.setTypeface(bold);p.setTextSize(13);
        label(c,count,798-p.measureText(count)/2,33,13,62,true);
        for(int k=1;k<Math.min(n,3);k++){
            int x=832-(Math.min(n,3)-k)*102;
            Item next=items.get((index+k)%n);
            box(c,x-1,147,97,56,10,0x90ffffff);
            artwork(c,next,x,148,95,54,9,false);
            progressBar(c,next,x+6,193,83);
        }
    }
    void drawSplit(Canvas c){
        int n=items.size(),width=n==1?573:355;
        Item hero=items.get(index);
        // Keep the frame still. Move the artwork under it and let the caption follow.
        poster(c,hero,271,5,width,212,21,cinema);
        if(hasFocus()&&!mediaFocus)selector.render(c,269,3,273+width,219,23,1);
        c.save();
        c.translate(12*offset,0);
        label(c,hero.title,289,159,23,width-36,true);
        String detail=hero.sub;
        if(hero.duration>hero.position)detail+="  ·  "+((hero.duration-hero.position+59999)/60000)+" min left";
        label(c,detail,290,181,14,width-38,false);
        c.restore();
        progressBar(c,hero,290,193,width-38);
        if(n==1)return;
        String position=(index+1)+" / "+n;
        box(c,545,15,66,25,12.5f,0x99081322);
        p.setTextSize(13);p.setTypeface(bold);
        label(c,position,578-p.measureText(position)/2,32,13,64,true);
        if(n==2){
            Item next=items.get((index+1)%n);
            label(c,"Up next",646,34,18,176,true);
            artwork(c,next,636,47,200,105,14,false);
            label(c,next.title,643,175,16,186,true);
            label(c,next.sub,643,195,13,186,false);
            progressBar(c,next,646,139,180);
            return;
        }
        for(int k=1;k<Math.min(n,3);k++){
            Item item=items.get((index+k)%n);
            int y=12+(k-1)*102;
            poster(c,item,636,y,200,94,15,queueShade);
            label(c,item.title,648,y+55,15,176,true);
            label(c,item.sub,648,y+73,13,176,false);
            progressBar(c,item,648,y+81,176);
        }

    }
    @Override public void onVisibilityAggregated(boolean visible){
        super.onVisibilityAggregated(visible);
        if(!visible && page!=null){page.cancel();offset=0;}
        if(!visible && media!=null)media.spin.pause();
        if(visible && studio)invalidate();
    }
    @Override protected void onDraw(Canvas c){
        c.scale(getWidth()/848f,getHeight()/222f);
        panel(c,1,245);panel(c,268,579);
        media.draw(c);
        if(spotlight && !items.isEmpty())drawSpotlight(c);
        headers.draw(c,false);
        label(c,"Continue Watching",316,34,19,358,true);
        if(items.isEmpty()){label(c,loaded?emptyLabel():"Loading Nuvio…",291,116,17,460,true);}
        if(studio && !items.isEmpty()){drawStudio(c);return;}
        if(spotlight && !items.isEmpty())return;
        if(hasFocus()&&!mediaFocus&&!items.isEmpty())label(c,(index+1)+" / "+items.size(),771,33,13,65,false);
        for(int i=first;i<Math.min(items.size(),first+3);i++){
            Item a=items.get(i);int x=286+185*(i-first);
            RectF dst=watchBounds; dst.set(x,51,x+172,148);
            box(c,x,51,172,97,11,0x70051122);
            Bitmap b=images.get(a.art);
            if(b!=null){
                float scale=Math.max(172f/b.getWidth(),97f/b.getHeight());
                int w=(int)(86/scale),h=(int)(48.5f/scale),cx=b.getWidth()/2,cy=b.getHeight()/2;
                Path clip=watchClip;clip.rewind();clip.addRoundRect(dst,11,11,Path.Direction.CW);
                c.save();c.clipPath(clip);p.setColor(Color.WHITE);
                watchCrop.set(cx-w,cy-h,cx+w,cy+h);
                c.drawBitmap(b,watchCrop,dst,p);c.restore();
            }
            if(hasFocus()&&!mediaFocus&&i==index) selector.render(c,x-3,48,x+175,151,14,1);
            box(c,x+8,137,156,4,2,0xaa122033);
            if(a.duration>0)box(c,x+8,137,156*Math.min(1,a.position/(float)a.duration),4,2,0xff8df2dd);
            label(c,a.title,x+1,174,15,171,true);
            label(c,a.sub,x+1,196,13,83,false);
            if(a.duration>a.position){
                String left=((a.duration-a.position+59999)/60000)+"m left";
                label(c,left,x+91,196,12,83,false);
            }
        }
    }
}
