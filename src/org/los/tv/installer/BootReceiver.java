package org.los.tv.installer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;

import java.io.FileWriter;

/**
 * Fallback entry point: if a live session boots already provisioned
 * (reboot after setup — the wizard will not run again), open the
 * installer instead of an empty desktop. The primary path is the
 * direct call from the setup wizard itself (FinishActivity, foreground,
 * no background tricks). Only in live ISO sessions (ro.boot.live).
 */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null
                || !Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            return;
        }
        blog(context, "boot_completed received");
        if (!isLive()) {
            // Installed system, not live: hide ourselves completely
            // (launcher icon + receiver). An app may disable its own
            // components without any permission.
            blog(context, "not live, disabling");
            android.content.ComponentName self =
                    new android.content.ComponentName(
                            context, MainActivity.class);
            android.content.ComponentName recv =
                    new android.content.ComponentName(
                            context, BootReceiver.class);
            android.content.pm.PackageManager pm = context.getPackageManager();
            pm.setComponentEnabledSetting(
                    self,
                    android.content.pm.PackageManager
                            .COMPONENT_ENABLED_STATE_DISABLED,
                    android.content.pm.PackageManager.DONT_KILL_APP);
            pm.setComponentEnabledSetting(
                    recv,
                    android.content.pm.PackageManager
                            .COMPONENT_ENABLED_STATE_DISABLED,
                    android.content.pm.PackageManager.DONT_KILL_APP);
            return;
        }
        if (!provisioned(context)) {
            // Setup not done yet: the wizard itself will start us at
            // its finish line. Nothing to wait for here.
            blog(context, "not provisioned, wizard owns the start");
            return;
        }
        blog(context, "provisioned, starting installer");
        try {
            Intent act = new Intent(context, MainActivity.class);
            act.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(act);
            blog(context, "startActivity sent");
        } catch (Exception e) {
            blog(context, "startActivity failed: " + e);
        }
    }

    private static boolean isLive() {
        try {
            java.lang.Process p = new ProcessBuilder(
                    new String[] {"/system/bin/getprop", "ro.boot.live"})
                    .start();
            byte[] buf = new byte[64];
            int n = p.getInputStream().read(buf);
            p.waitFor();
            return n > 0
                    && new String(buf, 0, n).trim().equals("true");
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean provisioned(Context context) {
        try {
            if (Settings.Global.getInt(
                            context.getContentResolver(),
                            Settings.Global.DEVICE_PROVISIONED,
                            0)
                    == 1) {
                return true;
            }
        } catch (Exception ignored) {
        }
        try {
            return Settings.Secure.getInt(
                            context.getContentResolver(),
                            Settings.Secure.USER_SETUP_COMPLETE,
                            0)
                    == 1;
        } catch (Exception ignored) {
            return false;
        }
    }

    private static void blog(Context context, String s) {
        try (FileWriter w =
                new FileWriter(
                        context.getFilesDir() + "/boot.log", true)) {
            w.write(System.currentTimeMillis() + " " + s + "\n");
        } catch (Exception ignored) {
        }
    }
}
