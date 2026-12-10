package id.muse.carlauncher;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Daftar semua aplikasi yang bisa diluncurkan, dalam kisi besar ramah sentuh. */
public class AppListActivity extends Activity {

    // Faktor skala layar sama seperti MainActivity (acuan 1024x600).
    private float uiScale = 1f;

    private static class AppItem {
        String label;
        String pkg;
        android.content.ComponentName comp;
        Drawable icon;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        float s = Math.min(dm.widthPixels / 1024f, dm.heightPixels / 600f);
        uiScale = Math.max(0.78f, Math.min(1.9f, s));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(10, 15, 24));
        root.setPadding(sdp(14), sdp(12), sdp(14), sdp(12));

        TextView title = new TextView(this);
        title.setText("Semua Aplikasi");
        title.setTextSize(26 * uiScale);
        title.setTextColor(Color.WHITE);
        title.setPadding(sdp(6), 0, 0, sdp(10));
        root.addView(title);

        final List<AppItem> apps = loadApps();
        GridView grid = new GridView(this);
        // Kolom mengikuti lebar layar: ±1 kolom per 190dp, 4-8 kolom.
        int cols = Math.round(dm.widthPixels / dm.density / 190f);
        grid.setNumColumns(Math.max(4, Math.min(8, cols)));
        grid.setVerticalSpacing(sdp(10));
        grid.setHorizontalSpacing(sdp(10));
        grid.setAdapter(new BaseAdapter() {
            @Override
            public int getCount() { return apps.size(); }

            @Override
            public Object getItem(int position) { return apps.get(position); }

            @Override
            public long getItemId(int position) { return position; }

            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                AppItem item = apps.get(position);
                LinearLayout cell = new LinearLayout(AppListActivity.this);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(Gravity.CENTER);
                cell.setPadding(sdp(8), sdp(12), sdp(8), sdp(12));
                ImageView iv = new ImageView(AppListActivity.this);
                iv.setImageDrawable(item.icon);
                iv.setLayoutParams(new LinearLayout.LayoutParams(sdp(54), sdp(54)));
                cell.addView(iv);
                TextView tv = new TextView(AppListActivity.this);
                tv.setText(item.label);
                tv.setTextColor(Color.WHITE);
                tv.setTextSize(15 * uiScale);
                tv.setGravity(Gravity.CENTER);
                tv.setMaxLines(2);
                cell.addView(tv);
                return cell;
            }
        });
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                AppItem item = apps.get(position);
                // Luncurkan AKTIVITAS PERSIS yang label/ikonnya ditampilkan.
                // Dulu hanya nama paket yang disimpan lalu dibuka lewat
                // getLaunchIntentForPackage — pada aplikasi vendor berisi banyak
                // aktivitas (mis. Restart & Wallpaper dalam satu paket), itu
                // membuka aktivitas bawaan paket, bukan yang diketuk.
                Intent i = new Intent(Intent.ACTION_MAIN);
                i.addCategory(Intent.CATEGORY_LAUNCHER);
                i.setComponent(item.comp);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    startActivity(i);
                } catch (Exception e) {
                    Toast.makeText(AppListActivity.this,
                            item.label + " tidak bisa dibuka dari sini", Toast.LENGTH_SHORT).show();
                }
            }
        });
        root.addView(grid);
        setContentView(root);
    }

    private List<AppItem> loadApps() {
        PackageManager pm = getPackageManager();
        Intent q = new Intent(Intent.ACTION_MAIN);
        q.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> found = pm.queryIntentActivities(q, 0);
        List<AppItem> out = new ArrayList<>();
        for (ResolveInfo ri : found) {
            if (ri.activityInfo.packageName.equals(getPackageName())) continue;
            AppItem it = new AppItem();
            it.label = String.valueOf(ri.loadLabel(pm));
            it.pkg = ri.activityInfo.packageName;
            it.comp = new android.content.ComponentName(
                    ri.activityInfo.packageName, ri.activityInfo.name);
            it.icon = ri.loadIcon(pm);
            out.add(it);
        }
        Collections.sort(out, new Comparator<AppItem>() {
            @Override
            public int compare(AppItem a, AppItem b) {
                return a.label.compareToIgnoreCase(b.label);
            }
        });
        return out;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private int sdp(int v) {
        return Math.round(dp(v) * uiScale);
    }
}
