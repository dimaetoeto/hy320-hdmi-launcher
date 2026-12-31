package local.hdmi.launch;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

// HOME handler: any HOME press shortly after power-on opens the stock HDMI app,
// later presses open the black menu (Menu).
//
// The HDMI app must not be opened right away on boot: until the TV HAL is ready,
// awlivetv crashes (NPE in sourceInfoLoad) or opens without a picture and never
// starts the stream. So the screen stays black until the system reports
// its HDMI inputs and MIN_BOOT_MS have passed since the kernel started.
public class Home extends Activity {
    static final String TAG = "HdmiHome";
    // AirPlay receiver: AirPlay Server (F-Droid, open source). It starts on boot,
    // AutoOff watches that it stays alive.
    static final String RECEIVER_PKG = "io.github.jqssun.airplay";

    // The firmware and the remote may send HOME/Back after HDMI is already open (seen at second 49).
    private static final long BOOT_WINDOW_MS = 120 * 1000;
    // Before this moment the HDMI app does not start properly (at 27 s it opened without a picture).
    private static final long MIN_BOOT_MS = 35 * 1000;
    // Give the HAL a little more time after the HDMI inputs appear.
    private static final long INPUT_SETTLE_MS = 4 * 1000;
    // Do not wait forever: open HDMI anyway if the inputs never appear.
    private static final long MAX_WAIT_MS = 75 * 1000;
    private static final long POLL_MS = 500;

    private static boolean bootHandled = false;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private long inputsSeenAt = -1;
    private boolean waiting = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AutoOff.start(this);
        route();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        route();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void route() {
        if (waiting) return; // already waiting for HDMI, another HOME changes nothing
        long now = SystemClock.elapsedRealtime();
        // On a slow boot the first HOME also leads to HDMI, even if it comes after the window.
        boolean slowBoot = !bootHandled && now < 3 * 60 * 1000;
        bootHandled = true;
        if (now < BOOT_WINDOW_MS || slowBoot) {
            waiting = true;
            Log.i(TAG, "boot HOME at " + now + " ms, waiting for HDMI inputs");
            handler.post(poll);
        } else {
            open(new Intent(Intent.ACTION_MAIN).setComponent(new ComponentName(this, Menu.class)));
        }
    }

    private final Runnable poll = new Runnable() {
        @Override
        public void run() {
            long now = SystemClock.elapsedRealtime();
            if (inputsSeenAt < 0 && hdmiInputsReady()) {
                inputsSeenAt = now;
                Log.i(TAG, "HDMI inputs ready at " + now + " ms");
            }
            boolean ready = inputsSeenAt >= 0
                    && now - inputsSeenAt >= INPUT_SETTLE_MS
                    && now >= MIN_BOOT_MS;
            if (ready || now >= MAX_WAIT_MS) {
                Log.i(TAG, "opening HDMI at " + now + " ms (ready=" + ready + ")");
                waiting = false;
                Intent i = new Intent(Intent.ACTION_MAIN).setComponent(new ComponentName(
                        "com.softwinner.awlivetv", "com.softwinner.awlivetv.MainActivity"));
                i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK);
                open(i);
            } else {
                handler.postDelayed(this, POLL_MS);
            }
        }
    };

    private boolean hdmiInputsReady() {
        try {
            TvInputManager tim = (TvInputManager) getSystemService(TV_INPUT_SERVICE);
            if (tim == null) return false;
            for (TvInputInfo info : tim.getTvInputList()) {
                if (info.getType() == TvInputInfo.TYPE_HDMI) return true;
            }
        } catch (Exception e) {
            Log.w(TAG, "tv input query failed", e);
        }
        return false;
    }

    private void open(Intent i) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(i);
        } catch (Exception e) {
            Log.w(TAG, "start failed", e);
        }
        finish();
    }
}
