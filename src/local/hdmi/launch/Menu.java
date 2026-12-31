package local.hdmi.launch;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Minimal black menu: pinned tiles (HDMI, apps, quick settings), everything else below.
public class Menu extends Activity {
    static final String STOCK_PKG = "com.htc.htclauncherhighenglishd08";
    static final String STOCK_HOME = "com.htc.activity.HomeActivity";
    static final String PROJ_SETTINGS_PKG = "com.htc.htcsettings";
    // The stock casting receivers do not work here (their AirPlay licence never activates), so they are hidden.
    static final java.util.Set<String> HIDDEN = new java.util.HashSet<>(java.util.Arrays.asList(
            "com.toofifi.lineserver", "com.htc.samescreen"));

    static class Item {
        String label;
        Drawable icon;
        Intent intent;
    }

    private final List<Item> items = new ArrayList<>();
    private Adapter adapter;
    private GridView grid;
    private boolean focusHdmi = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AutoOff.start(this);
        getWindow().setBackgroundDrawable(new ColorDrawable(Color.BLACK));

        grid = new GridView(this);
        grid.setNumColumns(5);
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setHorizontalSpacing(dp(20));
        grid.setVerticalSpacing(dp(16));
        grid.setPadding(dp(56), dp(28), dp(56), dp(28));
        grid.setClipToPadding(false);
        grid.setSelector(new ColorDrawable(Color.TRANSPARENT));
        grid.setBackgroundColor(Color.BLACK);
        adapter = new Adapter();
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((parent, view, position, id) -> open(items.get(position)));
        setContentView(grid);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadItems();
        adapter.notifyDataSetChanged();
        grid.requestFocus();
        // Focus HDMI only when opened with Home; after Back the previous tile keeps the focus.
        if (focusHdmi) {
            grid.setSelection(HDMI_POS);
            focusHdmi = false;
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        focusHdmi = true;
    }

    // Position of the HDMI tile, focused when the menu opens.
    static final int HDMI_POS = 1;

    private void loadItems() {
        items.clear();
        PackageManager pm = getPackageManager();

        // All apps with a launcher icon (TV and regular), without duplicates
        List<ResolveInfo> found = new ArrayList<>();
        found.addAll(pm.queryIntentActivities(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER), 0));
        found.addAll(pm.queryIntentActivities(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0));
        Map<String, Item> apps = new LinkedHashMap<>();
        for (ResolveInfo ri : found) {
            String pkg = ri.activityInfo.packageName;
            if (apps.containsKey(pkg) || pkg.equals(getPackageName()) || pkg.equals(STOCK_PKG) || HIDDEN.contains(pkg)) continue;
            Intent launch = pm.getLeanbackLaunchIntentForPackage(pkg);
            if (launch == null) launch = pm.getLaunchIntentForPackage(pkg);
            if (launch == null) continue;
            Item it = new Item();
            it.label = PROJ_SETTINGS_PKG.equals(pkg) ? "Settings" : String.valueOf(ri.loadLabel(pm));
            it.icon = ri.loadIcon(pm);
            it.intent = launch;
            apps.put(pkg, it);
        }

        // Row 1: media player, HDMI, screen mirroring, Chrome, Google Play
        items.add(app(apps, "org.videolan.vlc"));
        Item hdmi = new Item();
        hdmi.label = "HDMI";
        hdmi.icon = getDrawable(R.drawable.icon);
        hdmi.intent = new Intent(Intent.ACTION_MAIN).setComponent(
                new ComponentName("com.softwinner.awlivetv", "com.softwinner.awlivetv.MainActivity"));
        items.add(hdmi);
        // Screen mirroring (the receiver runs in the background; the tile opens a help screen)
        Item cast = app(apps, Home.RECEIVER_PKG);
        if (cast.intent != null) {
            cast.label = "Screen mirroring";
            cast.intent = new Intent(this, Cast.class);
        }
        items.add(cast);
        items.add(app(apps, "com.android.chrome"));
        items.add(app(apps, "com.android.vending"));

        // Row 2: YouTube, settings, picture, keystone, sound
        items.add(app(apps, "com.google.android.youtube.tv"));
        items.add(app(apps, PROJ_SETTINGS_PKG));
        // Stock settings screens open in a clean task so that Back returns to this menu
        items.add(shortcut("Picture", R.drawable.ic_picture, new Intent(Intent.ACTION_MAIN)
                .setComponent(new ComponentName(PROJ_SETTINGS_PKG, "com.htc.activity.PictureModeActivity"))
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)));
        items.add(shortcut("Keystone", R.drawable.ic_keystone, new Intent("action.htcsettings.prjsettings")
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)));
        items.add(shortcut("Sound", R.drawable.ic_sound, new Intent(this, Sound.class)));

        // Row 3 and below: all other apps, alphabetically
        List<Item> rest = new ArrayList<>(apps.values());
        Collections.sort(rest, (a, b) -> a.label.compareToIgnoreCase(b.label));
        items.addAll(rest);

        // The stock projector menu goes last
        Item stock = new Item();
        stock.label = "Stock menu";
        stock.icon = getDrawable(android.R.drawable.ic_menu_more);
        stock.intent = new Intent(Intent.ACTION_MAIN).setComponent(new ComponentName(STOCK_PKG, STOCK_HOME));
        items.add(stock);
    }

    // A pinned app; an empty cell if it is not installed, so the layout does not shift.
    private Item app(Map<String, Item> apps, String pkg) {
        Item it = apps.remove(pkg);
        return it != null ? it : new Item();
    }

    private Item shortcut(String label, int icon, Intent intent) {
        Item it = new Item();
        it.label = label;
        it.icon = getDrawable(icon);
        it.intent = intent;
        return it;
    }

    private void open(Item it) {
        if (it.intent == null) return;
        try {
            startActivity(new Intent(it.intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception ignored) {
        }
    }

    // Back does not close the menu (it is the home screen).
    @Override
    public void onBackPressed() {
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private Drawable tileBg() {
        GradientDrawable normal = new GradientDrawable();
        normal.setColor(0xFF161616);
        normal.setCornerRadius(dp(14));
        GradientDrawable focused = new GradientDrawable();
        focused.setColor(0xFF2A2A2A);
        focused.setCornerRadius(dp(14));
        focused.setStroke(dp(3), 0xFFE5E5E5);
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, focused);
        s.addState(new int[]{android.R.attr.state_selected}, focused);
        s.addState(new int[]{android.R.attr.state_pressed}, focused);
        s.addState(new int[]{}, normal);
        return s;
    }

    class Adapter extends BaseAdapter {
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int i) { return items.get(i); }
        @Override public long getItemId(int i) { return i; }
        // Empty cells cannot be selected with the remote.
        @Override public boolean areAllItemsEnabled() { return false; }
        @Override public boolean isEnabled(int i) { return items.get(i).intent != null; }

        @Override
        public View getView(int position, View convert, ViewGroup parent) {
            if (items.get(position).intent == null) {
                View empty = new View(Menu.this);
                empty.setMinimumHeight(dp(112));
                return empty;
            }
            LinearLayout tile = new LinearLayout(Menu.this);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.CENTER);
            tile.setPadding(dp(10), dp(12), dp(10), dp(10));
            tile.setBackground(tileBg());
            tile.setMinimumHeight(dp(112));

            ImageView img = new ImageView(Menu.this);
            img.setImageDrawable(items.get(position).icon);
            img.setScaleType(ImageView.ScaleType.FIT_CENTER);
            tile.addView(img, new LinearLayout.LayoutParams(dp(56), dp(56)));

            TextView label = new TextView(Menu.this);
            label.setText(items.get(position).label);
            label.setTextColor(0xFFDDDDDD);
            label.setTextSize(15);
            label.setSingleLine(true);
            label.setGravity(Gravity.CENTER);
            label.setPadding(0, dp(10), 0, 0);
            tile.addView(label, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            return tile;
        }
    }
}
