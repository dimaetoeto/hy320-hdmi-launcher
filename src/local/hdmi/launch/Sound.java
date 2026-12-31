package local.hdmi.launch;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.media.AudioManager;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

// Quick sound screen: volume with the left/right keys and output selection (a stock screen).
public class Sound extends Activity {
    private AudioManager audio;
    private TextView value;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setBackgroundDrawable(new ColorDrawable(Color.BLACK));
        audio = (AudioManager) getSystemService(AUDIO_SERVICE);
        int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(dp(160), dp(40), dp(160), dp(40));
        root.setBackgroundColor(Color.BLACK);

        TextView title = new TextView(this);
        title.setText("Sound");
        title.setTextColor(0xFFEEEEEE);
        title.setTextSize(26);
        root.addView(title);

        value = new TextView(this);
        value.setTextColor(0xFFBBBBBB);
        value.setTextSize(18);
        value.setPadding(0, dp(20), 0, dp(8));
        root.addView(value);

        SeekBar bar = new SeekBar(this);
        bar.setMax(max);
        bar.setKeyProgressIncrement(1);
        bar.setProgress(audio.getStreamVolume(AudioManager.STREAM_MUSIC));
        bar.setBackground(focusBg());
        bar.setPadding(dp(24), dp(18), dp(24), dp(18));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                if (fromUser) audio.setStreamVolume(AudioManager.STREAM_MUSIC, p, 0);
                showValue(p, max);
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        });
        root.addView(bar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        showValue(bar.getProgress(), max);

        Button output = new Button(this);
        output.setText("Sound output (speaker / headphones / ARC)");
        output.setAllCaps(false);
        output.setTextColor(0xFFEEEEEE);
        output.setTextSize(17);
        output.setBackground(focusBg());
        output.setPadding(dp(24), dp(16), dp(24), dp(16));
        output.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_MAIN).setComponent(new ComponentName(
                        "com.htc.htcsettings", "com.htc.activity.SoundChannelActivity")));
            } catch (Exception ignored) {
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(28);
        root.addView(output, lp);

        TextView hint = new TextView(this);
        hint.setText("← → volume   ·   Back: menu");
        hint.setTextColor(0xFF777777);
        hint.setTextSize(14);
        hint.setPadding(0, dp(28), 0, 0);
        root.addView(hint);

        setContentView(root);
        bar.requestFocus();
    }

    private void showValue(int p, int max) {
        value.setText("Volume: " + Math.round(100f * p / Math.max(1, max)) + "%");
    }

    private StateListDrawable focusBg() {
        GradientDrawable normal = new GradientDrawable();
        normal.setColor(0xFF161616);
        normal.setCornerRadius(dp(12));
        GradientDrawable focused = new GradientDrawable();
        focused.setColor(0xFF2A2A2A);
        focused.setCornerRadius(dp(12));
        focused.setStroke(dp(3), 0xFFE5E5E5);
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, focused);
        s.addState(new int[]{}, normal);
        return s;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
