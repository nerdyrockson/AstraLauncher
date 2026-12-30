package com.gathin.tvhome;

import android.Manifest;
import android.annotation.SuppressLint;
import android.bluetooth.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;
import android.provider.Settings;
import android.widget.*;
import android.media.MediaRouter;
import android.view.InputDevice;
import java.util.*;

// Constructed in code only. Listing and scanning check permissions first.
@SuppressLint({"MissingPermission","ViewConstructor"})
final class BluetoothPane extends LinearLayout {
    static final int ACCESS=6182;
    private final MainActivity host;
    private final ControlCenter panel;
    private final BluetoothAdapter adapter;
    private final Runnable back;
    private final Set<BluetoothDevice> found=new LinkedHashSet<>();
    private boolean registered,scanning;
    private TextView status,scan;
    private LinearLayout results;
    private final String[] permissions=Build.VERSION.SDK_INT>=31
            ?new String[]{Manifest.permission.BLUETOOTH_CONNECT,Manifest.permission.BLUETOOTH_SCAN}
            :new String[]{Manifest.permission.ACCESS_FINE_LOCATION};

    BluetoothPane(MainActivity host,ControlCenter panel,Runnable back){
        super(host);
        this.host=host;this.panel=panel;this.back=back;
        setOrientation(VERTICAL);
        BluetoothManager manager=host.getSystemService(BluetoothManager.class);
        adapter=manager==null?null:manager.getAdapter();
    }
    private boolean allowed(){
        for(String p:permissions)if(host.checkSelfPermission(p)!=PackageManager.PERMISSION_GRANTED)return false;
        return true;
    }
    private void note(String value){
        TextView t=panel.text(value,14);t.setTextColor(0xd0ffffff);
        addView(t,-1,panel.dp(33));
    }
    private TextView row(LinearLayout parent,String name,Runnable action){
        TextView t=panel.text(name,15);
        panel.button(t,action,false,14);
        t.setPaddingRelative(panel.dp(14),0,panel.dp(14),0);
        LayoutParams lp=new LayoutParams(-1,panel.dp(43));lp.topMargin=panel.dp(6);
        parent.addView(t,lp);return t;
    }
    private void system(Intent intent){
        if(intent.resolveActivity(host.getPackageManager())==null)intent=new Intent(Settings.ACTION_SETTINGS);
        try{host.startActivity(intent);}catch(RuntimeException e){
            Toast.makeText(host,"Unavailable on this TV",Toast.LENGTH_SHORT).show();
        }
    }
    void display(){
        stop();
        removeAllViews();
        found.clear();
        pairedRows.clear();
        TextView exit=row(this,"‹   Control Center",back);
        if(adapter==null){note("Bluetooth unavailable on this TV");exit.requestFocus();return;}
        if(!allowed()){
            note(Build.VERSION.SDK_INT>=31?"Allow nearby devices to find accessories.":"Allow location to find Bluetooth devices.");
            row(this,"Allow access",()->host.requestPermissions(permissions,ACCESS)).requestFocus();
            row(this,"App permissions",()->system(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    android.net.Uri.parse("package:"+host.getPackageName()))));
            return;
        }
        try{
            if(!adapter.isEnabled()){
                note("Bluetooth is off");
                row(this,"Turn on Bluetooth",()->system(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))).requestFocus();
                return;
            }
            IntentFilter filter=new IntentFilter(BluetoothDevice.ACTION_FOUND);
            filter.addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED);
            filter.addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED);
            filter.addAction(BluetoothDevice.ACTION_ACL_CONNECTED);
            filter.addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED);
            filter.addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED);
            filter.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
            if(Build.VERSION.SDK_INT>=33)host.registerReceiver(events,filter,Context.RECEIVER_EXPORTED);
            else host.registerReceiver(events,filter);
            registered=true;
            scan=row(this,"Search for accessories",this::toggleScan);
            scan.setCompoundDrawablesRelative(SettingsSidebar.badge(host,panel.dp(26),0xff2785ff,ControlCenter.BT),null,null,null);
            scan.setCompoundDrawablePadding(panel.dp(10));
            scan.requestFocus();
            status=panel.text("Put the accessory in pairing mode.",14);
            addView(status,-1,panel.dp(35));
            results=new LinearLayout(host);results.setOrientation(VERTICAL);
            addView(results,-1,-2);
            Set<BluetoothDevice> paired=adapter.getBondedDevices();
            note("Paired devices  ·  "+paired.size());
            for(BluetoothDevice device:paired){
                TextView item=row(this,label(device),()->connect(device));
                pairedRows.put(device,item);
                refresh(device);
            }
            Intent pairing=new Intent("com.google.android.intent.action.CONNECT_INPUT").setPackage("com.android.tv.settings");
            if(pairing.resolveActivity(host.getPackageManager())!=null)
                row(this,"Pair using Android TV",()->system(pairing));
            row(this,"Manage in Android settings",()->system(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)));
        }catch(SecurityException unavailable){note("Check Bluetooth permissions in Android settings.");exit.requestFocus();}
    }
    private final Map<BluetoothDevice,TextView> pairedRows=new LinkedHashMap<>();
    private final Set<BluetoothDevice> linked=new HashSet<>();

    // Only offer routes explicitly exposed by the platform. Pairing alone is not a connection.
    private MediaRouter.RouteInfo audioRoute(BluetoothDevice device){
        MediaRouter router=host.getSystemService(MediaRouter.class);
        if(router==null)return null;
        MediaRouter.RouteInfo match=null;
        for(int i=0;i<router.getRouteCount();i++){
            MediaRouter.RouteInfo r=router.getRouteAt(i);
            if(r.getDeviceType()!=MediaRouter.RouteInfo.DEVICE_TYPE_BLUETOOTH || !r.isEnabled()
                    || (r.getSupportedTypes()&MediaRouter.ROUTE_TYPE_LIVE_AUDIO)==0
                    || !label(device).contentEquals(r.getName()))continue;
            if(match!=null)return null;
            match=r;
        }
        return match;
    }
    private boolean connected(BluetoothDevice device){
        if(linked.contains(device))return true;
        for(int id:InputDevice.getDeviceIds()){
            InputDevice input=InputDevice.getDevice(id);
            if(input!=null && !input.isVirtual() && label(device).equalsIgnoreCase(input.getName()))return true;
        }
        try{
            if(host.getSystemService(BluetoothManager.class).getConnectionState(device,BluetoothProfile.GATT)
                    ==BluetoothProfile.STATE_CONNECTED)return true;
        }catch(RuntimeException ignored){}
        return false;
    }
    private void refresh(BluetoothDevice device){
        TextView item=pairedRows.get(device);
        if(item==null)return;
        MediaRouter.RouteInfo route=audioRoute(device);
        String action;
        if(route!=null)action=host.getSystemService(MediaRouter.class).getSelectedRoute(
                MediaRouter.ROUTE_TYPE_LIVE_AUDIO)==route?"Active audio":"Use for audio";
        else action=connected(device)?"Connected":"Connection options";
        item.setText(getContext().getString(R.string.setting_pair, label(device), action));
    }
    private void connect(BluetoothDevice device){
        cancel();
        try{
            MediaRouter.RouteInfo route=audioRoute(device);
            if(route!=null){
                host.getSystemService(MediaRouter.class).selectRoute(MediaRouter.ROUTE_TYPE_LIVE_AUDIO,route);
                status.setText(R.string.status_audio_output_requested);
                for(BluetoothDevice d:pairedRows.keySet())refresh(d);
                return;
            }
            if(connected(device)){status.setText(R.string.status_already_connected);return;}
            status.setText(R.string.status_select_the_accessory_in_remotes_accessories);
            system(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
        }catch(RuntimeException unavailable){status.setText(R.string.status_use_android_settings_to_reconnect);}
    }
    private String label(BluetoothDevice device){
        String name=device.getName();
        return name==null||name.trim().isEmpty()?"Bluetooth accessory":name;
    }
    private void toggleScan(){
        try{
            if(scanning){cancel();status.setText(R.string.status_search_stopped);return;}
            found.clear();results.removeAllViews();
            scanning=adapter.startDiscovery();
            if(scanning){
                scan.setText(R.string.status_stop_searching);
                status.setText(R.string.status_searching_for_nearby_accessories);
                postDelayed(timeout,20000);
            }else status.setText(R.string.status_search_unavailable_try_android_settings);
        }catch(SecurityException e){status.setText(R.string.status_nearby_devices_access_required);}
    }
    private final Runnable timeout=this::finishScan;
    private void finishScan(){
        if(!scanning)return;
        cancel();
        status.setText(found.isEmpty()?"No accessories found. Try pairing mode.":"Nearby accessories  ·  "+found.size());
    }
    private void cancel(){
        removeCallbacks(timeout);
        if(!scanning)return;
        scanning=false;
        scan.setText(R.string.status_search_for_accessories);
        try{if(adapter.isDiscovering())adapter.cancelDiscovery();}catch(SecurityException ignored){}
    }
    private void pair(BluetoothDevice device){
        cancel();
        try{
            status.setText(device.createBond()?"Confirm pairing if prompted.":"Could not start pairing.");
        }catch(SecurityException e){status.setText(R.string.status_pair_using_android_settings);}
    }
    private final BroadcastReceiver events=new BroadcastReceiver(){
        @Override public void onReceive(Context context,Intent intent){
            if(!registered||!allowed())return;
            String action=intent.getAction();
            if(BluetoothAdapter.ACTION_DISCOVERY_FINISHED.equals(action)){finishScan();return;}
            if(BluetoothAdapter.ACTION_STATE_CHANGED.equals(action)){display();return;}
            BluetoothDevice device=intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
            if(device==null)return;
            if(BluetoothDevice.ACTION_ACL_CONNECTED.equals(action) || BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(action)
                    || BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED.equals(action)){
                if(BluetoothDevice.ACTION_ACL_CONNECTED.equals(action))linked.add(device);
                if(BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(action))linked.remove(device);
                refresh(device);
                return;
            }
            if(BluetoothDevice.ACTION_BOND_STATE_CHANGED.equals(action)){
                if(intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE,-1)!=BluetoothDevice.BOND_BONDING)display();
                return;
            }
            if(scanning && BluetoothDevice.ACTION_FOUND.equals(action)
                    && device.getBondState()==BluetoothDevice.BOND_NONE && found.add(device))
                row(results,"Pair  ·  "+label(device),()->pair(device));
        }
    };
    void stop(){
        cancel();
        if(registered){host.unregisterReceiver(events);registered=false;}
    }
    @Override protected void onDetachedFromWindow(){stop();super.onDetachedFromWindow();}
}
