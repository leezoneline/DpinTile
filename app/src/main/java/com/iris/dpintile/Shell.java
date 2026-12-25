package com.iris.dpintile;

import android.util.Log;

import java.io.BufferedReader;
import java.io.InputStreamReader;

final class Shell {
    private Shell() {}

    /** Runs the trigger script as root. Blocking; call from a worker thread. */
    static boolean trigger() {
        try {
            Process p = new ProcessBuilder("su", "-c", DpinTileService.TRIGGER)
                    .redirectErrorStream(true).start();
            BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String line;
            while ((line = reader.readLine()) != null) {
                Log.d(DpinTileService.TAG, "su: " + line);
            }
            int rc = p.waitFor();
            Log.i(DpinTileService.TAG, "trigger rc=" + rc);
            return rc == 0;
        } catch (Exception e) {
            Log.w(DpinTileService.TAG, "trigger failed", e);
            return false;
        }
    }
}