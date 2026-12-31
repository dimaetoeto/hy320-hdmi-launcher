package local.hdmi.launch;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.database.ContentObserver;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;

// Auto power-off on HDMI: if HDMI is open and there is no signal for N minutes in a row (30 by default),
// the stock power menu opens with its 15-second countdown.
// Idle time in the menu and in apps is handled by BlackDream (the screensaver).
public class AutoOff extends Service {
    static final String TAG = "HdmiAutoOff";
    static final String HDMI_PKG = "com.softwinner.awlivetv";
    static final String SIGNAL_ACTION = "android.intent.action.TIF_SIGNAL_CHANGE";
    static final long CHECK_MS = 60 * 1000;

    private final Handler handler = new Handler(Looper.getMainLooper());
    // null: signal state unknown (treated as "signal present" so the device is not switched off by mistake)
    private Boolean hasSignal = null;
    private long noSignalSince = 0;

    private final BroadcastReceiver signalReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            int id = intent.getIntExtra("signal_id", -1);
            int h = intent.getIntExtra("hsize", 0);
            boolean signal = id != 0 || h > 0;
            // a repeated message with the same state does not reset the countdown
            if (hasSignal != null && hasSignal == signal) return;
            hasSignal = signal;
            noSignalSince = signal ? 0 : SystemClock.elapsedRealtime();
            Log.d(TAG, "signal_id=" + id + " hsize=" + h + " -> hasSignal=" + signal);
        }
    };

    private final Runnable check = new Runnable() {
        @Override
        public void run() {
            try {
                long limit = minutes(AutoOff.this) * 60 * 1000L;
                boolean onHdmi = HDMI_PKG.equals(foregroundPackage());
                if (onHdmi && Boolean.FALSE.equals(hasSignal)
                        && SystemClock.elapsedRealtime() - noSignalSince >= limit) {
                    Log.d(TAG, "no HDMI signal for " + limit / 60000 + " min -> power menu");
                    noSignalSince = SystemClock.elapsedRealtime(); // if cancelled, wait another N minutes
                    showPowerMenu(AutoOff.this);
                }
            } finally {
                handler.postDelayed(this, CHECK_MS);
            }
        }
    };

    // The stock launcher restores its own screensaver on start; keep our black one.
    static final String DREAM = "local.hdmi.launch/.BlackDream";
    private final ContentObserver dreamGuard = new ContentObserver(handler) {
        @Override
        public void onChange(boolean selfChange) {
            enforceDream();
        }
    };

    private void enforceDream() {
        try {
            ContentResolver cr = getContentResolver();
            for (String key : new String[]{"screensaver_components", "screensaver_default_component"}) {
                if (!DREAM.equals(Settings.Secure.getString(cr, key))) {
                    Settings.Secure.putString(cr, key, DREAM);
                    Log.d(TAG, key + " restored to " + DREAM);
                }
            }
        } catch (SecurityException e) {
            Log.w(TAG, "no WRITE_SECURE_SETTINGS (adb shell pm grant local.hdmi.launch android.permission.WRITE_SECURE_SETTINGS)");
        }
    }

    // Watchdog for AirPlay Server: once a minute look for its mDNS announcement (Cast.NAME).
    // Do not connect to the receiver itself: it takes any connection for a sender and opens its screen..
    // No announcement in two checks in a row: restart it through its BootReceiver.
    static final long RECEIVER_CHECK_MS = 60 * 1000;
    static final long DISCOVERY_MS = 6000;
    private int receiverMisses = 0;
    private final Runnable receiverWatch = new Runnable() {
        @Override
        public void run() {
            handler.postDelayed(this, RECEIVER_CHECK_MS);
            final android.net.nsd.NsdManager nsd = getSystemService(android.net.nsd.NsdManager.class);
            final boolean[] found = {false};
            final android.net.nsd.NsdManager.DiscoveryListener l = new android.net.nsd.NsdManager.DiscoveryListener() {
                @Override public void onServiceFound(android.net.nsd.NsdServiceInfo si) {
                    if (Cast.NAME.equals(si.getServiceName())) found[0] = true;
                }
                @Override public void onStartDiscoveryFailed(String t, int e) { found[0] = true; } // cannot check, leave it alone
                @Override public void onStopDiscoveryFailed(String t, int e) { }
                @Override public void onDiscoveryStarted(String t) { }
                @Override public void onDiscoveryStopped(String t) { }
                @Override public void onServiceLost(android.net.nsd.NsdServiceInfo si) { }
            };
            try {
                nsd.discoverServices("_airplay._tcp", android.net.nsd.NsdManager.PROTOCOL_DNS_SD, l);
            } catch (Exception e) {
                return;
            }
            handler.postDelayed(() -> {
                try { nsd.stopServiceDiscovery(l); } catch (Exception ignored) { }
                onReceiverCheck(found[0]);
            }, DISCOVERY_MS);
        }
    };

    private void onReceiverCheck(boolean alive) {
        if (alive) { receiverMisses = 0; return; }
        if (getPackageManager().getLaunchIntentForPackage(Home.RECEIVER_PKG) == null
                && getPackageManager().getLeanbackLaunchIntentForPackage(Home.RECEIVER_PKG) == null) return;
        if (++receiverMisses < 2) return;
        receiverMisses = 0;
        Log.d(TAG, "AirPlay receiver down -> restart");
        try {
            sendBroadcast(new Intent("android.intent.action.QUICKBOOT_POWERON")
                    .setComponent(new ComponentName(Home.RECEIVER_PKG, Home.RECEIVER_PKG + ".BootReceiver"))
                    .addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES | Intent.FLAG_RECEIVER_FOREGROUND));
        } catch (Exception e) {
            Log.w(TAG, "receiver restart failed", e);
        }
    }

    static int minutes(Context c) {
        return Settings.Global.getInt(c.getContentResolver(), "local_autooff_minutes", 30);
    }

    static void showPowerMenu(Context c) {
        try {
            c.startActivity(new Intent(Intent.ACTION_MAIN)
                    .setComponent(new ComponentName("com.htc.closedialog", "com.htc.closedialog.MainActivity"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            Log.w(TAG, "power menu failed", e);
        }
    }

    private String foregroundPackage() {
        UsageStatsManager usm = (UsageStatsManager) getSystemService(USAGE_STATS_SERVICE);
        long now = System.currentTimeMillis();
        UsageEvents events = usm.queryEvents(now - 6 * 60 * 60 * 1000L, now);
        UsageEvents.Event e = new UsageEvents.Event();
        String pkg = null;
        while (events.hasNextEvent()) {
            events.getNextEvent(e);
            if (e.getEventType() == UsageEvents.Event.ACTIVITY_RESUMED) pkg = e.getPackageName();
        }
        return pkg;
    }

    static void start(Context c) {
        try {
            c.startForegroundService(new Intent(c, AutoOff.class));
        } catch (Exception e) {
            Log.w(TAG, "start failed", e);
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("autooff", "Auto power-off",
                NotificationManager.IMPORTANCE_MIN));
        startForeground(1, new Notification.Builder(this, "autooff")
                .setContentTitle("HDMI auto power-off")
                .setSmallIcon(R.drawable.icon)
                .build());
        registerReceiver(signalReceiver, new IntentFilter(SIGNAL_ACTION));
        handler.postDelayed(check, CHECK_MS);
        handler.postDelayed(receiverWatch, RECEIVER_CHECK_MS);
        enforceDream();
        getContentResolver().registerContentObserver(
                Settings.Secure.getUriFor("screensaver_components"), false, dreamGuard);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(check);
        handler.removeCallbacks(receiverWatch);
        unregisterReceiver(signalReceiver);
        getContentResolver().unregisterContentObserver(dreamGuard);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
