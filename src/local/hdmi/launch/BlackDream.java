package local.hdmi.launch;

import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.service.dreams.DreamService;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;

// Screensaver: a plain black screen. It starts after screen_off_timeout without key presses;
// if it lasts until the idle limit (30 minutes by default), the power menu opens
// with its 15-second countdown.
public class BlackDream extends DreamService {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable powerOff = () -> {
        Log.d(AutoOff.TAG, "idle in screensaver -> power menu");
        AutoOff.showPowerMenu(this);
        finish();
    };

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        // interactive=true: otherwise the firmware does not deliver key presses to the screensaver window
        setInteractive(true);
        setFullscreen(true);
        setScreenBright(false);
        View v = new View(this);
        v.setBackgroundColor(Color.BLACK);
        setContentView(v);

        // The screensaver already means screen_off_timeout of idle time; count only the rest.
        long total = AutoOff.minutes(this) * 60 * 1000L;
        long before = Settings.System.getLong(getContentResolver(), Settings.System.SCREEN_OFF_TIMEOUT, 300000);
        handler.postDelayed(powerOff, Math.max(60 * 1000L, total - before));
    }

    @Override
    public void onDetachedFromWindow() {
        handler.removeCallbacks(powerOff);
        super.onDetachedFromWindow();
    }

    // Any key on the remote closes the screensaver.
    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_UP) {
            finish();
        }
        return true;
    }
}
