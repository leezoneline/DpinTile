package com.iris.dpintile;

import android.graphics.drawable.Icon;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.widget.Toast;

/** Quick Settings tile that re-enters DP-in without replugging USB-C. */
public final class DpinTileService extends TileService implements Shell.Listener {
    static final String TAG = "DpinTile";

    @Override public void onStartListening() {
        super.onStartListening();
        if (Shell.join(this)) showWorking();
        else updateTile(getString(R.string.tile_label), Tile.STATE_INACTIVE);
    }

    private void showWorking() {
        updateTile(getString(R.string.tile_working), Tile.STATE_UNAVAILABLE);
    }

    @Override public void onClick() {
        super.onClick();
        showWorking();
        Shell.start(this, this);
    }

    @Override public void onDestroy() {
        Shell.detach(this);
        super.onDestroy();
    }

    @Override public void finished(int result) {
        boolean ok = result == R.string.main_ok;
        updateTile(getString(ok ? R.string.tile_label : R.string.tile_failed), Tile.STATE_INACTIVE);
        Toast.makeText(getApplicationContext(), result, Toast.LENGTH_LONG).show();
    }

    private void updateTile(String label, int state) {
        Tile tile = getQsTile();
        if (tile == null || (tile.getState() == state && label.contentEquals(String.valueOf(tile.getLabel())))) return;
        tile.setLabel(label);
        tile.setIcon(Icon.createWithResource(this, R.drawable.ic_tile));
        tile.setState(state);
        tile.updateTile();
    }
}
