package local.hdmi.launch;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;

// Opens the stock HDMI app of the projector and closes itself.
public class Launch extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Intent i = new Intent(Intent.ACTION_MAIN);
        i.setComponent(new ComponentName("com.softwinner.awlivetv",
                "com.softwinner.awlivetv.MainActivity"));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(i);
        } catch (Exception ignored) {
        }
        finish();
    }
}
