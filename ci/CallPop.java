package com.spywell.vicard;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.telephony.PhoneStateListener;
import android.telephony.TelephonyCallback;
import android.telephony.TelephonyManager;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

/** LiveCard CRM: after a call started from the CRM ends, show a follow-up popup (Truecaller style) so the entry is not missed. */
public class CallPop {
  static final String[] OUT = {"रुचि है", "बाद में कॉल", "फ़ोन नहीं उठा", "व्यस्त था", "ऑर्डर मिला", "मीटिंग तय", "रुचि नहीं"};
  static final String[] DUE = {"2 घंटे बाद", "आज शाम", "कल सुबह", "3 दिन", "1 हफ़्ता"};
  static final int RED = 0xFFED1C24;
  static Object cb; // listener kept alive
  static View shown;

  static SharedPreferences prefs(Context c) { return c.getApplicationContext().getSharedPreferences("lc_callpop", Context.MODE_PRIVATE); }

  static JSONObject pending(Context c) {
    try { String s = prefs(c).getString("pend", ""); if (s.isEmpty()) return null;
      JSONObject j = new JSONObject(s);
      if (System.currentTimeMillis() - j.optLong("t", 0) > 4L * 3600 * 1000) { prefs(c).edit().remove("pend").apply(); return null; }
      return j; } catch (Throwable e) { return null; }
  }
  static void setPending(Context c, JSONObject j) { prefs(c).edit().putString("pend", j == null ? "" : j.toString()).apply(); }

  static boolean phoneOk(Context c) {
    return Build.VERSION.SDK_INT < 23 || c.checkSelfPermission(android.Manifest.permission.READ_PHONE_STATE) == android.content.pm.PackageManager.PERMISSION_GRANTED;
  }
  static boolean overlayOk(Context c) { return Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(c); }

  /** Start listening to call state (needs READ_PHONE_STATE on Android 12+). Call on the main thread. */
  static void listen(final Context ctx) {
    final Context c = ctx.getApplicationContext();
    if (cb != null || !phoneOk(c)) return;
    try {
      TelephonyManager tm = (TelephonyManager) c.getSystemService(Context.TELEPHONY_SERVICE);
      if (Build.VERSION.SDK_INT >= 31) {
        Cb12 k = new Cb12(c); tm.registerTelephonyCallback(c.getMainExecutor(), k); cb = k;
      } else {
        PhoneStateListener l = new PhoneStateListener() { @Override public void onCallStateChanged(int st, String n) { onState(c, st); } };
        tm.listen(l, PhoneStateListener.LISTEN_CALL_STATE); cb = l;
      }
    } catch (Throwable e) { cb = null; }
  }
  static class Cb12 extends TelephonyCallback implements TelephonyCallback.CallStateListener {
    final Context c; Cb12(Context c) { this.c = c; }
    @Override public void onCallStateChanged(int st) { onState(c, st); }
  }

  static void onState(Context c, int st) {
    JSONObject j = pending(c); if (j == null) return;
    try {
      String ph = j.optString("ph", "dial");
      if (st != TelephonyManager.CALL_STATE_IDLE && "dial".equals(ph)) { j.put("ph", "live"); setPending(c, j); }
      else if (st == TelephonyManager.CALL_STATE_IDLE && "live".equals(ph)) {
        j.put("ph", "ended"); setPending(c, j);
        if (overlayOk(c)) show(c, j);
      }
    } catch (Throwable e) {}
  }

  static int dp(Context c, float v) { return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()); }
  static GradientDrawable bg(int fill, int stroke, Context c, float r) { GradientDrawable g = new GradientDrawable(); g.setColor(fill); g.setCornerRadius(dp(c, r)); if (stroke != 0) g.setStroke(dp(c, 1.5f), stroke); return g; }
  static TextView tv(Context c, String s, float sp, int col, boolean bold) { TextView t = new TextView(c); t.setText(s); t.setTextSize(sp); t.setTextColor(col); if (bold) t.setTypeface(null, android.graphics.Typeface.BOLD); return t; }

  static void close(Context c) {
    try { if (shown != null) ((WindowManager) c.getApplicationContext().getSystemService(Context.WINDOW_SERVICE)).removeView(shown); } catch (Throwable e) {}
    shown = null;
  }

  static void show(final Context ctx, final JSONObject j) {
    final Context c = ctx.getApplicationContext();
    close(c);
    try {
      final WindowManager wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
      final String[] pick = {"", ""};
      LinearLayout card = new LinearLayout(c); card.setOrientation(LinearLayout.VERTICAL);
      card.setBackground(bg(Color.WHITE, 0, c, 22)); card.setPadding(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 14));
      LinearLayout top = new LinearLayout(c); top.setGravity(Gravity.CENTER_VERTICAL);
      TextView logo = tv(c, "LiveCard CRM", 13, Color.WHITE, true); logo.setBackground(bg(RED, 0, c, 20)); logo.setPadding(dp(c, 10), dp(c, 3), dp(c, 10), dp(c, 3));
      top.addView(logo);
      TextView x = tv(c, "✖", 20, 0xFF888888, true); x.setPadding(dp(c, 12), 0, dp(c, 4), 0);
      LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, 1, 1f); top.addView(new View(c), sp); top.addView(x);
      card.addView(top);
      String nm = j.optString("name", ""); if (nm.isEmpty()) nm = j.optString("mobile", "");
      TextView name = tv(c, nm, 21, 0xFF1A1A1A, true); name.setPadding(0, dp(c, 8), 0, 0); card.addView(name);
      String sub = j.optString("biz", ""); String mob = j.optString("mobile", "");
      if (!mob.isEmpty()) sub = sub.isEmpty() ? mob : sub + " · " + mob;
      if (!sub.isEmpty()) card.addView(tv(c, sub, 14, 0xFF6B6B6B, false));
      card.addView(tv(c, "कॉल कैसी रही?", 15, 0xFFB8121A, true));
      final LinearLayout outRow = chips(c, OUT, pick, 0); card.addView(scroll(c, outRow));
      card.addView(tv(c, "अगला फ़ॉलो-अप कब?", 15, 0xFFB8121A, true));
      final LinearLayout dueRow = chips(c, DUE, pick, 1); card.addView(scroll(c, dueRow));
      final EditText note = new EditText(c); note.setHint("नोट (ज़रूरी नहीं)"); note.setTextSize(15); note.setSingleLine(false); note.setMaxLines(3);
      note.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
      note.setBackground(bg(0xFFF7F7F9, 0xFFE0E0E0, c, 12)); note.setPadding(dp(c, 12), dp(c, 8), dp(c, 12), dp(c, 8));
      LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, -2); np.topMargin = dp(c, 10); card.addView(note, np);
      LinearLayout btns = new LinearLayout(c); LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2); bp.topMargin = dp(c, 12);
      TextView save = tv(c, "💾 सेव करें", 16, Color.WHITE, true); save.setGravity(Gravity.CENTER); save.setBackground(bg(RED, 0, c, 12)); save.setPadding(0, dp(c, 12), 0, dp(c, 12));
      TextView app = tv(c, "ऐप में खोलें", 15, RED, true); app.setGravity(Gravity.CENTER); app.setBackground(bg(Color.WHITE, RED, c, 12)); app.setPadding(0, dp(c, 12), 0, dp(c, 12));
      LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, -2, 1.3f), b2 = new LinearLayout.LayoutParams(0, -2, 1f); b2.leftMargin = dp(c, 10);
      btns.addView(save, b1); btns.addView(app, b2); card.addView(btns, bp);
      ScrollView sv = new ScrollView(c); sv.addView(card);
      LinearLayout root = new LinearLayout(c); root.setPadding(dp(c, 10), dp(c, 10), dp(c, 10), dp(c, 14)); root.addView(sv, new LinearLayout.LayoutParams(-1, -2));
      int type = Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE;
      WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-1, -2, type,
        WindowManager.LayoutParams.FLAG_DIM_BEHIND | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT);
      lp.dimAmount = 0.45f; lp.gravity = Gravity.BOTTOM; lp.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN | WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN;
      x.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { finish(c, j, false, "", "", null); } });
      save.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
        if (pick[0].isEmpty() && pick[1].isEmpty() && note.getText().toString().trim().isEmpty()) { Toast.makeText(c, "कॉल का नतीजा या फ़ॉलो-अप चुनें", Toast.LENGTH_SHORT).show(); return; }
        String due = pick[1].isEmpty() && "बाद में कॉल".equals(pick[0]) ? "कल सुबह" : pick[1];
        finish(c, j, true, pick[0], note.getText().toString().trim(), due);
        Toast.makeText(c, "✔ फ़ॉलो-अप सेव हो गया", Toast.LENGTH_SHORT).show();
      } });
      app.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
        close(c);
        try { j.put("ph", "app"); setPending(c, j); } catch (Throwable e) {}
        try { Intent i = new Intent(c, MainActivity.class); i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT); c.startActivity(i); } catch (Throwable e) {}
      } });
      wm.addView(root, lp); shown = root;
    } catch (Throwable e) { shown = null; }
  }

  static HorizontalScrollView scroll(Context c, View v) { HorizontalScrollView h = new HorizontalScrollView(c); h.setHorizontalScrollBarEnabled(false); h.addView(v); h.setPadding(0, dp(c, 4), 0, dp(c, 6)); return h; }
  static LinearLayout chips(final Context c, final String[] L, final String[] pick, final int slot) {
    final LinearLayout row = new LinearLayout(c);
    for (final String s : L) {
      final TextView t = tv(c, s, 14, 0xFF333333, true); t.setPadding(dp(c, 12), dp(c, 7), dp(c, 12), dp(c, 7)); t.setBackground(bg(0xFFF2F2F4, 0, c, 18));
      LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2); p.rightMargin = dp(c, 6); row.addView(t, p);
      t.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
        pick[slot] = s.equals(pick[slot]) ? "" : s;
        for (int i = 0; i < row.getChildCount(); i++) { TextView o = (TextView) row.getChildAt(i); boolean on = o.getText().toString().equals(pick[slot]);
          o.setBackground(bg(on ? 0xFFFFF0F0 : 0xFFF2F2F4, on ? RED : 0, c, 18)); o.setTextColor(on ? 0xFFB8121A : 0xFF333333); }
      } });
    }
    return row;
  }

  static String dueIso(String d) {
    if (d == null || d.isEmpty()) return null;
    Calendar k = Calendar.getInstance();
    if ("2 घंटे बाद".equals(d)) k.add(Calendar.HOUR_OF_DAY, 2);
    else if ("आज शाम".equals(d)) { if (k.get(Calendar.HOUR_OF_DAY) >= 18) k.add(Calendar.HOUR_OF_DAY, 1); else { k.set(Calendar.HOUR_OF_DAY, 18); k.set(Calendar.MINUTE, 0); } }
    else { k.add(Calendar.DAY_OF_MONTH, "कल सुबह".equals(d) ? 1 : "3 दिन".equals(d) ? 3 : 7); k.set(Calendar.HOUR_OF_DAY, 10); k.set(Calendar.MINUTE, 0); }
    SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US); f.setTimeZone(TimeZone.getTimeZone("UTC"));
    return f.format(k.getTime());
  }

  /** Close the popup and send the result (saved or "entry pending"); failed sends wait in a queue the CRM page picks up. */
  static void finish(final Context c, JSONObject j, boolean saved, String outcome, String note, String due) {
    close(c);
    setPending(c, null);
    final JSONObject r = new JSONObject();
    try { r.put("p_contact", j.optString("id")); r.put("p_outcome", outcome == null ? "" : outcome); r.put("p_note", note == null ? "" : note);
      String iso = dueIso(due); r.put("p_due", iso == null ? JSONObject.NULL : iso); r.put("p_saved", saved); } catch (Throwable e) {}
    final String url = j.optString("url", ""), key = j.optString("key", ""), tok = j.optString("tok", "");
    new Thread(new Runnable() { public void run() {
      boolean ok = false;
      try {
        if (!url.startsWith("https://") || tok.isEmpty()) throw new Exception("no token");
        HttpURLConnection h = (HttpURLConnection) new URL(url + "/rest/v1/rpc/lc_crm_call_result").openConnection();
        h.setRequestMethod("POST"); h.setConnectTimeout(15000); h.setReadTimeout(15000); h.setDoOutput(true);
        h.setRequestProperty("Content-Type", "application/json"); h.setRequestProperty("apikey", key); h.setRequestProperty("Authorization", "Bearer " + tok);
        OutputStream o = h.getOutputStream(); o.write(r.toString().getBytes("UTF-8")); o.close();
        ok = h.getResponseCode() / 100 == 2; h.disconnect();
      } catch (Throwable e) {}
      if (!ok) queue(c, r);
    } }).start();
  }
  static synchronized void queue(Context c, JSONObject r) {
    try { JSONArray a = new JSONArray(prefs(c).getString("q", "[]")); a.put(r); prefs(c).edit().putString("q", a.toString()).apply(); } catch (Throwable e) {}
  }
  static synchronized String take(Context c) {
    String s = prefs(c).getString("q", "[]"); prefs(c).edit().putString("q", "[]").apply(); return s;
  }
}
