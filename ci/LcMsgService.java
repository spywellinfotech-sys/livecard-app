package com.spywell.vicard;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import java.util.Map;

/** Shows a LiveCard notification the moment the server sends it, even when the app is closed. */
public class LcMsgService extends FirebaseMessagingService {
  @Override public void onNewToken(String token) { LcFcm.sendToken(getApplicationContext(), token); }

  @Override public void onMessageReceived(RemoteMessage m) {
    try {
      Map<String, String> d = m.getData();
      if (d == null || d.isEmpty()) return;
      if (PushWorker.prefs(this).getString("key", "").isEmpty()) return; // logged out on this phone
      long id = 0; try { id = Long.parseLong(d.get("id")); } catch (Exception e) {}
      String t = d.get("t"), b = d.get("b"), u = d.get("u");
      PushWorker.channel(this);
      PushWorker.show(this, (int) (id % 100000), t == null ? "LiveCard" : t, b == null ? "" : b, u == null ? "/studio/" : u);
      android.content.SharedPreferences p = PushWorker.prefs(this);
      if (id > p.getLong("since", 0)) p.edit().putLong("since", id).apply();
    } catch (Throwable e) {}
  }
}
