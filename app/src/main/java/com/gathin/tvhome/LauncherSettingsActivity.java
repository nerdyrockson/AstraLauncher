package com.gathin.tvhome;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.TextView;
import android.widget.LinearLayout;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Remote-friendly settings owned by the launcher; system settings stay one row away. */
public final class LauncherSettingsActivity extends Activity {
    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));   // locale
    }

    static final String EXTRA_REORDER = "com.gathin.tvhome.extra.REORDER_FROM_SETTINGS";
    private SharedPreferences choices;
    private final TextView[] columnChoices = new TextView[4];
    private final TextView[] rowChoices = new TextView[4];
    private static final int[] DOCK_OPACITIES = {100, 70, 50, 30};
    private final TextView[] dockChoices = new TextView[DOCK_OPACITIES.length];
    private static final String[] CLOCK_FORMATS = {"system", "12", "24"};
    private final TextView[] clockChoices = new TextView[CLOCK_FORMATS.length];
    private TextView wallpaperChoice;
    private TextView animationsChoice;
    private TextView advancedChoice;
    private TextView followThemeChoice;
    private TextView openOnStartChoice;
    private int columns;
    private int rowsBelowDock;
    private int dockOpacity;
    private String clockFormat;
    private boolean animations;
    private boolean advancedEffects;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Liquid.theme(this);
        wizard=getIntent().getBooleanExtra(SETUP,false);
        setContentView(wizard?R.layout.astra_setup:R.layout.activity_launcher_settings);
        android.graphics.drawable.LayerDrawable backdrop = new android.graphics.drawable.LayerDrawable(
                new android.graphics.drawable.Drawable[]{new BlueWaves(this),
                new android.graphics.drawable.ColorDrawable(Liquid.tone(BlueWaves.white(this)?0xbf122039:0x53030E29)),
                new Liquid.Panel()});
        int gap = Math.round(16*getResources().getDisplayMetrics().density);
        backdrop.setLayerInset(2,2*gap,gap,2*gap,gap);
        backdrop.getDrawable(2).setAlpha(Liquid.active(this)?144:181);
        android.widget.FrameLayout sheet = findViewById(R.id.settingsGlassRoot);
        sheet.setBackground(backdrop);
        sheet.setPadding(0,0,0,0);
        sheet.setClipToPadding(true);
        getWindow().setBackgroundDrawable(null);
        choices = getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE);
        if(wizard){
            step=state==null?0:state.getInt("step",0);
            findViewById(R.id.stepBack).setOnClickListener(v->previousStep());
            findViewById(R.id.stepNext).setOnClickListener(v->{
                if(step==LAST_STEP)finishSetup();
                else{step++;showStep(true);}
            });
            setupRail=new SetupRail(this,index->{step=index;showStep(false);});
            showStep(true);
            return;
        }
        LauncherUpdater updater = new LauncherUpdater(this);
        updater.bind(findViewById(R.id.updateChoice));
        HomeUpdates.bind(this, findViewById(R.id.autoUpdateChoice));
        findViewById(R.id.snowChoice).setOnClickListener(v->{
            choices.edit().putBoolean(DockSnow.KEY,!choices.getBoolean(DockSnow.KEY,true)).apply();
            changed();refresh();
        });
        findViewById(R.id.lightsChoice).setOnClickListener(v->{
            choices.edit().putBoolean(ChristmasLights.KEY,!choices.getBoolean(ChristmasLights.KEY,true)).apply();
            changed();refresh();
        });
        findViewById(R.id.setupChoice).setOnClickListener(v->startActivityForResult(
            new Intent(this,LauncherSettingsActivity.class).putExtra(SETUP,true),5900));
        Config config = Config.load(this);
        View reorderChoice = findViewById(R.id.reorderChoice);
        reorderChoice.setVisibility(config.launcherSettingsButton ? View.VISIBLE : View.GONE);
        reorderChoice.setOnClickListener(v -> {
            setResult(RESULT_OK, new Intent().putExtra(EXTRA_REORDER, true));
            finish();
        });
        columns = config.columns;
        rowsBelowDock = config.rowsBelowDock;
        dockOpacity = config.dockOpacity;
        clockFormat = config.clockFormat;
        animations = config.animations;
        advancedEffects = config.animations && config.advancedEffects;

        int[] ids = {R.id.columns4, R.id.columns5, R.id.columns6, R.id.columns7};
        for (int i = 0; i < ids.length; i++) {
            final int value = i + 4;
            columnChoices[i] = findViewById(ids[i]);
            columnChoices[i].setOnClickListener(v -> {
                if (columns == value) return;
                columns = value;
                choices.edit().putInt("columns", value).apply();
                changed();
                refresh();
            });
        }
        int[] rowIds = {R.id.rows0, R.id.rows1, R.id.rows2, R.id.rows3};
        for (int i = 0; i < rowIds.length; i++) {
            final int value = i;
            rowChoices[i] = findViewById(rowIds[i]);
            rowChoices[i].setOnClickListener(v -> {
                if (rowsBelowDock == value) return;
                rowsBelowDock = value;
                choices.edit().putInt(Config.ROWS_BELOW_DOCK_KEY, value).apply();
                changed();
                refresh();
            });
        }
        int[] dockIds = {R.id.dock100, R.id.dock70, R.id.dock50, R.id.dock30};
        for (int i = 0; i < dockIds.length; i++) {
            final int value = DOCK_OPACITIES[i];
            dockChoices[i] = findViewById(dockIds[i]);
            dockChoices[i].setOnClickListener(v -> {
                if (dockOpacity == value) return;
                dockOpacity = value;
                choices.edit().putInt(Config.DOCK_OPACITY_KEY, value).apply();
                changed();
                refresh();
            });
        }
        findViewById(R.id.saverBrightness).setOnClickListener(v -> {
            int next=(ClockScene.dimLevel(choices)+1)%ClockScene.LEVELS.length;
            choices.edit().putInt(ClockScene.DIM_KEY,next).apply();
            refresh();
        });
        int[] clockIds = {R.id.clockSystem, R.id.clock12, R.id.clock24};
        for (int i = 0; i < clockIds.length; i++) {
            final String value = CLOCK_FORMATS[i];
            clockChoices[i] = findViewById(clockIds[i]);
            clockChoices[i].setOnClickListener(v -> {
                if (value.equals(clockFormat)) return;
                clockFormat = value;
                choices.edit().putString(Config.CLOCK_FORMAT_KEY, value).apply();
                changed();
                refresh();
            });
        }
        // Mirror text alignment without globally opting the launcher into RTL. Numeric rows
        // still need explicit ordering in Android's no-supportsRtl compatibility mode.
        if (getResources().getBoolean(R.bool.rtl_menu_bar))
            findViewById(android.R.id.content).setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        if (getResources().getBoolean(R.bool.rtl_app_grid)) {
            reverseRow(columnChoices);
            reverseRow(rowChoices);
            reverseRow(dockChoices);
            reverseRow(clockChoices);
        }
        wallpaperChoice = findViewById(R.id.wallpaperChoice);
        wallpaperChoice.setOnClickListener(v -> showWallpaperPicker());
        animationsChoice = findViewById(R.id.animationsChoice);
        animationsChoice.setOnClickListener(v -> {
            animations = !animations;
            if (!animations) advancedEffects = false;
            choices.edit().putBoolean("animations", animations)
                    .putBoolean("advanced_effects", advancedEffects).apply();
            changed();
            refresh();
        });
        advancedChoice = findViewById(R.id.advancedChoice);
        advancedChoice.setOnClickListener(v -> {
            if (advancedEffects) {
                setAdvanced(false);
            } else {
                showGlass(new AlertDialog.Builder(this, R.style.GlassDialog)
                        .setTitle(R.string.advanced_effects)
                        .setMessage(R.string.advanced_effects_warning)
                        .setPositiveButton(R.string.enable, (dialog, which) -> setAdvanced(true))
                        .setNegativeButton(android.R.string.cancel, null)
                        .create());
            }
        });
        openOnStartChoice = findViewById(R.id.openOnStartChoice);
        if (config.openOnStartChoice) {
            openOnStartChoice.setVisibility(View.VISIBLE);
            openOnStartChoice.setOnClickListener(v -> showOpenOnStartPicker());
        }
        followThemeChoice = findViewById(R.id.followThemeChoice);
        followThemeChoice.setOnClickListener(v -> {
            if (!hasOnTvChoices()) return;
            showGlass(new AlertDialog.Builder(this,R.style.GlassDialog)
                .setTitle("Restore theme defaults?")
                .setMessage("This resets your wallpaper, name, city, widgets, clock, motion, seasonal effects and dock settings. Glass style and icon pack stay selected.")
                .setNegativeButton("Cancel",null).setPositiveButton("Restore",(dialog,which)->{
            choices.edit().remove("columns").remove(Config.ROWS_BELOW_DOCK_KEY).remove("animations")
                    .remove("advanced_effects").remove(Config.WALLPAPER_CHOICE_KEY)
                    .remove(Config.DOCK_OPACITY_KEY).remove(NowPlaying.SPOTLIGHT).remove(NowPlaying.SPOTLIGHT+"_style").remove(Dashboard.SOURCE).remove(Dashboard.SPOTLIGHT).remove(Dashboard.SPOTLIGHT+"_style").remove("custom_greeting").remove("weather_city").remove("weather_region").remove("weather_coords").remove(DockSnow.KEY).remove(ChristmasLights.KEY).remove(AstraSplash.KEY).remove(ClockScene.DIM_KEY).remove(Config.CLOCK_FORMAT_KEY).remove(OpenOnStart.KEY).commit();
            Config current = Config.load(this);
            columns = current.columns;
            rowsBelowDock = current.rowsBelowDock;
            dockOpacity = current.dockOpacity;
            clockFormat = current.clockFormat;
            animations = current.animations;
            advancedEffects = current.animations && current.advancedEffects;
            changed();
            recreate();
            }).create());
        });
        findViewById(R.id.defaultHomeChoice).setOnClickListener(v ->
                open(new Intent(this, HomeSettingsActivity.class)));
        findViewById(R.id.tvSettingsChoice).setOnClickListener(v ->
                open(SystemSettings.intent(this, Settings.ACTION_SETTINGS)));
        refresh();
        updatePack();
        findViewById(R.id.accessChoice).setOnClickListener(v->showAccess(0));
        findViewById(R.id.nowLayout).setOnClickListener(v->{
            WidgetStyle.cycle(choices,NowPlaying.SPOTLIGHT);
            changed();refresh();
        });
        findViewById(R.id.greetingChoice).setOnClickListener(v->editPersonal(false));
        findViewById(R.id.cityChoice).setOnClickListener(v->editPersonal(true));
        findViewById(R.id.splashChoice).setOnClickListener(v->{
            choices.edit().putBoolean(AstraSplash.KEY,!choices.getBoolean(AstraSplash.KEY,true)).apply();
            refresh();
        });
        findViewById(R.id.continueSource).setOnClickListener(v->chooseSource());
        findViewById(R.id.continueLayout).setOnClickListener(v->{
            WidgetStyle.cycle(choices,Dashboard.SPOTLIGHT);
            changed();refresh();
        });
        findViewById(R.id.originalPack).setOnClickListener(v->choosePack(IconPack.ORIGINAL));
        findViewById(R.id.auroraPack).setOnClickListener(v->choosePack(IconPack.AURORA));
        findViewById(R.id.labeledPack).setOnClickListener(v->choosePack(IconPack.LABELED));
        findViewById(R.id.fluxPack).setOnClickListener(v->choosePack(IconPack.FLUX));
        findViewById(R.id.smokedPack).setOnClickListener(v->choosePack(IconPack.SMOKED));
        findViewById(R.id.clearPack).setOnClickListener(v->choosePack(IconPack.CLEAR));
        findViewById(R.id.glassPack).setOnClickListener(v->choosePack(IconPack.GLASS));
        int style=Liquid.style(this);
        int[] styleIds={R.id.liquidStyle,R.id.frostedStyle,R.id.softStyle,R.id.clearStyle};
        for(int i=0;i<styleIds.length;i++){
            final int choice=i;
            TextView button=findViewById(styleIds[i]);
            button.setSelected(style==choice);
            if(style==choice)button.setText("✓  "+button.getText());
            button.setOnClickListener(v->chooseStyle(choice));
        }
        boolean review = state == null && getIntent().getBooleanExtra(HomeUpdates.REVIEW, false);
        sidebar=new SettingsSidebar(this,state==null?(review ? 5 : 0):state.getInt("pane",0));
        if (review) updater.check();
    }

    private void reverseRow(TextView[] views) {
        LinearLayout row = (LinearLayout) views[0].getParent();
        row.removeAllViews();
        for (int i = views.length - 1; i >= 0; i--) row.addView(views[i]);
    }

    private void showWallpaperPicker() {
        File dir = Config.dir(this);
        List<File> images = new java.util.ArrayList<>(WallpaperRotation.images(
                dir == null ? null : new File(dir, "wallpapers")));
        // A theme with a single wallpaper.jpg offers that picture too (Config maps the choice back to it).
        File single = dir == null ? null : new File(dir, Config.WALLPAPER_NAME);
        if (single != null && single.isFile()) images.add(0, single);
        String[] labels = new String[images.size() + BlueWaves.NAMES.length];
        for (int i = 0; i < images.size(); i++) labels[i] = images.get(i).getName();
        System.arraycopy(BlueWaves.NAMES,0,labels,images.size(),BlueWaves.NAMES.length);
        String current = choices.getString(Config.WALLPAPER_CHOICE_KEY, null);
        int builtIn=BlueWaves.index(current);
        int checked=builtIn<0?indexOf(images,current):images.size()+builtIn;
        android.widget.ArrayAdapter<String> options=new android.widget.ArrayAdapter<String>(this,
                android.R.layout.select_dialog_singlechoice,android.R.id.text1,labels){
            final android.graphics.drawable.Drawable[] previews=new android.graphics.drawable.Drawable[BlueWaves.NAMES.length];
            @Override public View getView(int position,View convert,android.view.ViewGroup parent){
                TextView text=(TextView)super.getView(position,convert,parent);
                int i=position-images.size();
                float d=getResources().getDisplayMetrics().density;
                if(i>=0 && previews[i]==null){
                    previews[i]=new android.graphics.drawable.BitmapDrawable(getResources(),new BlueWaves(i).preview());
                    previews[i].setBounds(0,0,(int)(48*d),(int)(27*d));
                }
                text.setTypeface(getResources().getFont(R.font.outfit_medium));
                text.setTextColor(android.graphics.Color.WHITE);
                text.setTextSize(15);
                text.setCompoundDrawablePadding((int)(10*d));
                text.setCompoundDrawablesRelative(null,null,i<0?null:previews[i],null);
                return text;
            }
        };
        showGlass(new AlertDialog.Builder(this, R.style.GlassDialog)
                .setTitle(R.string.wallpaper_label)
                .setSingleChoiceItems(options, checked, (dialog, which) -> {
                    dialog.dismiss();
                    if (which >= images.size()) {
                        choices.edit().putString(Config.WALLPAPER_CHOICE_KEY, BlueWaves.KEYS[which-images.size()]).apply();
                    } else {
                        choices.edit().putString(Config.WALLPAPER_CHOICE_KEY,
                                images.get(which).getName()).apply();
                    }
                    changed();
                    if(wizard || sidebar!=null){recreate();return;}
                    Toast.makeText(this, R.string.wallpaper_applied, Toast.LENGTH_SHORT).show();
                    refresh();
                })
                .setNeutralButton(R.string.wallpaper_theme_default, (dialog, which) -> {
                    choices.edit().remove(Config.WALLPAPER_CHOICE_KEY).apply();
                    changed();
                    if(wizard || sidebar!=null){recreate();return;}
                    refresh();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .create());
    }

    /** Off, then every app with a TV entry point by name. Saved at once; it is read on the next boot. */
    private void showOpenOnStartPicker() {
        PackageManager pm = getPackageManager();
        List<String[]> apps = new ArrayList<>();
        Intent tv = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        for (ResolveInfo r : pm.queryIntentActivities(tv, 0)) {
            String pkg = r.activityInfo.packageName;
            if (pkg.equals(getPackageName())) continue;
            boolean seen = false;
            for (String[] a : apps) seen |= a[1].equals(pkg);
            if (!seen) apps.add(new String[]{r.loadLabel(pm).toString(), pkg});
        }
        Collections.sort(apps, (a, b) -> a[0].compareToIgnoreCase(b[0]));
        String[] labels = new String[apps.size() + 1];
        labels[0] = getString(R.string.off);
        String current = choices.getString(OpenOnStart.KEY, "");
        int checked = 0;
        for (int i = 0; i < apps.size(); i++) {
            labels[i + 1] = apps.get(i)[0];
            if (apps.get(i)[1].equals(current)) checked = i + 1;
        }
        showGlass(new AlertDialog.Builder(this, R.style.GlassDialog)
                .setTitle(R.string.open_on_start_label)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    if (which == 0) choices.edit().remove(OpenOnStart.KEY).apply();
                    else {
                        OpenOnStart.skipThisBoot(this);
                        choices.edit().putString(OpenOnStart.KEY, apps.get(which - 1)[1]).apply();
                    }
                    refresh();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .create());
    }

    /** The picked app's name, its package when it is gone, or Off. */
    private String openOnStartLabel() {
        String pkg = choices.getString(OpenOnStart.KEY, "");
        if (pkg.isEmpty()) return getString(R.string.off);
        try {
            PackageManager pm = getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return pkg;
        }
    }

    private static int indexOf(List<File> images, String name) {
        if (name == null) return -1;
        for (int i = 0; i < images.size(); i++) {
            if (images.get(i).getName().equals(name)) return i;
        }
        return -1;
    }

    /**
     * A choice was saved. Home rebuilds when it next resumes because the change count moved, whether these
     * settings are left with Back or with the remote's Home button (which cancels the activity result).
     */
    void showGlass(AlertDialog dialog) {
        dialog.show();

        int pad=Math.round(16*getResources().getDisplayMetrics().density);
        for(int id:new int[]{AlertDialog.BUTTON_POSITIVE,AlertDialog.BUTTON_NEGATIVE,AlertDialog.BUTTON_NEUTRAL}){
            android.widget.Button button=dialog.getButton(id);
            if(button==null || button.getVisibility()!=View.VISIBLE)continue;
            button.setBackground(new Liquid.Pill());
            button.setTextColor(getColorStateList(R.drawable.pill_text));
            button.setTypeface(getResources().getFont(R.font.outfit_medium));
            button.setPadding(pad,0,pad,0);
        }
        if(dialog.getListView()!=null){
            dialog.getListView().setSelector(new Liquid.Choice());
            dialog.getListView().setDrawSelectorOnTop(false);
        }
    }

    private void updatePack(){
        IconPack pack=IconPack.read(this);
        packLabel(R.id.originalPack,"Original",pack==IconPack.ORIGINAL);
        packLabel(R.id.auroraPack,"Aurora",pack==IconPack.AURORA);
        packLabel(R.id.labeledPack,"Aurora Labels",pack==IconPack.LABELED);
        packLabel(R.id.fluxPack,"Aurora Flux",pack==IconPack.FLUX);
        packLabel(R.id.smokedPack,"Smoked Glass",pack==IconPack.SMOKED);
        packLabel(R.id.clearPack,"Clear Liquid Glass",pack==IconPack.CLEAR);
        packLabel(R.id.glassPack,"Glass",pack==IconPack.GLASS);
    }
    private void packLabel(int id,String name,boolean selected){
        TextView button=findViewById(id);
        button.setSelected(selected);
        button.setText(selected?"✓  "+name:name);
    }
    private void choosePack(IconPack next){
        if(IconPack.read(this)==next)return;
        next.save(this);
        changed();
        if(wizard)showStep(false);else updatePack();
    }

    private void chooseStyle(int next) {
        if (next==Liquid.style(this)) return;
        getSharedPreferences("appearance",0).edit().putInt("glass_variant",next).apply();
        changed();
        recreate();
    }

    private void changed() {
        setResult(RESULT_OK);
        choices.edit().putLong(Config.SETTINGS_REVISION_KEY,
                choices.getLong(Config.SETTINGS_REVISION_KEY, 0) + 1).apply();
    }

    private void setAdvanced(boolean enabled) {
        advancedEffects = enabled;
        choices.edit().putBoolean("advanced_effects", enabled).apply();
        changed();
        refresh();
    }

    static final String SETUP="astra_setup";
    private static final int LAST_STEP=6;
    private static final String[] STYLES={"Liquid Glass","Frosted Glass","Soft Glass","Clear Reflective"};
    private static final String[] PACKS={"Original","Aurora","Glass","Smoked Glass","Aurora Flux","Aurora Labels","Clear Liquid Glass"};
    private SettingsSidebar sidebar;
    private SetupRail setupRail;
    private boolean wizard;
    @Override public boolean dispatchKeyEvent(android.view.KeyEvent event){
        if(setupRail!=null && setupRail.key(event))return true;
        if(sidebar!=null && sidebar.key(event))return true;
        return super.dispatchKeyEvent(event);
    }
    private int step;
    private static final int HOME_PICK=5901;

    @Override protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);
        if(sidebar!=null)out.putInt("pane",sidebar.page);
        out.putInt("step",step);
    }
    Runnable pendingUpdate;
    @Override protected void onResume(){
        super.onResume();
        if (pendingUpdate != null) {
            Runnable resume = pendingUpdate;
            pendingUpdate = null;
            resume.run();
        }
        if(wizard)showStep(false);
    }
    @Override public void onBackPressed(){
        if(wizard)previousStep();
        else if(sidebar!=null && !sidebar.rail.hasFocus())sidebar.tabs[sidebar.page].requestFocus();
        else super.onBackPressed();
    }
    private void previousStep(){
        if(step==0)finishSetup();
        else{step--;showStep(true);}
    }
    private void finishSetup(){
        choices.edit().putBoolean(SETUP,true).apply();
        setResult(RESULT_OK);
        finish();
    }
    private boolean isHome(){
        ResolveInfo r=getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_HOME),PackageManager.MATCH_DEFAULT_ONLY);
        return r!=null && r.activityInfo!=null && getPackageName().equals(r.activityInfo.packageName);
    }
    private void homePicker(boolean role){
        if(role && android.os.Build.VERSION.SDK_INT>=29){
            android.app.role.RoleManager rm=getSystemService(android.app.role.RoleManager.class);
            if(rm!=null && rm.isRoleAvailable(android.app.role.RoleManager.ROLE_HOME)
                    && !rm.isRoleHeld(android.app.role.RoleManager.ROLE_HOME)){
                try{
                    startActivityForResult(rm.createRequestRoleIntent(android.app.role.RoleManager.ROLE_HOME),HOME_PICK);
                    return;
                }catch(ActivityNotFoundException | SecurityException ignored){}
            }
        }
        try{startActivityForResult(new Intent(Settings.ACTION_HOME_SETTINGS),HOME_PICK);}
        catch(ActivityNotFoundException | SecurityException e){
            showGlass(new AlertDialog.Builder(this,R.style.GlassDialog)
                .setTitle("Home selection unavailable")
                .setMessage("This TV may restrict changing Home. Check Apps in system settings, or finish setup and open Astra from your apps.")
                .setPositiveButton("System settings",(d,w)->open(new Intent(Settings.ACTION_SETTINGS)))
                .setNegativeButton("Close",null).create());
        }
    }
    private void appearancePicker(boolean glass){
        String[] names=glass?STYLES:PACKS;
        int selected=glass?Liquid.style(this):IconPack.read(this).ordinal();
        AlertDialog picker=new AlertDialog.Builder(this,R.style.GlassDialog)
            .setTitle(glass?"Glass style":"Icon pack")
            .setSingleChoiceItems(names,selected,(dialog,index)->{
                dialog.dismiss();
                if(glass)chooseStyle(index);else choosePack(IconPack.values()[index]);
            }).create();
        showGlass(picker);
        picker.getListView().requestFocus();
        picker.getListView().setSelection(selected);
    }
    private void previewPack(android.widget.ImageView tile){
        IconPack pack=IconPack.read(this);
        if(tile.getTag()==pack)return;
        tile.setTag(pack);
        android.graphics.drawable.Drawable art=getDrawable(R.drawable.astra_banner);
        if(pack!=IconPack.ORIGINAL){
            int color=Liquid.tone(0xff34499e);
            try{
                art=com.gathin.tvhome.aurora.Aurora.render(getResources(),getPackageName(),"Astra Launcher",
                    art,getDrawable(R.mipmap.astra_icon),color,pack==IconPack.CLEAR || pack==IconPack.GLASS || pack==IconPack.SMOKED || pack==IconPack.FLUX,pack==IconPack.LABELED);
                if(pack==IconPack.FLUX)art=AuroraFlux.render(getResources(),getPackageName(),color,art);
                if(pack==IconPack.CLEAR)art=ClearGlass.render(getResources(),art);
                if(pack==IconPack.SMOKED)art=SmokedGlass.render(getResources(),"Astra Launcher",art);
            }catch(RuntimeException ignored){art=getDrawable(R.drawable.astra_banner);}
        }
        tile.setBackground(pack==IconPack.GLASS?new Liquid.Tile():null);
        tile.setImageDrawable(art);
    }
    private void showStep(boolean focus){
        String title,help,button;
        setupRail.update(step);
        PreferenceRow action=findViewById(R.id.stepAction);
        action.wallpaper(step==2?BlueWaves.index(choices.getString(Config.WALLPAPER_CHOICE_KEY,null)):-1);
        android.widget.ImageView tile=findViewById(R.id.packPreview);
        findViewById(R.id.stepLogo).setVisibility(step==4?View.GONE:View.VISIBLE);
        tile.setVisibility(step==4?View.VISIBLE:View.GONE);
        switch(step){
            case 0:
                title="Welcome to Astra";
                help="How should Astra greet you on Home and the clock screensaver? You can leave your name blank.";
                String name=Config.load(this).greetingName;
                button=name.isEmpty()?"Add your name":"Greeting name  \u00b7  "+name;
                action.setOnClickListener(v->editPersonal(false));
                break;
            case 1:
                title="Local weather";
                help="Choose a city for the weather on Home and the screensaver. Forecasts come from Open-Meteo.";
                String city=WeatherPill.city(this),region=WeatherPill.region(this);
                button=city.isEmpty()?"Choose a city":"Location  ·  "+city+(region.isEmpty()?"":", "+region);
                action.setOnClickListener(v->editPersonal(true));
                break;
            case 2:
                title="Wallpaper";
                help="Choose a background for Home. Your selection appears behind this window.";
                button="Wallpaper  \u00b7  "+BlueWaves.label(choices.getString(Config.WALLPAPER_CHOICE_KEY,null));
                action.setOnClickListener(v->showWallpaperPicker());
                break;
            case 3:
                title="Glass style";
                help="Choose the finish for your panels, menus and dock. The window previews your selection.";
                button="Glass style  \u00b7  "+STYLES[Liquid.style(this)];
                action.setOnClickListener(v->appearancePicker(true));
                break;
            case 4:
                title="Icon pack";
                help="Choose how your apps look on Home. The Astra tile above previews the selected pack.";
                previewPack(tile);
                button="Icon pack  \u00b7  "+PACKS[IconPack.read(this).ordinal()];
                action.setOnClickListener(v->appearancePicker(false));
                break;
            case 5:
                title="Permissions and access";
                help="Enable Wi-Fi details, Continue Watching and Now Playing. You can review each permission or leave it for later.";
                int count=(granted(LOCATION)?1:0)+(granted(LISTINGS)?1:0)+(playbackAllowed()?1:0);
                button="Review permissions  \u00b7  "+count+" of 3 granted";
                action.setOnClickListener(v->showAccess(0));
                break;
            default:
                boolean home=isHome();
                title=home?"You’re all set":"Make Astra your Home";
                help=home?"Astra Launcher is already your default Home app.":"Choose Astra Launcher in the Android prompt. If your TV limits Home selection, you can still finish setup.";
                button=home?"Manage default Home":"Set Astra as default Home";
                action.setOnClickListener(v->homePicker(!home));
        }
        ((TextView)findViewById(R.id.stepLabel)).setText( "STEP  "+(step+1)+" OF "+(LAST_STEP+1));
        ((TextView)findViewById(R.id.stepTitle)).setText(title);
        ((TextView)findViewById(R.id.stepHelp)).setText(help);
        action.setText(button);
        ((TextView)findViewById(R.id.stepBack)).setText(step==0?"Skip setup":"Back");
        ((TextView)findViewById(R.id.stepNext)).setText(step==LAST_STEP?"Finish":"Continue");
        if(focus){
            if(step==LAST_STEP && isHome())findViewById(R.id.stepNext).requestFocus();
            else action.requestFocus();
        }
    }

    private void editPersonal(boolean city){
        android.widget.EditText field=new android.widget.EditText(this);
        field.setSingleLine(true);
        field.setTextColor(android.graphics.Color.WHITE);
        field.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(city?80:24)});
        field.setText(city?WeatherPill.city(this):Config.load(this).greetingName);
        field.setSelectAllOnFocus(true);
        field.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        AlertDialog dialog=new AlertDialog.Builder(this,R.style.GlassDialog)
            .setTitle(city?"Weather location":"Greeting name")
            .setMessage(city?"Enter a city to search Open-Meteo.":"Leave blank to hide your name.")
            .setView(field).setPositiveButton(city?"Search":"Save",null)
            .setNegativeButton("Cancel",null)
            .setNeutralButton("Reset",(d,i)->{
                SharedPreferences.Editor e=choices.edit();
                if(city)e.remove("weather_city").remove("weather_region").remove("weather_coords");
                else e.remove("custom_greeting");
                e.apply();changed();refresh();
            }).create();
        showGlass(dialog);
        android.widget.Button ok=dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        ok.setOnClickListener(v->{
            String value=field.getText().toString().trim();
            if(!city){
                choices.edit().putString("custom_greeting",value).apply();
                dialog.dismiss();changed();refresh();return;
            }
            if(value.length()<2){field.setError("Enter at least two characters");return;}
            ok.setEnabled(false);field.setEnabled(false);dialog.setMessage("Searching...");
            new Thread(()->{
                java.net.HttpURLConnection conn=null;
                org.json.JSONArray hits=null;
                try{
                    String url="https://geocoding-api.open-meteo.com/v1/search?count=10&language=en&name="+android.net.Uri.encode(value);
                    conn=(java.net.HttpURLConnection)new java.net.URL(url).openConnection();
                    conn.setConnectTimeout(6000);conn.setReadTimeout(7000);
                    try(java.util.Scanner sc=new java.util.Scanner(conn.getInputStream(),"UTF-8")){
                        hits=new org.json.JSONObject(sc.useDelimiter("\\A").next()).optJSONArray("results");
                        if(hits==null)hits=new org.json.JSONArray();
                    }
                }catch(Exception ignored){}finally{if(conn!=null)conn.disconnect();}
                final org.json.JSONArray results=hits;
                runOnUiThread(()->{
                    if(isDestroyed() || isFinishing() || !dialog.isShowing())return;
                    if(results==null || results.length()==0){
                        dialog.setMessage(results==null?"Search unavailable. Try again.":"No matches. Try the city name alone.");
                        ok.setEnabled(true);field.setEnabled(true);field.requestFocus();return;
                    }
                    dialog.dismiss();
                    String[] labels=new String[results.length()],regions=new String[results.length()];
                    for(int i=0;i<labels.length;i++){
                        org.json.JSONObject place=results.optJSONObject(i);
                        String area=place.optString("admin1","");
                        regions[i]=(area.isEmpty()?"":area+", ")+place.optString("country","");
                        labels[i]=place.optString("name")+", "+regions[i];
                    }
                    showGlass(new AlertDialog.Builder(this,R.style.GlassDialog).setTitle("Choose location")
                        .setItems(labels,(d,i)->{
                            org.json.JSONObject place=results.optJSONObject(i);
                            choices.edit().putString("weather_city",place.optString("name"))
                                .putString("weather_region",regions[i])
                                .putString("weather_coords",place.optDouble("latitude")+"&longitude="+place.optDouble("longitude")).apply();
                            changed();refresh();
                        }).create());
                });
            },"CitySearch").start();
        });
        field.setOnEditorActionListener((v,id,event)->{
            if(id!=android.view.inputmethod.EditorInfo.IME_ACTION_DONE)return false;
            if(ok.isEnabled())ok.performClick();
            return true;
        });
        field.requestFocus();
    }

    private static final String LOCATION=android.Manifest.permission.ACCESS_FINE_LOCATION;
    private static final String LISTINGS="android.permission.READ_TV_LISTINGS";
    private static final int ACCESS_REQUEST=5810;

    private boolean granted(String key){
        return checkSelfPermission(key)==PackageManager.PERMISSION_GRANTED;
    }
    private boolean enabledService(Class<?> type){
        android.content.ComponentName target=new android.content.ComponentName(this,type);
        String services=Settings.Secure.getString(getContentResolver(),Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if(services!=null)for(String entry:services.split(":"))
            if(target.equals(android.content.ComponentName.unflattenFromString(entry)))return true;
        return false;
    }
    private boolean playbackAllowed(){
        android.content.ComponentName target=new android.content.ComponentName(this,PlaybackAccess.class);
        if(android.os.Build.VERSION.SDK_INT>=27)
            return getSystemService(android.app.NotificationManager.class).isNotificationListenerAccessGranted(target);
        String listeners=Settings.Secure.getString(getContentResolver(),"enabled_notification_listeners");
        if(listeners!=null)for(String entry:listeners.split(":"))
            if(target.equals(android.content.ComponentName.unflattenFromString(entry)))return true;
        return false;
    }
    private String status(boolean granted){return granted?"Granted":"Off";}
    private void showAccess(int selected){
        if(isFinishing() || isDestroyed())return;
        String[] rows={
            "Wi-Fi name and nearby networks   \u00b7   "+status(granted(LOCATION)),
            "Continue Watching   \u00b7   "+status(granted(LISTINGS)),
            "Now Playing   \u00b7   "+status(playbackAllowed()),
            "Home button   \u00b7   "+status(enabledService(HomeKeyService.class)),
            "App controls   \u00b7   "+status(enabledService(AppControlFocus.class)),
            "Input button   \u00b7   "+status(enabledService(InputKeyService.class)),
            "Default Home app",
            "Android app info"
        };
        AlertDialog d=new AlertDialog.Builder(this,R.style.GlassDialog)
            .setTitle("Permissions and access")
            .setItems(rows,(dialog,i)->accessDetails(i)).create();
        showGlass(d);
        d.getListView().requestFocus();
        d.getListView().setSelection(selected);
    }
    private Intent appInfo(){
        return new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            android.net.Uri.fromParts("package",getPackageName(),null));
    }
    private void accessSettings(Intent intent,int index){
        try{
            startActivityForResult(intent,ACCESS_REQUEST+index);
        }catch(ActivityNotFoundException | SecurityException e){
            Toast.makeText(this,"This TV does not expose that page. Check system settings.",Toast.LENGTH_LONG).show();
            try{startActivityForResult(new Intent(Settings.ACTION_SETTINGS),ACCESS_REQUEST+index);}
            catch(ActivityNotFoundException | SecurityException unavailable){showAccess(index);}
        }
    }
    private void accessDetails(int i){
        if(i==7){accessSettings(appInfo(),i);return;}
        if(i==6){accessSettings(new Intent(Settings.ACTION_HOME_SETTINGS),i);return;}
        String[] titles={"Location","TV listings","Notification access","Home button","App controls","Input button"};
        String[] help={
            "Precise location lets Android share the Wi-Fi network name and nearby networks. Weather uses the city you choose. Device location must also be on.",
            "Allow Astra to read TV listings for Continue Watching. Apps must also publish their viewing history to Android TV.",
            "Select Astra Launcher Now Playing. Android grants broad notification access. Astra uses this listener for media sessions, track details and playback controls.",
            "Enable Home button only if you need remote redirection. This accessibility service can observe app changes and handle remote keys.",
            "Enable Astra Launcher app controls to focus Force stop or Clear cache in TV Settings. This accessibility service can inspect the settings screen. You confirm each action.",
            "Enable the Astra Launcher input service only for remotes that need input switching. This accessibility service can intercept remote keys."
        };
        String permission=i==0?LOCATION:LISTINGS;
        boolean ask=i<2 && !granted(permission);
        AlertDialog.Builder b=new AlertDialog.Builder(this,R.style.GlassDialog)
            .setTitle(titles[i]).setMessage(help[i])
            .setNegativeButton("Back",(d,w)->showAccess(i))
            .setOnCancelListener(d->showAccess(i))
            .setPositiveButton(ask?"Request":"Manage",(d,w)->{
                if(ask){
                    String[] keys=i==0?new String[]{android.Manifest.permission.ACCESS_COARSE_LOCATION,LOCATION}
                            :new String[]{LISTINGS};
                    requestPermissions(keys,ACCESS_REQUEST+i);
                }else if(i<2)accessSettings(appInfo(),i);
                else if(i==2)accessSettings(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),i);
                else accessSettings(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),i);
            });
        if(i==0)b.setNeutralButton("Device location",(d,w)->accessSettings(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS),i));
        showGlass(b.create());
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){
        super.onRequestPermissionsResult(code,permissions,results);
        int i=code-ACCESS_REQUEST;
        if(i!=0 && i!=1)return;
        if(wizard)showStep(false);
        if(granted(i==0?LOCATION:LISTINGS)){changed();showAccess(i);return;}
        showGlass(new AlertDialog.Builder(this,R.style.GlassDialog)
            .setTitle("Access still off")
            .setMessage("You can keep using Astra. To review this permission, open App info and choose Permissions if available.")
            .setPositiveButton("App info",(d,w)->accessSettings(appInfo(),i))
            .setNegativeButton("Back",(d,w)->showAccess(i))
            .setOnCancelListener(d->showAccess(i)).create());
    }
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(code==5900){recreate();return;}
        if(code==HOME_PICK){showStep(false);return;}
        int i=code-ACCESS_REQUEST;
        if(i>=0 && i<8)showAccess(i);
    }

    private void chooseSource(){
        Dashboard.pool.execute(()->{
            List<Dashboard.Feed> feeds=Dashboard.feeds(this);
            Dashboard.Feed auto=Dashboard.choose(feeds,"");
            String[] labels=new String[feeds.size()+1];
            labels[0]="Automatic  \u00b7  "+(auto==null?"No Nuvio detected":auto.name);
            String current=choices.getString(Dashboard.SOURCE,"");
            int selected=current.isEmpty()?0:-1;
            for(int i=0;i<feeds.size();i++){
                Dashboard.Feed f=feeds.get(i);
                labels[i+1]=f.name+"  ("+f.rows().size()+")\n"+f.pkg;
                if(current.equals(f.pkg))selected=i+1;
            }
            final int checked=selected;
            runOnUiThread(()->{
                if(isFinishing() || isDestroyed() || !hasWindowFocus())return;
                showGlass(new AlertDialog.Builder(this,R.style.GlassDialog)
                    .setTitle("Continue Watching source")
                    .setSingleChoiceItems(labels,checked,(dialog,i)->{
                        if(i==0)choices.edit().remove(Dashboard.SOURCE).apply();
                        else choices.edit().putString(Dashboard.SOURCE,feeds.get(i-1).pkg).apply();
                        changed();refresh();dialog.dismiss();
                    }).create());
            });
        });
    }

    private void refresh() {
        if(wizard){showStep(false);return;}
        ((TextView)findViewById(R.id.snowChoice)).setText("Falling snow  \u00b7  "+
                (choices.getBoolean(DockSnow.KEY,true)?"On":"Off"));
        ((TextView)findViewById(R.id.lightsChoice)).setText("Christmas lights  \u00b7  "+
                (choices.getBoolean(ChristmasLights.KEY,true)?"On":"Off"));
        String source=choices.getString(Dashboard.SOURCE,"");
        ((TextView)findViewById(R.id.continueSource)).setText("Continue Watching source  \u00b7  "+(source.isEmpty()?"Automatic":source));
        String name=Config.load(this).greetingName;
        ((TextView)findViewById(R.id.greetingChoice)).setText("Greeting name  \u00b7  "+(name.isEmpty()?"Hidden":name));
        ((TextView)findViewById(R.id.cityChoice)).setText("Weather location  \u00b7  "+WeatherPill.city(this));
        ((TextView)findViewById(R.id.splashChoice)).setText("Splash animation  \u00b7  "+
                (choices.getBoolean(AstraSplash.KEY,true)?"On":"Off"));
        ((TextView)findViewById(R.id.nowLayout)).setText("Now Playing  ·  "+
                WidgetStyle.read(choices,NowPlaying.SPOTLIGHT).label);
        ((TextView)findViewById(R.id.continueLayout)).setText("Continue Watching  ·  "+
                WidgetStyle.read(choices,Dashboard.SPOTLIGHT).label);
        for (int i = 0; i < columnChoices.length; i++) {
            columnChoices[i].setSelected(columns == i + 4);
        }
        for (int i = 0; i < rowChoices.length; i++) {
            rowChoices[i].setSelected(rowsBelowDock == i);
        }
        for (int i = 0; i < dockChoices.length; i++) {
            dockChoices[i].setSelected(dockOpacity == DOCK_OPACITIES[i]);
        }
        for (int i = 0; i < clockChoices.length; i++) {
            clockChoices[i].setSelected(CLOCK_FORMATS[i].equals(clockFormat));
        }
        ((TextView)findViewById(R.id.saverBrightness)).setText("Screensaver brightness   ·   "+ClockScene.LEVELS[ClockScene.dimLevel(choices)]);
        animationsChoice.setText(getString(R.string.animations_state,
                getString(animations ? R.string.on : R.string.off)));
        advancedChoice.setText(getString(R.string.advanced_effects_state,
                getString(advancedEffects ? R.string.on : R.string.off)));
        advancedChoice.setEnabled(animations);
        advancedChoice.setAlpha(animations ? 1f : 0.5f);
        String wallpaperCurrent = choices.getString(Config.WALLPAPER_CHOICE_KEY, null);
        ((PreferenceRow)wallpaperChoice).wallpaper(BlueWaves.index(wallpaperCurrent));
        wallpaperChoice.setText(getString(R.string.wallpaper_state,
                BlueWaves.label(wallpaperCurrent)));
        openOnStartChoice.setText(getString(R.string.open_on_start_state, openOnStartLabel()));
        followThemeChoice.setSelected(!hasOnTvChoices());
    }

    private boolean hasOnTvChoices() {
        return choices.contains("columns") || choices.contains(Config.ROWS_BELOW_DOCK_KEY)
                || choices.contains("animations") || choices.contains("advanced_effects")
                || choices.contains(Config.WALLPAPER_CHOICE_KEY) || choices.contains(Config.DOCK_OPACITY_KEY)
                || choices.contains(NowPlaying.SPOTLIGHT) || choices.contains(NowPlaying.SPOTLIGHT+"_style") || choices.contains(Dashboard.SOURCE) || choices.contains(Dashboard.SPOTLIGHT) || choices.contains(Dashboard.SPOTLIGHT+"_style") || choices.contains("custom_greeting") || choices.contains("weather_city") || choices.contains(DockSnow.KEY) || choices.contains(ChristmasLights.KEY) || choices.contains(AstraSplash.KEY) || choices.contains(ClockScene.DIM_KEY) || choices.contains(Config.CLOCK_FORMAT_KEY) || choices.contains(OpenOnStart.KEY);
    }

    private void open(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.not_available, Toast.LENGTH_LONG).show();
        }
    }
}
