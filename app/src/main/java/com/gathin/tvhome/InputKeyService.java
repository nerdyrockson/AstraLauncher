package com.gathin.tvhome;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.view.KeyEvent;
import java.util.function.BooleanSupplier;

/** Input handling runs after user-defined remote mappings in the shared service. */
final class InputKeyService {
    private static final String ACTION_VIEW_INPUTS="com.android.tv.action.VIEW_INPUTS";
    private final HomeKeyService host;
    private final Config config;

    InputKeyService(HomeKeyService host,Config config){
        this.host=host;
        this.config=config;
    }
    boolean filtersKeys(){return config.keyFilter;}
    private boolean isInputKey(int keyCode) {
        if (keyCode == KeyEvent.KEYCODE_TV || keyCode == KeyEvent.KEYCODE_TV_INPUT) return true;
        for (int code : config.inputKeycodes) if (keyCode == code) return true;
        return false;
    }

    /** True when the stock input switcher must open: no vendor panel is configured or it did not start. */
    static boolean needsInputsFallback(String panelService, BooleanSupplier openPanel) {
        return panelService.isEmpty() || !openPanel.getAsBoolean();
    }

    boolean handle(KeyEvent event) {
        if (!isInputKey(event.getKeyCode())) return false;
        if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) {
            try {
                if (needsInputsFallback(config.sourcePanelService, () -> MainActivity.openSourcePanel(host,
                        config.sourcePanelService, config.sourcePanelAction, config.sourcePanelExtra))) {
                    host.startActivity(new Intent(ACTION_VIEW_INPUTS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                }
            } catch (ActivityNotFoundException | SecurityException ignored) {
            }
        }
        return true;
    }

    /** Unbound by Android: the user turned the helper off, so Home doesn't put it back (ServiceRepair). */
}
