package com.spywell.vicard;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.FirebaseMessaging;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONObject;

/**
 * Firebase Cloud Messaging for LiveCard, so notifications arrive when the app is closed.
 * No google-services.json in the build: the Firebase settings come from LiveCard's server (rpc lc_fcm_app_cfg)
 * and are kept in prefs; this provider starts Firebase early in every app start (before Firebase's own provider).
 * Until the admin uploads the Firebase files, the server returns nothing and the 15-minute check (PushWorker) still works.
 */
public class LcFcm extends ContentProvider {
  static SharedPreferences prefs(Context c) { return c.getSharedPreferences("lcfcm", Context.MODE_PRIVATE); }

  static synchronized boolean ensure(Context c) {
    try {
      if (!FirebaseApp.getApps(c).isEmpty()) return true;
      SharedPreferences p = prefs(c);
      String app = p.getString("app", ""), api = p.getString("api", ""), proj = p.getString("proj", ""), snd = p.getString("snd", "");
      if (app.isEmpty() || api.isEmpty() || proj.isEmpty() || snd.isEmpty()) return false;
      FirebaseApp.initializeApp(c, new FirebaseOptions.Builder().setApplicationId(app).setApiKey(api).setProjectId(proj).setGcmSenderId(snd).build());
      return true;
    } catch (Throwable e) { return false; }
  }

  static String rpc(String fn, JSONObject body) throws Exception {
    HttpURLConnection h = (HttpURLConnection) new URL(PushWorker.SB + "/rest/v1/rpc/" + fn).openConnection();
    h.setConnectTimeout(15000); h.setReadTimeout(15000);
    h.setRequestMethod("POST"); h.setDoOutput(true);
    h.setRequestProperty("apikey", PushWorker.KEY);
    h.setRequestProperty("Content-Type", "application/json");
    OutputStream os = h.getOutputStream(); os.write(body.toString().getBytes("UTF-8")); os.close();
    if (h.getResponseCode() != 200) return null;
    InputStream in = h.getInputStream(); ByteArrayOutputStream bo = new ByteArrayOutputStream();
    byte[] buf = new byte[4096]; int n; while ((n = in.read(buf)) > 0) bo.write(buf, 0, n); in.close();
    return bo.toString("UTF-8");
  }

  static void sendToken(final Context c, final String token) {
    final String key = PushWorker.prefs(c).getString("key", "");
    if (key.isEmpty() || token == null || token.isEmpty()) return;
    new Thread(new Runnable() { public void run() {
      try { JSONObject b = new JSONObject(); b.put("p_key", key); b.put("p_token", token); rpc("lc_push_fcm_token", b); } catch (Throwable e) {}
    } }).start();
  }

  /** Called from MainActivity.pushSetup (via reflection, so the admin build needs no Firebase). */
  public static void start(final Context ctx) {
    final Context c = ctx.getApplicationContext();
    new Thread(new Runnable() { public void run() {
      try {
        JSONObject b = new JSONObject(); b.put("p_pkg", c.getPackageName());
        String r = rpc("lc_fcm_app_cfg", b);
        if (r != null && r.trim().startsWith("{")) {
          JSONObject o = new JSONObject(r);
          prefs(c).edit().putString("app", o.optString("app_id")).putString("api", o.optString("api_key"))
            .putString("proj", o.optString("project_id")).putString("snd", o.optString("sender")).apply();
        }
      } catch (Throwable e) {}
      if (!ensure(c)) return;
      try {
        FirebaseMessaging.getInstance().getToken().addOnCompleteListener(new com.google.android.gms.tasks.OnCompleteListener<String>() {
          public void onComplete(com.google.android.gms.tasks.Task<String> t) { if (t.isSuccessful()) sendToken(c, t.getResult()); }
        });
      } catch (Throwable e) {}
    } }).start();
  }

  @Override public boolean onCreate() { try { ensure(getContext()); } catch (Throwable e) {} return true; }
  @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
  @Override public String getType(Uri u) { return null; }
  @Override public Uri insert(Uri u, ContentValues v) { return null; }
  @Override public int delete(Uri u, String s, String[] a) { return 0; }
  @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
