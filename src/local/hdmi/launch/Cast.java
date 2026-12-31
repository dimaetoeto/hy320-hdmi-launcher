package local.hdmi.launch;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

// Screen mirroring help: how to cast to the projector.
// AirPlay Server runs in the background and opens full screen by itself when a sender connects.
public class Cast extends Activity {
    static final String NAME = "HY320";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setBackgroundDrawable(new ColorDrawable(Color.BLACK));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(dp(120), dp(40), dp(120), dp(40));
        root.setBackgroundColor(Color.BLACK);

        root.addView(text("Screen mirroring", 30, 0xFFEEEEEE, 0));
        root.addView(text(NAME, 44, 0xFFFFFFFF, dp(18)));
        root.addView(text("iPhone / Mac: Control Centre → Screen Mirroring → " + NAME, 18, 0xFFBBBBBB, dp(36)));
        root.addView(text("Video: AirPlay icon in the app → " + NAME + " (smoother)", 18, 0xFFBBBBBB, dp(12)));
        root.addView(text("Back: menu", 15, 0xFF777777, dp(40)));
        setContentView(root);
    }

    private TextView text(String s, int size, int color, int top) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, top, 0, 0);
        return t;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
