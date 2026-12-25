package com.iris.dpintile;

import android.graphics.drawable.Icon;
import android.os.Handler;
import android.os.Looper;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.util.Log;
import android.widget.Toast;

/** Quick Settings tile that re-enters DP-in without replugging USB-C. */
public final class DpinTileService extends TileService {
    static final String TAG = "DpinTile";

    /**
     * Runs as root through su. Fakes one DP-in unplug/plug pair so com.milink.service
     * takes its 5-second quick-reconnect path; if that did not enter display mode,
     * sends the app's internal enter-monitor broadcast from com.milink.service's uid.
     * Exits 0 only when mDpInMonitorMode is true afterwards.
     */
    static final String TRIGGER =
        "PKG=com.milink.service; " +
        "ACTION=miui.intent.action.ACTION_USB_DP_IN_STATE_CHANGED; " +
        "EXTRA=miui.intent.extra.EXTRA_USB_DP_IN_STATE; " +
        "AM=/system/bin/am; " +
        "$AM broadcast -a $ACTION -p $PKG --ei $EXTRA 0 >/dev/null 2>&1; " +
        "sleep 1; " +
        "$AM broadcast -a $ACTION -p $PKG --ei $EXTRA 1 >/dev/null 2>&1; " +
        "sleep 2; " +
        "if ! /system/bin/dumpsys input 2>/dev/null | grep -q 'mDpInMonitorMode=true'; then " +
        "UID=$(/system/bin/pm list packages -U 2>/dev/null | grep -F \"$PKG\" | head -n 1 | tr ' ' '\\n' | grep '^uid:' | cut -d: -f2); " +
        "if [ -n \"$UID\" ]; then su \"$UID\" -c \"$AM broadcast -a com.milink.service.notification.enter_monitor -p $PKG\" >/dev/null 2>&1; fi; " +
        "sleep 2; " +
        "fi; " +
        "/system/bin/dumpsys input 2>/dev/null | grep -q 'mDpInMonitorMode=true'";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean working;

    @Override
    public void onStartListening() {
        super.onStartListening();
        if (!working) updateTile(getString(R.string.tile_label), Tile.STATE_INACTIVE);
    }

    @Override
    public void onClick() {
        super.onClick();
        if (working) return;
        working = true;
        updateTile(getString(R.string.tile_working), Tile.STATE_UNAVAILABLE);
        new Thread(() -> {
            final boolean ok = Shell.trigger();
            handler.post(() -> {
                working = false;
                updateTile(ok ? getString(R.string.tile_label) : getString(R.string.tile_failed),
                        ok ? Tile.STATE_INACTIVE : Tile.STATE_UNAVAILABLE);
                Toast.makeText(getApplicationContext(), ok ? R.string.main_ok : R.string.main_fail, Toast.LENGTH_SHORT).show();
            });
        }, "dpin-trigger-tile").start();
    }

    private void updateTile(String label, int state) {
        Tile tile = getQsTile();
        if (tile == null) return;
        tile.setLabel(label);
        tile.setIcon(Icon.createWithResource(this, R.drawable.ic_tile));
        tile.setState(state);
        tile.updateTile();
    }
}