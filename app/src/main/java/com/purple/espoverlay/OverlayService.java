package com.purple.espoverlay;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.View;
import android.view.WindowManager;

import androidx.annotation.Nullable;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;

public class OverlayService extends Service {

    private WindowManager wm;
    private View overlayView;
    private Handler handler = new Handler(Looper.getMainLooper());
    private Paint paint = new Paint();

    // Путь к файлу, который пишет Frida (внешняя память)
    private static final String ESP_FILE = "/sdcard/esp.json";

    private Runnable updateRunnable = new Runnable() {
        @Override
        public void run() {
            if (overlayView != null) overlayView.invalidate();
            handler.postDelayed(this, 100);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();

        // Канал уведомления (Android 8+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    "esp", "ESP Overlay", NotificationManager.IMPORTANCE_LOW);
            NotificationManager nm = getSystemService(NotificationManager.class);
            nm.createNotificationChannel(ch);

            Notification n = new Notification.Builder(this, "esp")
                    .setContentTitle("ESP Overlay")
                    .setContentText("Running")
                    .setSmallIcon(android.R.drawable.ic_menu_info_details)
                    .build();
            startForeground(1, n);
        }

        // Настройка paint
        paint.setColor(Color.RED);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(4f);

        // Создаём overlay-окно
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);

        overlayView = new View(this) {
            @Override
            protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                drawEsp(canvas);
            }
        };

        int type;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
        } else {
            type = WindowManager.LayoutParams.TYPE_PHONE;
        }

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
        );

        wm.addView(overlayView, params);

        handler.post(updateRunnable);
    }

    private void drawEsp(Canvas canvas) {
        try {
            File f = new File(ESP_FILE);
            if (!f.exists()) return;

            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new FileReader(f))) {
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
            }

            JSONArray arr = new JSONArray(sb.toString());
            int w = canvas.getWidth();
            int h = canvas.getHeight();

            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                float x = (float) o.getDouble("sx");
                float y = (float) o.getDouble("sy");
                // Рисуем квадрат 20x20
                canvas.drawRect(x - 10, y - 40, x + 10, y, paint);
            }
        } catch (Exception e) {
            // ignore
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(updateRunnable);
        if (overlayView != null) {
            try { wm.removeView(overlayView); } catch (Exception e) {}
        }
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
