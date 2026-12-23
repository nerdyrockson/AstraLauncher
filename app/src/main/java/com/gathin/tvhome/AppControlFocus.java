package com.gathin.tvhome;

import android.accessibilityservice.AccessibilityService;
import android.os.Handler;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Toast;

/** One short, user-requested focus change. Never activate a control. */
public final class AppControlFocus extends AccessibilityService {
    private static AppControlFocus active;
    private static final String SETTINGS="com.android.tv.settings";
    private final Handler handler=new Handler(android.os.Looper.getMainLooper());
    private String label;
    private int tries;
    private boolean scrolled;
    private final Runnable attempt=this::seek;
    @Override protected void onServiceConnected(){ active=this; }
    @Override public void onDestroy(){
        if(active==this)active=null;
        cancel();
        super.onDestroy();
    }
    private void cancel(){ handler.removeCallbacks(attempt); label=null; }
    @Override public void onInterrupt(){ cancel(); }
    static boolean request(String target){
        if(active==null)return false;
        active.cancel();
        active.label=target;
        active.tries=0;
        active.scrolled=false;
        active.handler.postDelayed(active.attempt,550);
        return true;
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent e){
        if(label!=null && SETTINGS.contentEquals(e.getPackageName())
                && "com.android.tv.settings.device.apps.AppManagementActivity".contentEquals(e.getClassName())){
            handler.removeCallbacks(attempt);
            handler.postDelayed(attempt,320);
        }
    }
    private void seek(){
        if(label==null)return;
        AccessibilityNodeInfo root=getRootInActiveWindow();
        if(root!=null && SETTINGS.equals(String.valueOf(root.getPackageName()))){
            for(AccessibilityNodeInfo text:root.findAccessibilityNodeInfosByText(label)){
                if(!label.equals(String.valueOf(text.getText())))continue;
                for(AccessibilityNodeInfo row=text;row!=null;row=row.getParent()){
                    if(!row.isFocusable())continue;
                    if(row.isEnabled() && (row.isFocused() || row.performAction(AccessibilityNodeInfo.ACTION_FOCUS))){
                        cancel();return;
                    }
                    break;
                }
            }
            if(!scrolled && tries>=1 && label.equals(getString(R.string.tile_cache))){
                for(AccessibilityNodeInfo row=root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);row!=null;row=row.getParent()){
                    if(row.isScrollable() && row.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)){
                        scrolled=true;break;
                    }
                }
            }
        }
        if(++tries<8)handler.postDelayed(attempt,240);
        else {
            Toast.makeText(this,"Look for "+label+" in App info",Toast.LENGTH_SHORT).show();
            cancel();
        }
    }
}
