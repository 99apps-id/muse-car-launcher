package id.muse.carlauncher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Panel peta hidup: menggambar ubin OpenStreetMap di sekitar posisi GPS.
 * Ubin diunduh sekali lalu disimpan di cache disk, sehingga area yang
 * pernah tampil tetap bisa dilihat saat offline. Tanpa pustaka eksternal.
 */
public class MapPanelView extends View {

    private static final int TILE = 256;
    private static final int ZOOM = 15;

    private double lat = -6.200000; // Jakarta, sampai GPS memberi posisi asli
    private double lon = 106.816666;
    private boolean hasFix = false;
    private boolean darkMode = true;
    private final Paint dimPaint = new Paint();

    /** Mode gelap: ubin peta diredupkan agar tidak menyilaukan di malam hari. */
    public void setDarkMode(boolean dark) {
        darkMode = dark;
        dimPaint.setColor(Color.argb(108, 4, 8, 18));
        placeholder.setColor(dark ? Color.rgb(18, 26, 40) : Color.rgb(198, 213, 225));
        labelBg.setColor(dark ? Color.argb(170, 8, 12, 20) : Color.argb(165, 255, 255, 255));
        labelText.setColor(dark ? Color.argb(220, 255, 255, 255) : Color.argb(230, 17, 30, 46));
        invalidate();
    }

    private final Map<String, Bitmap> memory = new HashMap<>();
    private final ExecutorService net = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final File cacheDir;
    private final Paint placeholder = new Paint();
    private final Paint dotFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotRing = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelBg = new Paint();
    private final Paint labelText = new Paint(Paint.ANTI_ALIAS_FLAG);

    public MapPanelView(Context ctx) {
        super(ctx);
        cacheDir = new File(ctx.getCacheDir(), "osm-tiles");
        if (!cacheDir.exists()) cacheDir.mkdirs();
        dimPaint.setColor(Color.argb(108, 4, 8, 18));
        placeholder.setColor(Color.rgb(18, 26, 40));
        dotFill.setColor(Color.rgb(43, 125, 233));
        dotFill.setStyle(Paint.Style.FILL);
        dotRing.setColor(Color.WHITE);
        dotRing.setStyle(Paint.Style.FILL);
        labelBg.setColor(Color.argb(170, 8, 12, 20));
        labelText.setColor(Color.argb(220, 255, 255, 255));
        labelText.setTextSize(22f);
    }

    public void setLocation(double newLat, double newLon) {
        lat = newLat;
        lon = newLon;
        hasFix = true;
        invalidate();
    }

    public boolean hasFix() { return hasFix; }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;

        double n = Math.pow(2, ZOOM);
        double xTile = (lon + 180.0) / 360.0 * n;
        double latRad = Math.toRadians(lat);
        double yTile = (1.0 - Math.log(Math.tan(latRad) + 1.0 / Math.cos(latRad)) / Math.PI) / 2.0 * n;

        double centerPx = xTile * TILE;
        double centerPy = yTile * TILE;
        int x0 = (int) Math.floor(xTile - (w / 2.0) / TILE);
        int x1 = (int) Math.floor(xTile + (w / 2.0) / TILE);
        int y0 = (int) Math.floor(yTile - (h / 2.0) / TILE);
        int y1 = (int) Math.floor(yTile + (h / 2.0) / TILE);

        for (int tx = x0; tx <= x1; tx++) {
            for (int ty = y0; ty <= y1; ty++) {
                if (ty < 0 || ty >= (int) n) continue;
                int wrappedX = ((tx % (int) n) + (int) n) % (int) n;
                float dx = (float) (tx * TILE - centerPx + w / 2.0);
                float dy = (float) (ty * TILE - centerPy + h / 2.0);
                Bitmap b = tile(ZOOM, wrappedX, ty);
                if (b != null) {
                    canvas.drawBitmap(b, dx, dy, null);
                } else {
                    canvas.drawRect(dx, dy, dx + TILE, dy + TILE, placeholder);
                }
            }
        }

        if (darkMode) {
            canvas.drawRect(0, 0, w, h, dimPaint);
        }

        // Titik posisi di tengah panel
        float cx = w / 2f, cy = h / 2f;
        canvas.drawCircle(cx, cy, 17f, dotRing);
        canvas.drawCircle(cx, cy, 12f, dotFill);

        // Label status + atribusi
        String label = hasFix ? "PETA · GPS aktif" : "PETA · menunggu GPS…";
        float tw = labelText.measureText(label);
        canvas.drawRoundRect(14f, 14f, 14f + tw + 22f, 52f, 10f, 10f, labelBg);
        canvas.drawText(label, 25f, 41f, labelText);
        String attr = "© OpenStreetMap";
        float aw = labelText.measureText(attr);
        canvas.drawText(attr, w - aw - 12f, h - 12f, labelText);
    }

    private Bitmap tile(final int z, final int x, final int y) {
        final String key = z + "-" + x + "-" + y;
        Bitmap b = memory.get(key);
        if (b != null) return b;
        final File f = new File(cacheDir, key + ".png");
        if (f.exists()) {
            Bitmap fromDisk = BitmapFactory.decodeFile(f.getAbsolutePath());
            if (fromDisk != null) {
                memory.put(key, fromDisk);
                return fromDisk;
            }
        }
        // Unduh di latar (sekali per ubin per sesi dide-duplikasi kasar via file .part)
        net.execute(new Runnable() {
            @Override
            public void run() {
                File part = new File(cacheDir, key + ".part");
                if (part.exists()) return;
                try {
                    part.createNewFile();
                    URL url = new URL("https://tile.openstreetmap.org/" + z + "/" + x + "/" + y + ".png");
                    HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                    conn.setConnectTimeout(6000);
                    conn.setReadTimeout(8000);
                    conn.setRequestProperty("User-Agent", "MuseCarLauncher/1.2 (head unit Android)");
                    InputStream in = conn.getInputStream();
                    FileOutputStream out = new FileOutputStream(f);
                    byte[] buf = new byte[8192];
                    int r;
                    while ((r = in.read(buf)) > 0) out.write(buf, 0, r);
                    out.close();
                    in.close();
                    conn.disconnect();
                    ui.post(new Runnable() {
                        @Override
                        public void run() { invalidate(); }
                    });
                } catch (Exception e) {
                    // offline / gagal: biarkan placeholder, coba lagi lain waktu
                } finally {
                    part.delete();
                }
            }
        });
        return null;
    }
}
