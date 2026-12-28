package com.spywell.vicard;

// 28 Dec 2026: LiveCard QR on the home screen (feature-gap audit; John: "Koi problem na ho Better kar do").
// The web page (livecard.in/studio/protools/) hands the user's card QR picture and name to ViNative.setWidget();
// this widget only shows that picture, so it works with no internet. Tap opens the प्रो टूल page in the app.
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.widget.RemoteViews;
import java.io.File;

public class LcWidget extends AppWidgetProvider {
  @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
    for (int id : ids) { try { m.updateAppWidget(id, views(c)); } catch (Exception e) {} }
  }

  static RemoteViews views(Context c) {
    String pkg = c.getPackageName();
    int lay = c.getResources().getIdentifier("lc_widget", "layout", pkg);
    int qr = c.getResources().getIdentifier("lcw_qr", "id", pkg), nm = c.getResources().getIdentifier("lcw_name", "id", pkg),
        sub = c.getResources().getIdentifier("lcw_sub", "id", pkg), root = c.getResources().getIdentifier("lcw_root", "id", pkg);
    RemoteViews v = new RemoteViews(pkg, lay);
    SharedPreferences p = c.getSharedPreferences("lc_widget", 0);
    File f = new File(c.getFilesDir(), "lc_widget_qr.png");
    Bitmap b = null;
    try { if (f.exists()) b = BitmapFactory.decodeFile(f.getAbsolutePath()); } catch (Exception e) {}
    if (b != null) {
      v.setImageViewBitmap(qr, b);
      v.setTextViewText(nm, p.getString("name", "LiveCard"));
      v.setTextViewText(sub, "स्कैन करें · मेरा कार्ड");
    } else {
      int ic = c.getResources().getIdentifier("ic_launcher", "mipmap", pkg);
      if (ic != 0) v.setImageViewResource(qr, ic);
      v.setTextViewText(nm, "LiveCard QR");
      v.setTextViewText(sub, "अपना QR लगाने के लिए टैप करें");
    }
    Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://livecard.in/studio/protools/?t=wp"));
    i.setClassName(c, pkg + ".MainActivity");
    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
    v.setOnClickPendingIntent(root, PendingIntent.getActivity(c, 7101, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    return v;
  }
}
