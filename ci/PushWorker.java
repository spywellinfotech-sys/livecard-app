package com.spywell.vicard;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.TimeUnit;
import org.json.JSONArray;
import org.json.JSONObject;

/** Checks LiveCard for new notifications in the background (every ~15 min) and shows them. No Firebase needed. */
public class PushWorker extends Worker {
  static final String SB = "https://rxhanrtoaplwphmwpgqg.supabase.co";
  static final String KEY = "sb_publishable_C76zU42qscFbBnfOcn5Zew_1VcRcL4d";
  static final String CH = "livecard_main";
  static final String WORK = "lc_push_poll";

  public PushWorker(@NonNull Context c, @NonNull WorkerParameters p) { super(c, p); }

  static SharedPreferences prefs(Context c) { return c.getSharedPreferences("lcpush", Context.MODE_PRIVATE); }

  static void channel(Context c) {
    if (Build.VERSION.SDK_INT >= 26) {
      NotificationChannel ch = new NotificationChannel(CH, "LiveCard", NotificationManager.IMPORTANCE_HIGH);
      ch.setDescription("Enquiry, messages, card views and reminders");
      NotificationManager nm = c.getSystemService(NotificationManager.class);
      if (nm != null) nm.createNotificationChannel(ch);
    }
  }

  static void schedule(Context c) {
    Constraints cs = new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build();
    PeriodicWorkRequest r = new PeriodicWorkRequest.Builder(PushWorker.class, 15, TimeUnit.MINUTES).setConstraints(cs).build();
    WorkManager.getInstance(c).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, r);
  }

  static void runNow(Context c) {
    Constraints cs = new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build();
    WorkManager.getInstance(c).enqueue(new OneTimeWorkRequest.Builder(PushWorker.class).setConstraints(cs).build());
  }

  static void setup(Context c, String key, long since) {
    SharedPreferences p = prefs(c);
    if (!key.equals(p.getString("key", ""))) p.edit().putString("key", key).putLong("since", since).apply();
    channel(c);
    schedule(c);
  }

  static void off(Context c) {
    prefs(c).edit().remove("key").apply();
    WorkManager.getInstance(c).cancelUniqueWork(WORK);
  }

  @NonNull @Override public Result doWork() {
    Context c = getApplicationContext();
    SharedPreferences p = prefs(c);
    String key = p.getString("key", "");
    if (key.isEmpty()) return Result.success();
    long since = p.getLong("since", 0);
    try {
      HttpURLConnection h = (HttpURLConnection) new URL(SB + "/rest/v1/rpc/lc_push_pull").openConnection();
      h.setConnectTimeout(15000); h.setReadTimeout(15000);
      h.setRequestMethod("POST"); h.setDoOutput(true);
      h.setRequestProperty("apikey", KEY);
      h.setRequestProperty("Content-Type", "application/json");
      JSONObject body = new JSONObject(); body.put("p_key", key); body.put("p_since", since);
      OutputStream os = h.getOutputStream(); os.write(body.toString().getBytes("UTF-8")); os.close();
      if (h.getResponseCode() != 200) return Result.retry();
      InputStream in = h.getInputStream(); ByteArrayOutputStream bo = new ByteArrayOutputStream();
      byte[] buf = new byte[4096]; int n; while ((n = in.read(buf)) > 0) bo.write(buf, 0, n); in.close();
      JSONObject res = new JSONObject(bo.toString("UTF-8"));
      if (res.optBoolean("gone", false)) { off(c); return Result.success(); }
      JSONArray items = res.optJSONArray("items");
      if (items == null) return Result.success();
      channel(c);
      long max = since;
      for (int i = 0; i < items.length(); i++) {
        JSONObject it = items.getJSONObject(i);
        long id = it.optLong("id", 0);
        if (id > max) max = id;
        show(c, (int) (id % 100000), it.optString("t", "LiveCard"), it.optString("b", ""), it.optString("u", "/studio/"));
      }
      if (max != since) p.edit().putLong("since", max).apply();
      return Result.success();
    } catch (Exception e) {
      return Result.retry();
    }
  }

  static int smallIcon(Context c) {
    int r = c.getResources().getIdentifier("lc_notif", "drawable", c.getPackageName());
    return r != 0 ? r : c.getApplicationInfo().icon;
  }

  static android.graphics.Bitmap largeIcon(Context c) {
    try {
      int r = c.getResources().getIdentifier("lc_large", "drawable", c.getPackageName());
      return r != 0 ? android.graphics.BitmapFactory.decodeResource(c.getResources(), r) : null;
    } catch (Exception e) { return null; }
  }

  static void show(Context c, int id, String title, String text, String url) {
    try {
      if (url == null || url.isEmpty()) url = "/studio/";
      if (url.startsWith("/")) url = "https://livecard.in" + url;
      Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
      i.setClass(c, MainActivity.class);
      i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
      PendingIntent pi = PendingIntent.getActivity(c, id, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
      NotificationCompat.Builder b = new NotificationCompat.Builder(c, CH)
        .setSmallIcon(smallIcon(c))
        .setColor(0xFFD4141C)
        .setLargeIcon(largeIcon(c))
        .setContentTitle(title)
        .setContentText(text)
        .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .setContentIntent(pi);
      NotificationManagerCompat.from(c).notify(id, b.build());
    } catch (SecurityException e) {
      // notification permission not given
    } catch (Exception e) {}
  }
}
