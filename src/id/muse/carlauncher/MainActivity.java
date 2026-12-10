package id.muse.carlauncher;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.TimeZone;
import java.util.Locale;

/**
 * Muse Car Launcher — layar utama head unit:
 * jam besar + tanggal, kecepatan GPS besar, dan ubin pintasan aplikasi.
 * Semua tampilan dibangun terprogram (tanpa dependensi tambahan).
 */
public class MainActivity extends Activity implements LocationListener {

    private TextView clockView;
    private TextView dateView;
    private TextView speedView;
    private TextView gpsStatusView;
    private TextView musicTitle;
    private TextView musicArtist;
    private ImageView playBtn;
    private android.media.session.MediaSessionManager sessionManager;
    private android.media.session.MediaController ytController;
    private boolean ytPlaying = false;
    private final Handler handler = new Handler();
    private LocationManager locationManager;
    private boolean gpsActive = false;

    // ------------------------------------------------------------ Tema (Auto / Terang / Gelap)
    private static final String THEME_AUTO = "auto";
    private static final String THEME_LIGHT = "terang";
    private static final String THEME_DARK = "gelap";
    private String themeMode = THEME_AUTO;
    private boolean darkTheme = true;

    // Faktor skala layar (7/10/12 inci) — dihitung computeUiScale().
    private float uiScale = 1f;

    // Palet aktif — diisi applyPalette() dari tema yang sedang berlaku.
    private int cScrim, cPanelSpeed, cPanel, cPanelStrong, cStroke;
    private int cText, cTextDate, cTextDim, cTextFaint, cAccent, cIcon, cIconHole, cShadow;

    // Acuan tampilan yang warnanya diganti langsung saat tema berubah.
    private View scrimView;
    private LinearLayout speedBox, mapFrame, musicBar;
    private TextView unitView, themeView;
    private ImageView artView, prevBtn, nextBtn;
    private boolean artIsNote = false;
    private final java.util.List<TextView> tileLabels = new java.util.ArrayList<>();
    private final java.util.List<ImageView> themedIcons = new java.util.ArrayList<>();
    private final java.util.List<Integer> themedIconKinds = new java.util.ArrayList<>();
    private static final int ICON_GEAR = 1, ICON_PHONE = 2, ICON_GRID = 3;

    private void loadTheme() {
        themeMode = prefs().getString("theme_mode", THEME_AUTO);
        darkTheme = resolveDark();
        applyPalette();
    }

    /** Tema gelap berlaku? Auto = gelap pukul 18.00-05.59, terang di luar itu. */
    private boolean resolveDark() {
        if (THEME_LIGHT.equals(themeMode)) return false;
        if (THEME_DARK.equals(themeMode)) return true;
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        return h < 6 || h >= 18;
    }

    private void applyPalette() {
        if (darkTheme) {
            cScrim = Color.argb(104, 5, 9, 16);
            cPanelSpeed = Color.argb(148, 16, 24, 38);
            cPanel = Color.argb(160, 10, 15, 24);
            cPanelStrong = Color.argb(168, 10, 15, 24);
            cStroke = Color.argb(36, 255, 255, 255);
            cText = Color.WHITE;
            cTextDate = Color.rgb(203, 213, 225);
            cTextDim = Color.rgb(160, 175, 195);
            cTextFaint = Color.rgb(120, 135, 155);
            cAccent = Color.rgb(94, 234, 212);
            cIcon = Color.rgb(226, 232, 240);
            cIconHole = Color.rgb(22, 32, 48);
            cShadow = Color.argb(170, 0, 0, 0);
        } else {
            cScrim = Color.argb(92, 240, 244, 248);
            cPanelSpeed = Color.argb(205, 255, 255, 255);
            cPanel = Color.argb(212, 255, 255, 255);
            cPanelStrong = Color.argb(218, 255, 255, 255);
            cStroke = Color.argb(52, 13, 38, 58);
            cText = Color.rgb(13, 27, 42);
            cTextDate = Color.rgb(51, 65, 85);
            cTextDim = Color.rgb(71, 85, 105);
            cTextFaint = Color.rgb(100, 116, 139);
            cAccent = Color.rgb(13, 148, 136);
            cIcon = Color.rgb(23, 42, 61);
            cIconHole = Color.rgb(240, 245, 248);
            cShadow = Color.argb(140, 255, 255, 255);
        }
    }

    private Drawable themedIcon(int kind) {
        switch (kind) {
            case ICON_GEAR: return gearIcon();
            case ICON_PHONE: return phoneIcon();
            case ICON_GRID: return gridIcon();
            default: return null;
        }
    }

    /** Terapkan tema ke semua tampilan yang sudah dibangun, tanpa membangun ulang layar. */
    private void applyTheme() {
        darkTheme = resolveDark();
        applyPalette();
        if (scrimView != null) scrimView.setBackgroundColor(cScrim);
        if (clockView != null) {
            clockView.setTextColor(cText);
            clockView.setShadowLayer(8f, 0f, 3f, cShadow);
            dateView.setTextColor(cTextDate);
            dateView.setShadowLayer(6f, 0f, 2f, cShadow);
        }
        if (speedBox != null) {
            speedBox.setBackground(panelBg(cPanelSpeed, 18));
            speedView.setTextColor(cAccent);
            unitView.setTextColor(cTextDim);
            gpsStatusView.setTextColor(cTextFaint);
        }
        if (mapFrame != null) mapFrame.setBackground(panelBg(cPanel, 18));
        if (musicBar != null) {
            musicBar.setBackground(panelBg(cPanelStrong, 18));
            musicTitle.setTextColor(cText);
            musicArtist.setTextColor(cTextDim);
        }
        for (TextView t : tileLabels) {
            t.setTextColor(cText);
            t.setShadowLayer(6f, 0f, 2f, cShadow);
        }
        for (int i = 0; i < themedIcons.size(); i++) {
            themedIcons.get(i).setImageDrawable(themedIcon(themedIconKinds.get(i)));
        }
        if (prevBtn != null) prevBtn.setImageDrawable(prevIcon());
        if (playBtn != null) playBtn.setImageDrawable(ytPlaying ? pauseIcon() : playIcon());
        if (nextBtn != null) nextBtn.setImageDrawable(nextIcon());
        if (artView != null && artIsNote) artView.setImageDrawable(noteIcon());
        if (mapPanel != null) mapPanel.setDarkMode(darkTheme);
        refreshThemeLabel();
    }

    private void refreshThemeLabel() {
        if (themeView == null) return;
        String label = THEME_LIGHT.equals(themeMode) ? "Terang"
                : THEME_DARK.equals(themeMode) ? "Gelap" : "Auto";
        String eff = THEME_AUTO.equals(themeMode) ? (darkTheme ? " · Gelap" : " · Terang") : "";
        themeView.setText("Tema: " + label + eff + "  ▾");
        themeView.setTextColor(cText);
        themeView.setBackground(panelBg(cPanelStrong, 14));
    }

    private void showThemeChooser() {
        final String[] items = {"Auto (siang terang, malam gelap)", "Terang", "Gelap"};
        new AlertDialog.Builder(this)
                .setTitle("Tema launcher")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        themeMode = which == 1 ? THEME_LIGHT : which == 2 ? THEME_DARK : THEME_AUTO;
                        prefs().edit().putString("theme_mode", themeMode).apply();
                        applyTheme();
                        Toast.makeText(MainActivity.this, "Tema: " + items[which],
                                Toast.LENGTH_SHORT).show();
                    }
                }).show();
    }

    private final Runnable clockTick = new Runnable() {
        @Override
        public void run() {
            if (THEME_AUTO.equals(themeMode) && resolveDark() != darkTheme) applyTheme();
            Date now = new Date();
            clockView.setText(new SimpleDateFormat("HH:mm", Locale.US).format(now));
            dateView.setText(new SimpleDateFormat("EEEE, d MMMM yyyy", new Locale("id", "ID")).format(now)
                    + "  ·  " + new SimpleDateFormat("ss", Locale.US).format(now) + " dtk");
            handler.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        computeUiScale();
        loadTheme();
        buildUi();
        refreshThemeLabel();
        if (mapPanel != null) mapPanel.setDarkMode(darkTheme);
        handler.post(clockTick);
        ensureLocationPermission();
        initMusic();
        initPrayer();
    }

    // ------------------------------------------------------------ UI
    private MapPanelView mapPanel;

    private void buildUi() {
        // Latar: wallpaper pemandangan + lapisan gelap agar teks tetap terbaca
        android.widget.FrameLayout frame = new android.widget.FrameLayout(this);
        ImageView wp = new ImageView(this);
        wp.setImageResource(R.drawable.wallpaper);
        wp.setScaleType(ImageView.ScaleType.CENTER_CROP);
        frame.addView(wp, new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
        scrimView = new View(this);
        scrimView.setBackgroundColor(cScrim);
        frame.addView(scrimView, new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.HORIZONTAL);
        content.setPadding(sdp(16), sdp(12), sdp(16), sdp(12));
        frame.addView(content, new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT));

        // ---- Panel kiri: jam + kecepatan + ubin
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1.35f));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1.0f));

        LinearLayout clockBox = new LinearLayout(this);
        clockBox.setOrientation(LinearLayout.VERTICAL);
        clockBox.setGravity(Gravity.CENTER_VERTICAL);
        clockBox.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        clockView = text("00:00", 84, cText, true);
        clockView.setShadowLayer(8f, 0f, 3f, cShadow);
        dateView = text("", 22, cTextDate, false);
        dateView.setShadowLayer(6f, 0f, 2f, cShadow);
        clockBox.addView(clockView);
        clockBox.addView(dateView);
        top.addView(clockBox);

        speedBox = new LinearLayout(this);
        speedBox.setOrientation(LinearLayout.VERTICAL);
        speedBox.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams speedLp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        speedLp.setMargins(sdp(10), 0, 0, 0);
        speedBox.setLayoutParams(speedLp);
        speedBox.setBackground(panelBg(cPanelSpeed, 18));
        speedView = text("\u2014", 88, cAccent, true);
        speedView.setGravity(Gravity.CENTER);
        unitView = text("km/jam", 21, cTextDim, false);
        unitView.setGravity(Gravity.CENTER);
        gpsStatusView = text("GPS: mencari\u2026", 15, cTextFaint, false);
        gpsStatusView.setGravity(Gravity.CENTER);
        speedBox.addView(speedView);
        speedBox.addView(unitView);
        speedBox.addView(gpsStatusView);
        top.addView(speedBox);
        left.addView(top);

        // Baris tema: baris sendiri setinggi tetap di bawah jam — v1.11/v1.12
        // menaruh label ini di dalam kotak jam dan ia terjepit tak terlihat
        // (jam 84sp + tanggal dua baris menghabiskan tinggi kotak).
        LinearLayout themeRow = new LinearLayout(this);
        themeRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams themeRowLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, sdp(42));
        themeRowLp.setMargins(0, sdp(8), 0, 0);
        themeRow.setLayoutParams(themeRowLp);
        themeView = text("", 16, cText, false);
        themeView.setPadding(sdp(14), sdp(6), sdp(14), sdp(6));
        themeView.setBackground(panelBg(cPanelStrong, 14));
        themeView.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showThemeChooser(); }
        });
        themeRow.addView(themeView);
        left.addView(themeRow);

        // Kisi ubin pintasan 3x3 — target sentuh besar untuk dipakai berkendara
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(3);
        grid.setRowCount(3);
        grid.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1.9f));
        grid.setPadding(0, sdp(12), 0, 0);

        for (int slot = 0; slot < TILE_LABELS.length; slot++) addAppTile(grid, slot);
        addTile(grid, "Pengaturan", null, ACT_SETTINGS, null, ICON_GEAR, -1);
        addTile(grid, "Semua Aplikasi", null, ACT_APPLIST, null, ICON_GRID, -1);
        left.addView(grid);
        content.addView(left);

        // ---- Panel kanan: peta hidup di atas, widget musik di bawahnya
        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams rightLp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        rightLp.setMargins(sdp(12), 0, 0, 0);
        right.setLayoutParams(rightLp);

        mapFrame = new LinearLayout(this);
        mapFrame.setOrientation(LinearLayout.VERTICAL);
        mapFrame.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1.45f));
        mapFrame.setBackground(panelBg(cPanel, 18));
        mapFrame.setElevation(dp(5));
        mapFrame.setPadding(sdp(4), sdp(4), sdp(4), sdp(4));
        mapPanel = new MapPanelView(this);
        mapPanel.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT));
        mapPanel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openPackage("com.google.android.apps.maps");
            }
        });
        mapFrame.addView(mapPanel);
        right.addView(mapFrame);
        right.addView(buildPrayerPanel());

        // Widget musik: putar berkas musik lokal langsung dari launcher
        musicBar = new LinearLayout(this);
        musicBar.setOrientation(LinearLayout.HORIZONTAL);
        musicBar.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams musicLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, sdp(96));
        musicLp.setMargins(0, sdp(10), 0, 0);
        musicBar.setLayoutParams(musicLp);
        musicBar.setBackground(panelBg(cPanelStrong, 18));
        musicBar.setElevation(dp(5));
        musicBar.setPadding(sdp(14), sdp(8), sdp(10), sdp(8));

        artView = new ImageView(this);
        Drawable ytmIcon = pkgIcon("com.google.android.apps.youtube.music");
        artIsNote = ytmIcon == null;
        artView.setImageDrawable(ytmIcon != null ? ytmIcon : noteIcon());
        artView.setLayoutParams(new LinearLayout.LayoutParams(sdp(46), sdp(46)));
        musicBar.addView(artView);

        LinearLayout musicText = new LinearLayout(this);
        musicText.setOrientation(LinearLayout.VERTICAL);
        musicText.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        musicText.setPadding(sdp(12), 0, sdp(6), 0);
        musicTitle = text("YouTube Music", 17, cText, true);
        musicTitle.setSingleLine(true);
        musicTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        musicArtist = text("Ketuk putar untuk membuka", 14, cTextDim, false);
        musicArtist.setSingleLine(true);
        musicArtist.setEllipsize(android.text.TextUtils.TruncateAt.END);
        musicText.addView(musicTitle);
        musicText.addView(musicArtist);
        musicBar.addView(musicText);

        prevBtn = musicButton(prevIcon(), new View.OnClickListener() {
            @Override public void onClick(View v) { prevTrack(); }
        });
        playBtn = musicButton(playIcon(), new View.OnClickListener() {
            @Override public void onClick(View v) { togglePlay(); }
        });
        nextBtn = musicButton(nextIcon(), new View.OnClickListener() {
            @Override public void onClick(View v) { nextTrack(); }
        });
        musicBar.addView(prevBtn);
        musicBar.addView(playBtn);
        musicBar.addView(nextBtn);
        right.addView(musicBar);
        content.addView(right);

        setContentView(frame);
    }

    private static final int ACT_PKG = 1;
    private static final int ACT_DIAL = 2;
    private static final int ACT_SETTINGS = 3;
    private static final int ACT_APPLIST = 4;
    private static final int ACT_NAV = 5;
    private static final int ACT_COMP = 6;

    // Slot ubin aplikasi yang bisa diganti pengguna (tekan lama ubin).
    // Urutan = posisi di kisi 3x3; dua ubin terakhir (Pengaturan, Semua
    // Aplikasi) sengaja tetap agar akses sistem tidak bisa hilang.
    private static final String[] TILE_LABELS = {
            "Navigasi", "Peta Offline", "YouTube", "YT Music",
            "Telepon", "Gemini", "Google"};
    private static final String[] TILE_PKGS = {
            "com.google.android.apps.maps", "app.organicmaps",
            "com.google.android.youtube", "com.google.android.apps.youtube.music",
            "com.nwd.android.phone", "com.google.android.apps.bard",
            "com.google.android.googlequicksearchbox"};
    private static final int[] TILE_ACTIONS = {
            ACT_NAV, ACT_PKG, ACT_PKG, ACT_PKG, ACT_PKG, ACT_PKG, ACT_PKG};

    private final View.OnClickListener tileClick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {
            int action = (Integer) v.getTag(R.id.tag_action);
            String pkg = (String) v.getTag(R.id.tag_pkg);
            switch (action) {
                case ACT_PKG:
                    openPackage(pkg);
                    break;
                case ACT_DIAL:
                    startActivity(new Intent(Intent.ACTION_DIAL));
                    break;
                case ACT_SETTINGS:
                    startActivity(new Intent(Settings.ACTION_SETTINGS));
                    break;
                case ACT_APPLIST:
                    startActivity(new Intent(MainActivity.this, AppListActivity.class));
                    break;
                case ACT_NAV:
                    openNavigation();
                    break;
                case ACT_COMP: {
                    // Ubin hasil pilihan pengguna: luncurkan aktivitas persis
                    // yang dipilih (pkg disimpan sebagai komponen terpipih).
                    android.content.ComponentName cn =
                            android.content.ComponentName.unflattenFromString(pkg);
                    if (cn == null) break;
                    Intent ci = new Intent(Intent.ACTION_MAIN);
                    ci.addCategory(Intent.CATEGORY_LAUNCHER);
                    ci.setComponent(cn);
                    ci.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    try {
                        startActivity(ci);
                    } catch (Exception e) {
                        openPackage(cn.getPackageName());
                    }
                    break;
                }
                default:
                    break;
            }
        }
    };

    private final View.OnLongClickListener tileLongClick = new View.OnLongClickListener() {
        @Override
        public boolean onLongClick(View v) {
            Object s = v.getTag(R.id.tag_slot);
            if (s instanceof Integer && (Integer) s >= 0) {
                showTilePicker((Integer) s);
                return true;
            }
            return false;
        }
    };

    /** Tambahkan ubin slot ke-k: pakai pilihan pengguna bila masih terpasang, else bawaan. */
    private void addAppTile(GridLayout grid, int slot) {
        String flat = prefs().getString("tile_" + slot, null);
        if (flat != null) {
            android.content.ComponentName cn =
                    android.content.ComponentName.unflattenFromString(flat);
            if (cn != null) {
                try {
                    android.content.pm.ActivityInfo ai =
                            getPackageManager().getActivityInfo(cn, 0);
                    addTile(grid, String.valueOf(ai.loadLabel(getPackageManager())),
                            ai.loadIcon(getPackageManager()), ACT_COMP, flat, 0, slot);
                    return;
                } catch (Exception e) {
                    // Aplikasi sudah dicopot: bersihkan pilihan, pakai bawaan.
                    prefs().edit().remove("tile_" + slot).apply();
                }
            }
        }
        int kind = slot == 4 ? ICON_PHONE : 0;
        addTile(grid, TILE_LABELS[slot], kind > 0 ? null : pkgIcon(TILE_PKGS[slot]),
                TILE_ACTIONS[slot], TILE_PKGS[slot], kind, slot);
    }

    /** Dialog pemilih aplikasi untuk satu slot ubin (dari tekan lama). */
    private void showTilePicker(final int slot) {
        PackageManager pm = getPackageManager();
        Intent q = new Intent(Intent.ACTION_MAIN);
        q.addCategory(Intent.CATEGORY_LAUNCHER);
        java.util.List<android.content.pm.ResolveInfo> found = pm.queryIntentActivities(q, 0);
        final java.util.List<String> labels = new java.util.ArrayList<>();
        final java.util.List<android.content.ComponentName> comps = new java.util.ArrayList<>();
        java.util.List<String[]> pairs = new java.util.ArrayList<>();
        for (android.content.pm.ResolveInfo ri : found) {
            if (ri.activityInfo.packageName.equals(getPackageName())) continue;
            pairs.add(new String[]{String.valueOf(ri.loadLabel(pm)),
                    ri.activityInfo.packageName + "/" + ri.activityInfo.name});
        }
        java.util.Collections.sort(pairs, new java.util.Comparator<String[]>() {
            @Override public int compare(String[] a, String[] b) {
                return a[0].compareToIgnoreCase(b[0]);
            }
        });
        labels.add("Bawaan — " + TILE_LABELS[slot]);
        for (String[] pr : pairs) {
            labels.add(pr[0]);
            comps.add(android.content.ComponentName.unflattenFromString(pr[1]));
        }
        new AlertDialog.Builder(this)
                .setTitle("Ganti ubin \"" + TILE_LABELS[slot] + "\"")
                .setItems(labels.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        if (which == 0) {
                            prefs().edit().remove("tile_" + slot).apply();
                            Toast.makeText(MainActivity.this,
                                    "Ubin dikembalikan ke bawaan: " + TILE_LABELS[slot],
                                    Toast.LENGTH_SHORT).show();
                        } else {
                            android.content.ComponentName cn = comps.get(which - 1);
                            prefs().edit().putString("tile_" + slot, cn.flattenToString()).apply();
                            Toast.makeText(MainActivity.this,
                                    "Ubin diganti: " + labels.get(which),
                                    Toast.LENGTH_SHORT).show();
                        }
                        recreate();
                    }
                }).show();
    }

    private void addTile(GridLayout grid, String label, Drawable icon, int action, String pkg, int iconKind, int slot) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        // Tanpa kotak latar: ikon + label langsung di atas wallpaper (permintaan Matt).
        tile.setBackground(null);
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
        lp.width = 0;
        lp.height = 0;
        lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        lp.rowSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        lp.setMargins(sdp(6), sdp(6), sdp(6), sdp(6));
        tile.setLayoutParams(lp);

        ImageView iv = new ImageView(this);
        iv.setImageDrawable(iconKind > 0 ? themedIcon(iconKind) : icon);
        iv.setLayoutParams(new LinearLayout.LayoutParams(sdp(56), sdp(56)));
        tile.addView(iv);
        if (iconKind > 0) {
            themedIcons.add(iv);
            themedIconKinds.add(iconKind);
        }
        TextView tv = text(label, 18, cText, false);
        tv.setGravity(Gravity.CENTER);
        tv.setLetterSpacing(0.03f);
        tv.setShadowLayer(6f, 0f, 2f, cShadow);
        tv.setPadding(0, sdp(9), 0, 0);
        tile.addView(tv);
        tileLabels.add(tv);
        tile.setTag(R.id.tag_action, action);
        tile.setTag(R.id.tag_pkg, pkg);
        tile.setTag(R.id.tag_slot, slot);
        tile.setOnClickListener(tileClick);
        if (slot >= 0) tile.setOnLongClickListener(tileLongClick);
        grid.addView(tile);
    }

    private GradientDrawable panelBg(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(sdp(radiusDp));
        g.setStroke(dp(1), cStroke);
        return g;
    }

    // ------------------------------------------------------------ Ikon vektor (digambar, bukan huruf)
    private Bitmap newIconBitmap() {
        int s = sdp(56);
        return Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
    }

    private Paint whiteFill() {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(cIcon);
        p.setStyle(Paint.Style.FILL);
        return p;
    }

    /** Ikon gerigi (Pengaturan): 8 gigi + cincin + lubang tengah. */
    private Drawable gearIcon() {
        Bitmap b = newIconBitmap();
        Canvas c = new Canvas(b);
        float cx = b.getWidth() / 2f, cy = b.getHeight() / 2f;
        float u = b.getWidth() / 96f; // satuan desain 96x96
        Paint p = whiteFill();
        c.save();
        for (int i = 0; i < 8; i++) {
            c.rotate(45, cx, cy);
            c.drawRoundRect(cx - 7 * u, cy - 44 * u, cx + 7 * u, cy - 22 * u, 3 * u, 3 * u, p);
        }
        c.restore();
        c.drawCircle(cx, cy, 27 * u, p);
        Paint hole = new Paint(Paint.ANTI_ALIAS_FLAG);
        hole.setColor(cIconHole);
        hole.setStyle(Paint.Style.FILL);
        c.drawCircle(cx, cy, 12.5f * u, hole);
        return new BitmapDrawable(getResources(), b);
    }

    /** Ikon gagang telepon klasik (jalur Material "call" diskalakan ke 96). */
    private Drawable phoneIcon() {
        Bitmap b = newIconBitmap();
        Canvas c = new Canvas(b);
        float u = b.getWidth() / 96f;
        Path path = new Path();
        path.moveTo(26.5f * u, 43.2f * u);
        path.rCubicTo(5.8f * u, 11.3f * u, 15f * u, 20.6f * u, 26.4f * u, 26.4f * u);
        path.rLineTo(8.8f * u, -8.8f * u);
        path.rCubicTo(1.1f * u, -1.1f * u, 2.7f * u, -1.4f * u, 4.1f * u, -1f * u);
        path.rCubicTo(4.5f * u, 1.5f * u, 9.3f * u, 2.3f * u, 14.3f * u, 2.3f * u);
        path.rCubicTo(2.2f * u, 0, 4f * u, 1.8f * u, 4f * u, 4f * u);
        path.lineTo(84f * u, 80f * u);
        path.rCubicTo(0, 8.8f * u, -7.2f * u, 16f * u, -16f * u, 16f * u);
        path.rCubicTo(-37.6f * u, 0, -68f * u, -30.4f * u, -68f * u, -68f * u);
        path.rCubicTo(0, -8.8f * u, 7.2f * u, -16f * u, 16f * u, -16f * u);
        path.lineTo(30f * u, 12f * u);
        path.rCubicTo(2.2f * u, 0, 4f * u, 1.8f * u, 4f * u, 4f * u);
        path.rCubicTo(0, 5f * u, 0.8f * u, 9.8f * u, 2.3f * u, 14.3f * u);
        path.rCubicTo(0.4f * u, 1.4f * u, -0.1f * u, 3f * u, -1f * u, 4.1f * u);
        path.rLineTo(-8.8f * u, 8.8f * u);
        path.close();
        c.drawPath(path, whiteFill());
        return new BitmapDrawable(getResources(), b);
    }

    /** Ikon kisi 3x3 (Semua Aplikasi). */
    private Drawable gridIcon() {
        Bitmap b = newIconBitmap();
        Canvas c = new Canvas(b);
        float u = b.getWidth() / 96f;
        Paint p = whiteFill();
        float cell = 24f * u, gap = 8f * u, start = 4f * u;
        for (int r = 0; r < 3; r++) {
            for (int col = 0; col < 3; col++) {
                float x = start + col * (cell + gap);
                float y = start + r * (cell + gap);
                c.drawRoundRect(x, y, x + cell, y + cell, 5f * u, 5f * u, p);
            }
        }
        return new BitmapDrawable(getResources(), b);
    }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp * uiScale);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    // ------------------------------------------------------------ Skala layar (7/10/12 inci)
    /**
     * Faktor skala dari resolusi fisik terhadap acuan 1024x600 (head unit
     * K2501, terverifikasi pas). Layar lebih besar/kecil diskalakan
     * proporsional dari sisi yang paling membatasi, dibatasi 0.78-1.9
     * agar tidak ekstrem. Panel-panel utama memakai bobot tata letak
     * sehingga selalu mengisi layar; uiScale menskalakan ukuran tetap
     * (teks, ikon, tinggi baris) agar proporsinya sama di semua ukuran.
     */
    private void computeUiScale() {
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        float s = Math.min(dm.widthPixels / 1024f, dm.heightPixels / 600f);
        uiScale = Math.max(0.78f, Math.min(1.9f, s));
    }

    /** dp yang diskalakan uiScale — untuk ukuran struktural layar utama. */
    private int sdp(int v) {
        return Math.round(dp(v) * uiScale);
    }

    private Drawable pkgIcon(String pkg) {
        try {
            return getPackageManager().getApplicationIcon(pkg);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    // Masuk mode navigasi Google Maps (layar isi tujuan berkendara).
    // Navigasi yang sudah berjalan tampil sebagai jendela PiP di atas
    // launcher saat pengguna kembali ke Home (izin PiP Maps diaktifkan).
    private void openNavigation() {
        Intent i = new Intent();
        i.setClassName("com.google.android.apps.maps",
                "com.google.android.maps.driveabout.app.DestinationActivity");
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(i);
        } catch (Exception e) {
            openPackage("com.google.android.apps.maps");
        }
    }

    private void openPackage(String pkg) {
        Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
        if (i != null) {
            startActivity(i);
        } else {
            // Belum terpasang: tawarkan halaman Play Store-nya.
            Toast.makeText(this, pkg + " belum terpasang — membuka Play Store", Toast.LENGTH_LONG).show();
            try {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("market://details?id=" + pkg)));
            } catch (Exception e) {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://play.google.com/store/apps/details?id=" + pkg)));
            }
        }
    }

    // ------------------------------------------------------------ YouTube Music (MediaSession)
    private ImageView musicButton(Drawable icon, View.OnClickListener l) {
        ImageView b = new ImageView(this);
        b.setImageDrawable(icon);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(sdp(52), sdp(52));
        lp.setMargins(sdp(2), 0, sdp(2), 0);
        b.setLayoutParams(lp);
        b.setOnClickListener(l);
        return b;
    }

    private final android.media.session.MediaController.Callback sessionCallback =
            new android.media.session.MediaController.Callback() {
                @Override
                public void onMetadataChanged(android.media.MediaMetadata md) { updateMusicUi(); }

                @Override
                public void onPlaybackStateChanged(android.media.session.PlaybackState st) { updateMusicUi(); }
            };

    private void initMusic() {
        try {
            sessionManager = (android.media.session.MediaSessionManager)
                    getSystemService(Context.MEDIA_SESSION_SERVICE);
            sessionManager.addOnActiveSessionsChangedListener(
                    new android.media.session.MediaSessionManager.OnActiveSessionsChangedListener() {
                        @Override
                        public void onActiveSessionsChanged(
                                java.util.List<android.media.session.MediaController> controllers) {
                            pickController(controllers);
                        }
                    }, null);
            pickController(sessionManager.getActiveSessions(
                    new android.content.ComponentName(this, MusicListenerService.class)));
        } catch (Exception e) {
            // Akses notifikasi belum diberikan: tombol putar membuka YouTube Music.
            ytController = null;
        }
    }

    private void refreshSessions() {
        if (sessionManager == null) {
            try {
                sessionManager = (android.media.session.MediaSessionManager)
                        getSystemService(Context.MEDIA_SESSION_SERVICE);
            } catch (Exception e) {
                return;
            }
        }
        try {
            pickController(sessionManager.getActiveSessions(
                    new android.content.ComponentName(this, MusicListenerService.class)));
        } catch (Exception e) {
            // akses belum aktif; biarkan ytController apa adanya
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (THEME_AUTO.equals(themeMode) && resolveDark() != darkTheme) applyTheme();
        refreshSessions();
    }

    private void dispatchMediaKey(int keyCode) {
        try {
            android.media.AudioManager am = (android.media.AudioManager)
                    getSystemService(Context.AUDIO_SERVICE);
            long t = android.os.SystemClock.uptimeMillis();
            am.dispatchMediaKeyEvent(new android.view.KeyEvent(t, t,
                    android.view.KeyEvent.ACTION_DOWN, keyCode, 0));
            am.dispatchMediaKeyEvent(new android.view.KeyEvent(t, t,
                    android.view.KeyEvent.ACTION_UP, keyCode, 0));
        } catch (Exception ignored) { }
    }

    private void pickController(java.util.List<android.media.session.MediaController> controllers) {
        android.media.session.MediaController chosen = null;
        if (controllers != null) {
            for (android.media.session.MediaController c : controllers) {
                if ("com.google.android.apps.youtube.music".equals(c.getPackageName())) { chosen = c; break; }
            }
            if (chosen == null && !controllers.isEmpty()) chosen = controllers.get(0);
        }
        if (ytController != null && ytController != chosen) {
            try { ytController.unregisterCallback(sessionCallback); } catch (Exception ignored) { }
        }
        ytController = chosen;
        if (ytController != null) {
            try { ytController.registerCallback(sessionCallback); } catch (Exception ignored) { }
        }
        updateMusicUi();
    }

    private void updateMusicUi() {
        if (musicTitle == null) return;
        if (ytController == null) {
            musicTitle.setText("YouTube Music");
            musicArtist.setText("Ketuk putar untuk membuka");
            if (playBtn != null) playBtn.setImageDrawable(playIcon());
            return;
        }
        android.media.MediaMetadata md = ytController.getMetadata();
        if (md != null) {
            String t = md.getString(android.media.MediaMetadata.METADATA_KEY_TITLE);
            String a = md.getString(android.media.MediaMetadata.METADATA_KEY_ARTIST);
            if (t != null) musicTitle.setText(t);
            if (a != null) musicArtist.setText(a);
        }
        android.media.session.PlaybackState st = ytController.getPlaybackState();
        ytPlaying = st != null && st.getState() == android.media.session.PlaybackState.STATE_PLAYING;
        if (playBtn != null) playBtn.setImageDrawable(ytPlaying ? pauseIcon() : playIcon());
    }

    private void togglePlay() {
        refreshSessions();
        if (ytController == null) {
            dispatchMediaKey(android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
            musicArtist.setText("Mencari sesi YT Music — putar sekali dari aplikasinya bila belum");
            return;
        }
        if (ytPlaying) ytController.getTransportControls().pause();
        else ytController.getTransportControls().play();
    }

    private void nextTrack() {
        refreshSessions();
        if (ytController == null) {
            dispatchMediaKey(android.view.KeyEvent.KEYCODE_MEDIA_NEXT);
            return;
        }
        ytController.getTransportControls().skipToNext();
    }

    private void prevTrack() {
        refreshSessions();
        if (ytController == null) {
            dispatchMediaKey(android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS);
            return;
        }
        ytController.getTransportControls().skipToPrevious();
    }

    private Drawable playIcon() {
        Bitmap b = newIconBitmap();
        Canvas c = new Canvas(b);
        float u = b.getWidth() / 96f;
        Path p = new Path();
        p.moveTo(34 * u, 24 * u);
        p.lineTo(74 * u, 48 * u);
        p.lineTo(34 * u, 72 * u);
        p.close();
        c.drawPath(p, whiteFill());
        return new BitmapDrawable(getResources(), b);
    }

    private Drawable pauseIcon() {
        Bitmap b = newIconBitmap();
        Canvas c = new Canvas(b);
        float u = b.getWidth() / 96f;
        Paint p = whiteFill();
        c.drawRoundRect(30 * u, 24 * u, 44 * u, 72 * u, 4 * u, 4 * u, p);
        c.drawRoundRect(52 * u, 24 * u, 66 * u, 72 * u, 4 * u, 4 * u, p);
        return new BitmapDrawable(getResources(), b);
    }

    private Drawable nextIcon() {
        Bitmap b = newIconBitmap();
        Canvas c = new Canvas(b);
        float u = b.getWidth() / 96f;
        Paint paint = whiteFill();
        Path p = new Path();
        p.moveTo(22 * u, 24 * u);
        p.lineTo(56 * u, 48 * u);
        p.lineTo(22 * u, 72 * u);
        p.close();
        c.drawPath(p, paint);
        c.drawRoundRect(60 * u, 24 * u, 72 * u, 72 * u, 4 * u, 4 * u, paint);
        return new BitmapDrawable(getResources(), b);
    }

    private Drawable prevIcon() {
        Bitmap b = newIconBitmap();
        Canvas c = new Canvas(b);
        float u = b.getWidth() / 96f;
        Paint paint = whiteFill();
        c.drawRoundRect(24 * u, 24 * u, 36 * u, 72 * u, 4 * u, 4 * u, paint);
        Path p = new Path();
        p.moveTo(74 * u, 24 * u);
        p.lineTo(40 * u, 48 * u);
        p.lineTo(74 * u, 72 * u);
        p.close();
        c.drawPath(p, paint);
        return new BitmapDrawable(getResources(), b);
    }

    private Drawable noteIcon() {
        Bitmap b = newIconBitmap();
        Canvas c = new Canvas(b);
        float u = b.getWidth() / 96f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(cAccent);
        p.setStyle(Paint.Style.FILL);
        c.drawOval(18 * u, 58 * u, 42 * u, 76 * u, p);
        c.drawRect(40 * u, 22 * u, 46 * u, 66 * u, p);
        Path flag = new Path();
        flag.moveTo(40 * u, 22 * u);
        flag.lineTo(70 * u, 30 * u);
        flag.lineTo(70 * u, 48 * u);
        flag.lineTo(40 * u, 40 * u);
        flag.close();
        c.drawPath(flag, p);
        return new BitmapDrawable(getResources(), b);
    }

    // ------------------------------------------------------------ GPS
    private void ensureLocationPermission() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, 42);
        } else {
            startGps();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 42 && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startGps();
        } else if (requestCode == 42) {
            gpsStatusView.setText("GPS: izin lokasi belum diberikan");
        }
    }

    private void startGps() {
        try {
            locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
            if (locationManager == null) return;
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                locationManager.requestLocationUpdates(
                        LocationManager.GPS_PROVIDER, 500, 0, this);
                gpsActive = true;
            }
            if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                locationManager.requestLocationUpdates(
                        LocationManager.NETWORK_PROVIDER, 1000, 0, this);
                gpsActive = true;
            }
            if (!gpsActive) gpsStatusView.setText("GPS: nonaktif di perangkat");
        } catch (SecurityException e) {
            gpsStatusView.setText("GPS: izin ditolak");
        }
    }

    @Override
    public void onLocationChanged(Location loc) {
        if (loc == null) return;
        if (loc.hasSpeed()) {
            speedView.setText(String.valueOf(Math.round(loc.getSpeed() * 3.6f)));
        }
        gpsStatusView.setText("GPS: akurasi ±" + Math.round(loc.getAccuracy()) + " m");
        if (mapPanel != null) {
            mapPanel.setLocation(loc.getLatitude(), loc.getLongitude());
        }
        onPrayerLocation(loc.getLatitude(), loc.getLongitude());
    }

    @Override
    public void onProviderEnabled(String provider) { }

    @Override
    public void onProviderDisabled(String provider) { }

    @Override
    public void onStatusChanged(String provider, int status, Bundle extras) { }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(clockTick);
        handler.removeCallbacks(prayerTick);
        if (locationManager != null) {
            try { locationManager.removeUpdates(this); } catch (Exception ignored) { }
        }
    }

    // ------------------------------------------------------------ Jadwal sholat & adzan
    private static final String[] PRAYER_NAMES = {"Subuh", "Terbit", "Zuhur", "Ashar", "Maghrib", "Isya"};
    private static final int[] ADZAN_IDX = {0, 2, 3, 4, 5};
    private static final String[] DISPLAY_NAMES = {"Imsak", "Subuh", "Terbit", "Dhuha", "Zuhur", "Ashar", "Maghrib", "Isya"};
    private static final String[] CITY_NAMES = {
        "Jakarta", "Bogor", "Depok", "Tangerang", "Bekasi", "Bandung", "Cirebon",
        "Semarang", "Yogyakarta", "Surakarta", "Surabaya", "Malang", "Medan", "Padang",
        "Pekanbaru", "Palembang", "Bandar Lampung", "Pontianak", "Banjarmasin",
        "Balikpapan", "Samarinda", "Makassar", "Manado", "Denpasar", "Mataram",
        "Kupang", "Jayapura"};
    private static final double[][] CITY_LL = {
        {-6.2088, 106.8456}, {-6.5971, 106.8060}, {-6.4025, 106.7942}, {-6.1702, 106.6403},
        {-6.2383, 106.9756}, {-6.9175, 107.6191}, {-6.7063, 108.5570}, {-6.9667, 110.4167},
        {-7.7956, 110.3695}, {-7.5755, 110.8243}, {-7.2575, 112.7521}, {-7.9666, 112.6326},
        {3.5952, 98.6722}, {-0.9471, 100.4172}, {0.5071, 101.4478}, {-2.9761, 104.7754},
        {-5.3971, 105.2668}, {-0.0263, 109.3425}, {-3.3194, 114.5908}, {-1.2379, 116.8529},
        {-0.5022, 117.1536}, {-5.1477, 119.4327}, {1.4748, 124.8421}, {-8.6705, 115.2126},
        {-8.5833, 116.1167}, {-10.1631, 123.6029}, {-2.5916, 140.6690}};

    private double[] prayerToday;
    private double[] prayerTomorrow;
    private int prayerDayStamp = -1;
    private double prayerLat = -6.2088;
    private double prayerLng = 106.8456;
    private String prayerLocLabel = "Jakarta";
    private TextView prayerNextView;
    private TextView prayerLocView;
    private TextView prayerAdzanView;
    private final TextView[] prayerNameViews = new TextView[8];
    private final TextView[] prayerTimeViews = new TextView[8];
    private final LinearLayout[] prayerCols = new LinearLayout[8];

    private final Runnable prayerTick = new Runnable() {
        @Override public void run() {
            Calendar c = Calendar.getInstance();
            int stamp = c.get(Calendar.DAY_OF_YEAR) + c.get(Calendar.YEAR) * 1000;
            if (prayerToday == null || stamp != prayerDayStamp) computePrayers();
            else updatePrayerPanel();
            checkAdzanForeground();
            handler.postDelayed(this, 15000);
        }
    };

    private SharedPreferences prefs() {
        return getSharedPreferences("muse-launcher", MODE_PRIVATE);
    }

    private View buildPrayerPanel() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, sdp(106));
        lp.setMargins(0, sdp(10), 0, 0);
        panel.setLayoutParams(lp);
        GradientDrawable pbg = panelBg(Color.argb(240, 7, 44, 30), 18);
        pbg.setStroke(dp(1), Color.argb(170, 212, 169, 78));
        panel.setBackground(pbg);
        panel.setElevation(dp(5));
        panel.setPadding(sdp(14), sdp(7), sdp(14), sdp(7));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText("JADWAL SHOLAT");
        title.setTextColor(Color.rgb(231, 196, 107));
        title.setTextSize(11 * uiScale);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        head.addView(title);
        prayerLocView = new TextView(this);
        prayerLocView.setText("  ·  " + prayerLocLabel + "  ▾");
        prayerLocView.setTextColor(Color.argb(205, 205, 232, 212));
        prayerLocView.setTextSize(11 * uiScale);
        prayerLocView.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showCityChooser(); }
        });
        head.addView(prayerLocView);
        View spacer = new View(this);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        head.addView(spacer);
        prayerAdzanView = new TextView(this);
        prayerAdzanView.setTextSize(11 * uiScale);
        prayerAdzanView.setTypeface(Typeface.DEFAULT_BOLD);
        prayerAdzanView.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggleAdzan(); }
        });
        head.addView(prayerAdzanView);
        panel.addView(head);

        prayerNextView = new TextView(this);
        prayerNextView.setTextColor(Color.WHITE);
        prayerNextView.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        prayerNextView.setTextSize(12.5f * uiScale);
        prayerNextView.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams nextLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        nextLp.setMargins(0, sdp(2), 0, sdp(3));
        prayerNextView.setLayoutParams(nextLp);
        panel.addView(prayerNextView);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < 8; i++) {
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER);
            col.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            col.setPadding(sdp(2), sdp(3), sdp(2), sdp(3));
            TextView nm = new TextView(this);
            nm.setText(DISPLAY_NAMES[i]);
            nm.setTextSize(9 * uiScale);
            nm.setGravity(Gravity.CENTER);
            nm.setTextColor(Color.argb(185, 205, 232, 212));
            TextView tm = new TextView(this);
            tm.setText("--:--");
            tm.setTextSize(13.5f * uiScale);
            tm.setGravity(Gravity.CENTER);
            tm.setTypeface(Typeface.DEFAULT_BOLD);
            tm.setTextColor(Color.WHITE);
            col.addView(nm);
            col.addView(tm);
            prayerCols[i] = col;
            prayerNameViews[i] = nm;
            prayerTimeViews[i] = tm;
            row.addView(col);
        }
        panel.addView(row);
        refreshAdzanLabel();
        return panel;
    }

    private void refreshAdzanLabel() {
        if (prayerAdzanView == null) return;
        boolean on = prefs().getBoolean("adzan_on", true);
        prayerAdzanView.setText(on ? "Adzan: AKTIF" : "Adzan: MATI");
        prayerAdzanView.setTextColor(on ? Color.rgb(140, 230, 160) : Color.argb(160, 255, 255, 255));
    }

    private void toggleAdzan() {
        boolean on = !prefs().getBoolean("adzan_on", true);
        prefs().edit().putBoolean("adzan_on", on).apply();
        refreshAdzanLabel();
        scheduleAdzans();
        Toast.makeText(this, on ? "Suara adzan diaktifkan" : "Suara adzan dinonaktifkan",
                Toast.LENGTH_SHORT).show();
    }

    private void showCityChooser() {
        String[] items = new String[CITY_NAMES.length + 1];
        items[0] = "Otomatis (GPS)";
        System.arraycopy(CITY_NAMES, 0, items, 1, CITY_NAMES.length);
        new AlertDialog.Builder(this)
                .setTitle("Lokasi jadwal sholat")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        SharedPreferences.Editor e = prefs().edit();
                        if (which == 0) {
                            e.putString("prayer_mode", "gps").apply();
                            prayerLat = prefs().getFloat("gps_lat", (float) -6.2088);
                            prayerLng = prefs().getFloat("gps_lng", (float) 106.8456);
                            prayerLocLabel = nearestLabel(prayerLat, prayerLng);
                            Toast.makeText(MainActivity.this, "Lokasi mengikuti GPS", Toast.LENGTH_SHORT).show();
                        } else {
                            int i = which - 1;
                            prayerLat = CITY_LL[i][0];
                            prayerLng = CITY_LL[i][1];
                            prayerLocLabel = CITY_NAMES[i];
                            e.putString("prayer_mode", "manual");
                            e.putFloat("prayer_lat", (float) prayerLat);
                            e.putFloat("prayer_lng", (float) prayerLng);
                            e.putString("prayer_label", prayerLocLabel);
                            e.apply();
                            Toast.makeText(MainActivity.this, "Lokasi: " + prayerLocLabel, Toast.LENGTH_SHORT).show();
                        }
                        if (prayerLocView != null) prayerLocView.setText("  ·  " + prayerLocLabel + "  ▾");
                        computePrayers();
                    }
                }).show();
    }

    private String nearestLabel(double la, double lo) {
        int best = -1;
        double bestD = 0.45;
        for (int i = 0; i < CITY_LL.length; i++) {
            double dd = Math.abs(CITY_LL[i][0] - la) + Math.abs(CITY_LL[i][1] - lo);
            if (dd < bestD) { bestD = dd; best = i; }
        }
        if (best >= 0) return "Dekat " + CITY_NAMES[best];
        return String.format(Locale.US, "%.3f, %.3f", la, lo);
    }

    private void initPrayer() {
        SharedPreferences sp = prefs();
        if ("manual".equals(sp.getString("prayer_mode", "gps"))) {
            prayerLat = sp.getFloat("prayer_lat", (float) prayerLat);
            prayerLng = sp.getFloat("prayer_lng", (float) prayerLng);
            prayerLocLabel = sp.getString("prayer_label", "Jakarta");
        } else {
            prayerLat = sp.getFloat("gps_lat", (float) prayerLat);
            prayerLng = sp.getFloat("gps_lng", (float) prayerLng);
            prayerLocLabel = nearestLabel(prayerLat, prayerLng);
        }
        if (prayerLocView != null) prayerLocView.setText("  ·  " + prayerLocLabel + "  ▾");
        refreshAdzanLabel();
        computePrayers();
        handler.post(prayerTick);
    }

    private void onPrayerLocation(double la, double lo) {
        if (!"gps".equals(prefs().getString("prayer_mode", "gps"))) return;
        if (Math.abs(la - prayerLat) < 0.01 && Math.abs(lo - prayerLng) < 0.01) return;
        prayerLat = la;
        prayerLng = lo;
        prefs().edit().putFloat("gps_lat", (float) la).putFloat("gps_lng", (float) lo).apply();
        prayerLocLabel = nearestLabel(la, lo);
        if (prayerLocView != null) prayerLocView.setText("  ·  " + prayerLocLabel + "  ▾");
        computePrayers();
    }

    private double tzHours() {
        return TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 3600000.0;
    }

    private void computePrayers() {
        Calendar c = Calendar.getInstance();
        prayerToday = PrayerTimes.compute(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1,
                c.get(Calendar.DAY_OF_MONTH), prayerLat, prayerLng, tzHours());
        Calendar t = (Calendar) c.clone();
        t.add(Calendar.DAY_OF_YEAR, 1);
        prayerTomorrow = PrayerTimes.compute(t.get(Calendar.YEAR), t.get(Calendar.MONTH) + 1,
                t.get(Calendar.DAY_OF_MONTH), prayerLat, prayerLng, tzHours());
        prayerDayStamp = c.get(Calendar.DAY_OF_YEAR) + c.get(Calendar.YEAR) * 1000;
        updatePrayerPanel();
        scheduleAdzans();
    }

    private static String fmtTime(double hours) {
        int h = (int) hours;
        int m = (int) Math.round((hours - h) * 60.0);
        if (m == 60) { h = (h + 1) % 24; m = 0; }
        return String.format(Locale.US, "%02d:%02d", h, m);
    }

    private long millisOf(double hours, int addDays) {
        Calendar c = Calendar.getInstance();
        if (addDays != 0) c.add(Calendar.DAY_OF_YEAR, addDays);
        int h = (int) hours;
        int m = (int) Math.round((hours - h) * 60.0);
        if (m == 60) { h += 1; m = 0; }
        c.set(Calendar.HOUR_OF_DAY, h % 24);
        c.set(Calendar.MINUTE, m);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    private double[] displayTimes(double[] core) {
        if (core == null) return new double[8];
        return new double[] {
            core[0] - 10.0 / 60.0, core[0], core[1], core[1] + 18.0 / 60.0,
            core[2], core[3], core[4], core[5]
        };
    }

    private void updatePrayerPanel() {
        if (prayerToday == null || prayerNextView == null) return;
        double[] disp = displayTimes(prayerToday);
        double[] dispT = displayTimes(prayerTomorrow);
        long now = System.currentTimeMillis();
        int next = -1;
        for (int i = 0; i < 8; i++) {
            prayerTimeViews[i].setText(fmtTime(disp[i]));
            if (next < 0 && millisOf(disp[i], 0) > now) next = i;
        }
        String nextName;
        double nextHours;
        long nextMillis;
        if (next >= 0) {
            nextName = DISPLAY_NAMES[next];
            nextHours = disp[next];
            nextMillis = millisOf(disp[next], 0);
        } else {
            next = 0;
            nextName = DISPLAY_NAMES[0];
            nextHours = dispT[0];
            nextMillis = millisOf(dispT[0], 1);
        }
        long diffMin = Math.max(0, (nextMillis - now) / 60000);
        String sisa = diffMin >= 60
                ? (diffMin / 60) + "j " + String.format(Locale.US, "%02dm", diffMin % 60)
                : diffMin + "m";
        String label = "Berikutnya: ";
        String mid = nextName + " " + fmtTime(nextHours);
        String tail = "  ·  " + sisa + " lagi";
        android.text.SpannableStringBuilder sb =
                new android.text.SpannableStringBuilder(label + mid + tail);
        sb.setSpan(new android.text.style.ForegroundColorSpan(Color.rgb(231, 196, 107)),
                label.length(), label.length() + mid.length(),
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        prayerNextView.setText(sb);
        for (int i = 0; i < 8; i++) {
            boolean hot = i == next && millisOf(disp[i], 0) > now;
            prayerNameViews[i].setTextColor(hot ? Color.rgb(231, 196, 107)
                    : Color.argb(185, 205, 232, 212));
            prayerTimeViews[i].setTextColor(Color.WHITE);
            prayerCols[i].setBackground(hot ? panelBg(Color.rgb(14, 98, 65), 10) : null);
        }
    }

    private void scheduleAdzans() {
        // Pemasangan alarm kini terpusat di AdzanArm (dari preferensi),
        // dipakai juga oleh AdzanReceiver & BootReceiver.
        AdzanArm.schedule(this);
    }

    private void checkAdzanForeground() {
        if (prayerToday == null) return;
        if (!prefs().getBoolean("adzan_on", true)) return;
        long now = System.currentTimeMillis();
        for (int k : ADZAN_IDX) {
            long t = millisOf(prayerToday[k], 0);
            if (now >= t && now < t + 90000) {
                String key = "fired_" + prayerDayStamp + "_" + k;
                if (prefs().getBoolean(key, false)) continue;
                prefs().edit().putBoolean(key, true).apply();
                Intent s = new Intent(this, AdzanService.class);
                s.putExtra("prayer", PRAYER_NAMES[k]);
                try {
                    if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(s);
                    else startService(s);
                } catch (Exception ignored) {}
            }
        }
    }
}
