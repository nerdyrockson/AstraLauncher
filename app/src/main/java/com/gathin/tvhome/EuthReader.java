package com.gathin.tvhome;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Only the last visible row. No storage, screenshots, background polling or networking. */
public final class EuthReader extends AccessibilityService {
    private static final long TTL=600_000L;
    private static volatile List<Card> visible=Collections.emptyList();
    private static volatile long expires;
    private static String requested;
    private static long requestUntil;
    static WeakReference<Dashboard> dashboard=new WeakReference<>(null);
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable expire=EuthReader::clear;
    private boolean queued;
    private final Runnable scan=()->{queued=false;readRow();};
    private static final class Card {
        final String title,time;
        Card(String title,String time){this.title=title;this.time=time;}
    }

    static void requestFocus(String title){
        requested=title;
        requestUntil=SystemClock.elapsedRealtime()+5000;
    }
    static void append(Dashboard.Feed feed){
        if(feed==null || !feed.next.isEmpty() || !feed.previews.isEmpty()
                || SystemClock.elapsedRealtime()>=expires)return;
        for(Card c:visible){
            Dashboard.Item item=new Dashboard.Item();
            item.title=c.title;
            item.pkg=Dashboard.EUTH;
            item.sub=c.time.isEmpty()?"Continue Watching":c.time;
            item.uri=item.art="";
            item.fromReader=true;
            feed.previews.add(item);
        }
    }
    private static void clear(){
        visible=Collections.emptyList();
        expires=0;
        requested=null;
        Dashboard view=dashboard.get();
        if(view!=null)view.clearReader();
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent e){
        if(Dashboard.EUTH.equals(e.getPackageName()) && !queued){queued=true;handler.postDelayed(scan,250);}
    }
    private static String remaining(AccessibilityNodeInfo node,int depth){
        CharSequence text=node.getText();
        if(text!=null && text.toString().matches("(?i)[0-9 hmin:]+ left"))return text.toString();
        if(depth<6)for(int i=0;i<node.getChildCount();i++){
            AccessibilityNodeInfo child=node.getChild(i);
            if(child==null)continue;
            String value=remaining(child,depth+1);
            if(!value.isEmpty())return value;
        }
        return "";
    }
    private void readRow(){
        AccessibilityNodeInfo root=getRootInActiveWindow();
        if(root==null || !Dashboard.EUTH.equals(root.getPackageName()))return;
        readSection(root,0);
    }
    // Compose virtual nodes may be enumerable without supporting a platform text query.
    private boolean readSection(AccessibilityNodeInfo parent,int depth){
        if(depth>14)return false;
        int count=parent.getChildCount();
        for(int i=0;i<count;i++){
            AccessibilityNodeInfo heading=parent.getChild(i);
            if(heading==null || !heading.isVisibleToUser())continue;
            CharSequence label=heading.getText();
            if(label==null || !"Continue Watching".contentEquals(label) || i+1>=count)continue;
            AccessibilityNodeInfo row=parent.getChild(i+1);
            if(row==null || !row.isVisibleToUser())return true;
            readCards(row);
            return true;
        }
        for(int i=0;i<count;i++){
            AccessibilityNodeInfo node=parent.getChild(i);
            if(node!=null && node.isVisibleToUser() && node.getChildCount()>0 && readSection(node,depth+1))return true;
        }
        return false;
    }
    private void readCards(AccessibilityNodeInfo row){
        ArrayList<Card> cards=new ArrayList<>();
        for(int j=0;j<row.getChildCount();j++){
            AccessibilityNodeInfo card=row.getChild(j);
            if(card==null || !card.isVisibleToUser() || !card.isFocusable())continue;
            for(int k=0;k<card.getChildCount();k++){
                AccessibilityNodeInfo image=card.getChild(k);
                if(image==null || !image.isVisibleToUser() || image.getContentDescription()==null)continue;
                String title=image.getContentDescription().toString().trim();
                if(title.isEmpty() || title.length()>300)continue;
                cards.add(card.isFocused()?0:cards.size(),new Card(title,remaining(card,0)));
                if(title.equals(requested) && SystemClock.elapsedRealtime()<requestUntil){
                    requested=null;
                    if(!card.isFocused())card.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
                }
                break;
            }
        }
        if(!cards.isEmpty()){
            visible=cards;
            expires=SystemClock.elapsedRealtime()+TTL;
            handler.removeCallbacks(expire);
            handler.postDelayed(expire,TTL);
        }
    }
    @Override public void onInterrupt(){queued=false;handler.removeCallbacksAndMessages(null);clear();}
    @Override public boolean onUnbind(Intent intent){onInterrupt();return super.onUnbind(intent);}
    @Override public void onDestroy(){onInterrupt();super.onDestroy();}
}
