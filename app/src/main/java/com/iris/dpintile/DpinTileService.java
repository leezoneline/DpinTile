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
     * takes its quick-reconnect path; if that did not enter display mode, sends the
     * app's internal enter-monitor broadcast from com.milink.service's uid. Exits 0
     * only after a fresh Preview started log or an active Camera 5 stream with frames
     * confirms that the DP-in preview is actually running.
     */
    static final String TRIGGER =
        "PKG=com.milink.service\n" +
        "ACTION=miui.intent.action.ACTION_USB_DP_IN_STATE_CHANGED\n" +
        "EXTRA=miui.intent.extra.EXTRA_USB_DP_IN_STATE\n" +
        "AM=/system/bin/am\n" +
        "LOG=/system/bin/logcat\n" +
        "AWK=/system/bin/awk\n" +
        "base=$($LOG -d -v epoch -s DPIN:* 2>/dev/null | /system/bin/grep \"Preview started\" | /system/bin/tail -n 1 | $AWK '{print $1}')\n" +
        "case \"$base\" in \"\"|*[!0-9.]*) base=0;; esac\n" +
        "$AM broadcast -a $ACTION -p $PKG --ei $EXTRA 0 >/dev/null 2>&1\n" +
        "sleep 1\n" +
        "$AM broadcast -a $ACTION -p $PKG --ei $EXTRA 1 >/dev/null 2>&1\n" +
        "sleep 2\n" +
        "if ! /system/bin/dumpsys input 2>/dev/null | /system/bin/grep -q \"mDpInMonitorMode=true\"; then\n" +
        "  UID=$(/system/bin/pm list packages -U 2>/dev/null | /system/bin/grep -F \"$PKG\" | /system/bin/head -n 1 | /system/bin/tr \" \" \"\\n\" | /system/bin/grep \"^uid:\" | /system/bin/cut -d: -f2)\n" +
        "  if [ -n \"$UID\" ]; then su \"$UID\" -c \"$AM broadcast -a com.milink.service.notification.enter_monitor -p $PKG\" >/dev/null 2>&1; fi\n" +
        "  sleep 2\n" +
        "fi\n" +
        "i=0; ok=0\n" +
        "while [ $i -lt 30 ]; do\n" +
        "  sleep 1; i=$((i+1))\n" +
        "  cur=$($LOG -d -v epoch -s DPIN:* 2>/dev/null | /system/bin/grep \"Preview started\" | /system/bin/tail -n 1 | $AWK '{print $1}')\n" +
        "  if [ -n \"$cur\" ] && $AWK -v c=\"$cur\" -v b=\"$base\" 'BEGIN{exit !(c>b)}' 2>/dev/null; then ok=1; break; fi\n" +
        "done\n" +
        "if [ $ok -ne 1 ]; then\n" +
        "  CAM=/data/local/tmp/.dpintile_cam.$$\n" +
        "  if /system/bin/timeout 6 /system/bin/dumpsys media.camera > \"$CAM\" 2>/dev/null; then\n" +
        "    if /system/bin/grep -q \"Dims: 3408 x 2272\" \"$CAM\" && /system/bin/grep -Eq \"Frames produced: [1-9][0-9]*\" \"$CAM\"; then ok=1; fi\n" +
        "  fi\n" +
        "  rm -f \"$CAM\"\n" +
        "fi\n" +
        "echo \"dpintile trigger ok=$ok\"\n" +
        "[ $ok -eq 1 ]\n";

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