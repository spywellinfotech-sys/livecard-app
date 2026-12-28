package com.spywell.vicard;

import android.content.ContentValues;
import android.content.Intent;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import java.io.OutputStream;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.webkit.WebView;
import androidx.activity.OnBackPressedCallback;
import com.getcapacitor.BridgeActivity;
import android.Manifest;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.provider.CallLog;
import android.provider.CalendarContract;
import android.provider.ContactsContract;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import org.json.JSONArray;
import org.json.JSONObject;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.Credential;
import androidx.credentials.CustomCredential;
import androidx.credentials.exceptions.GetCredentialException;
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import java.util.concurrent.Executors;

public class MainActivity extends BridgeActivity {
  // Play Store build: tools/play_source.py (run by .github/workflows/play.yml) sets this to true and swaps the marked blocks
  static final boolean PLAY = false; // PLAY-FLAG
  static final String GOOGLE_WEB_CLIENT = "84303646221-14c06g7bdgoh8mtlipfheoq4q1p74lc0.apps.googleusercontent.com";

  private boolean extApp(String u) {
    if (u == null) return true;
    String l = u.toLowerCase();
    if (!(l.startsWith("http://") || l.startsWith("https://"))) return true;
    // social apps, WhatsApp, maps, Play Store: hand to Android so the native app (Instagram, Facebook, YouTube...) or the browser opens
    if (l.matches("https?://([a-z0-9-]+\\.)*(wa\\.me|whatsapp\\.com|instagram\\.com|instagr\\.am|facebook\\.com|fb\\.com|fb\\.me|fb\\.watch|m\\.me|messenger\\.com|twitter\\.com|x\\.com|t\\.co|linkedin\\.com|lnkd\\.in|t\\.me|telegram\\.me|telegram\\.dog|threads\\.net|threads\\.com|snapchat\\.com|pinterest\\.com|pin\\.it|tiktok\\.com|youtube\\.com|youtu\\.be|g\\.page|maps\\.app\\.goo\\.gl|play\\.google\\.com|accounts\\.google\\.com)([/?#:].*)?")) return true;
    return l.matches("https?://maps\\.google\\.[a-z.]+([/?#].*)?") || l.contains("goo.gl/maps") || l.contains("google.com/maps");
  }
  private void openExt(String u) {
    try { Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(u)); i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(i); } catch (Throwable e) {}
  }
  private void showWeb(final String url) {
    try {
      final android.app.Dialog d = new android.app.Dialog(this, android.R.style.Theme_DeviceDefault_Light_NoActionBar);
      android.widget.LinearLayout root = new android.widget.LinearLayout(this);
      root.setOrientation(android.widget.LinearLayout.VERTICAL);
      root.setBackgroundColor(0xFFFFFFFF);
      if (PLAY) {
        // Android 15+ draws apps edge to edge: keep the red bar below the status bar
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root, (v, ins) -> {
          androidx.core.graphics.Insets b = ins.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars() | androidx.core.view.WindowInsetsCompat.Type.displayCutout() | androidx.core.view.WindowInsetsCompat.Type.ime());
          v.setPadding(b.left, b.top, b.right, b.bottom);
          return androidx.core.view.WindowInsetsCompat.CONSUMED;
        });
      }
      float dp = getResources().getDisplayMetrics().density;
      android.widget.LinearLayout bar = new android.widget.LinearLayout(this);
      bar.setOrientation(android.widget.LinearLayout.HORIZONTAL);
      bar.setGravity(android.view.Gravity.CENTER_VERTICAL);
      bar.setBackgroundColor(0xFFD4141C);
      bar.setPadding((int)(6*dp), (int)(4*dp), (int)(6*dp), (int)(4*dp));
      android.widget.TextView close = new android.widget.TextView(this);
      close.setText("✕"); close.setTextColor(0xFFFFFFFF); close.setTextSize(22); close.setPadding((int)(12*dp),(int)(6*dp),(int)(14*dp),(int)(6*dp));
      final android.widget.TextView title = new android.widget.TextView(this);
      title.setTextColor(0xFFFFFFFF); title.setTextSize(15); title.setSingleLine(true);
      title.setEllipsize(android.text.TextUtils.TruncateAt.END); title.setText(url);
      android.widget.LinearLayout.LayoutParams tp = new android.widget.LinearLayout.LayoutParams(0, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
      final android.widget.ProgressBar pb = new android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
      pb.setMax(100);
      bar.addView(close); bar.addView(title, tp);
      root.addView(bar, new android.widget.LinearLayout.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, (int)(52*dp)));
      root.addView(pb, new android.widget.LinearLayout.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, (int)(3*dp)));
      final WebView w = new WebView(this);
      android.webkit.WebSettings ws = w.getSettings();
      ws.setJavaScriptEnabled(true); ws.setDomStorageEnabled(true); ws.setLoadWithOverviewMode(true); ws.setUseWideViewPort(true);
      ws.setSupportZoom(true); ws.setBuiltInZoomControls(true); ws.setDisplayZoomControls(false);
      w.setWebViewClient(new android.webkit.WebViewClient() {
        @Override public boolean shouldOverrideUrlLoading(WebView v, android.webkit.WebResourceRequest r) {
          String u = r.getUrl().toString();
          if (extApp(u)) { openExt(u); return true; }
          return false;
        }
        @Override public void onPageFinished(WebView v, String u) { String t = v.getTitle(); title.setText(t != null && t.length() > 0 ? t : u); }
      });
      w.setWebChromeClient(new android.webkit.WebChromeClient() {
        @Override public void onProgressChanged(WebView v, int p) { pb.setProgress(p); pb.setVisibility(p >= 100 ? android.view.View.INVISIBLE : android.view.View.VISIBLE); }
      });
      root.addView(w, new android.widget.LinearLayout.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
      close.setOnClickListener(new android.view.View.OnClickListener() { public void onClick(android.view.View v) { d.dismiss(); } });
      d.setOnKeyListener(new android.content.DialogInterface.OnKeyListener() {
        public boolean onKey(android.content.DialogInterface di, int k, android.view.KeyEvent e) {
          if (k == android.view.KeyEvent.KEYCODE_BACK && e.getAction() == android.view.KeyEvent.ACTION_UP) { if (w.canGoBack()) w.goBack(); else d.dismiss(); return true; }
          return k == android.view.KeyEvent.KEYCODE_BACK;
        }
      });
      d.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() { public void onDismiss(android.content.DialogInterface di) { try { w.destroy(); } catch (Throwable e) {} } });
      d.setContentView(root);
      d.show();
      w.loadUrl(url);
    } catch (Throwable e) { openExt(url); }
  }
  public class VcBridge {
    @JavascriptInterface public String save(String b64, String name) {
      try {
        byte[] d = Base64.decode(b64, Base64.DEFAULT);
        ContentValues v = new ContentValues();
        v.put(MediaStore.Images.Media.DISPLAY_NAME, name + ".png");
        v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
        if (android.os.Build.VERSION.SDK_INT >= 29) {
          v.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/DynaMe");
          v.put(MediaStore.Images.Media.IS_PENDING, 1);
        }
        android.net.Uri u = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
        if (u == null) return "";
        OutputStream o = getContentResolver().openOutputStream(u);
        o.write(d); o.close();
        if (android.os.Build.VERSION.SDK_INT >= 29) {
          ContentValues w = new ContentValues();
          w.put(MediaStore.Images.Media.IS_PENDING, 0);
          getContentResolver().update(u, w, null, null);
        }
        return u.toString();
      } catch (Exception e) { return ""; }
    }
    @JavascriptInterface public String saveFile(String b64, String name, String mime) {
      try {
        if (android.os.Build.VERSION.SDK_INT < 29) return "";
        byte[] d = Base64.decode(b64, Base64.DEFAULT);
        ContentValues v = new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
        v.put(MediaStore.MediaColumns.MIME_TYPE, mime);
        v.put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/LiveCard");
        v.put(MediaStore.MediaColumns.IS_PENDING, 1);
        android.net.Uri u = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
        if (u == null) return "";
        OutputStream o = getContentResolver().openOutputStream(u);
        o.write(d); o.close();
        ContentValues w = new ContentValues();
        w.put(MediaStore.MediaColumns.IS_PENDING, 0);
        getContentResolver().update(u, w, null, null);
        return u.toString();
      } catch (Exception e) { return ""; }
    }
    @JavascriptInterface public String nfcState() {
      android.nfc.NfcAdapter a = android.nfc.NfcAdapter.getDefaultAdapter(MainActivity.this);
      if (a == null) return "none"; return a.isEnabled() ? "on" : "off";
    }
    @JavascriptInterface public void cancelNfc() {
      runOnUiThread(new Runnable() { public void run() {
        try { android.nfc.NfcAdapter a = android.nfc.NfcAdapter.getDefaultAdapter(MainActivity.this); if (a != null) a.disableReaderMode(MainActivity.this); } catch (Exception e) {}
      } });
    }
    @JavascriptInterface public boolean writeNfc(final String url) {
      final android.nfc.NfcAdapter a = android.nfc.NfcAdapter.getDefaultAdapter(MainActivity.this);
      if (a == null || !a.isEnabled()) return false;
      runOnUiThread(new Runnable() { public void run() {
        try {
          a.enableReaderMode(MainActivity.this, new android.nfc.NfcAdapter.ReaderCallback() {
            public void onTagDiscovered(android.nfc.Tag tag) {
              String st;
              try {
                android.nfc.NdefMessage msg = new android.nfc.NdefMessage(android.nfc.NdefRecord.createUri(url));
                android.nfc.tech.Ndef nd = android.nfc.tech.Ndef.get(tag);
                if (nd != null) {
                  nd.connect();
                  if (!nd.isWritable()) st = "readonly";
                  else if (nd.getMaxSize() < msg.toByteArray().length) st = "small";
                  else { nd.writeNdefMessage(msg); st = "ok";
                    try { android.nfc.NdefMessage rb = nd.getNdefMessage(); if (rb == null || !java.util.Arrays.equals(rb.toByteArray(), msg.toByteArray())) st = "verify"; } catch (Exception ev) {} }
                  try { nd.close(); } catch (Exception e2) {}
                } else {
                  android.nfc.tech.NdefFormatable f = android.nfc.tech.NdefFormatable.get(tag);
                  if (f != null) { f.connect(); f.format(msg); try { f.close(); } catch (Exception e3) {} st = "ok"; }
                  else st = "unsupported";
                }
              } catch (Exception e) { st = "error"; }
              final String s2 = st;
              String uid = ""; try { byte[] id = tag.getId(); StringBuilder sb2 = new StringBuilder(); for (int i = 0; i < id.length; i++) { if (i > 0) sb2.append(':'); sb2.append(String.format("%02X", id[i])); } uid = sb2.toString(); } catch (Exception eu) {}
              jsCall("window.__nfcW&&window.__nfcW('{\\\"ok\\\":" + ("ok".equals(s2) ? "true" : "false") + ",\\\"err\\\":\\\"" + s2 + "\\\",\\\"uid\\\":\\\"" + uid + "\\\"}')");
              runOnUiThread(new Runnable() { public void run() { try { a.disableReaderMode(MainActivity.this); } catch (Exception e) {} } });
              jsCall("window.__vcNfc&&window.__vcNfc('" + s2 + "')");
            }
          }, android.nfc.NfcAdapter.FLAG_READER_NFC_A | android.nfc.NfcAdapter.FLAG_READER_NFC_B | android.nfc.NfcAdapter.FLAG_READER_NFC_F | android.nfc.NfcAdapter.FLAG_READER_NFC_V | android.nfc.NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK | android.nfc.NfcAdapter.FLAG_READER_NO_PLATFORM_SOUNDS, null);
        } catch (Exception e) { jsCall("window.__vcNfc&&window.__vcNfc('error')"); }
      } });
      return true;
    }
    // NFC read-only lock (22 Dec 2026, John: "Nfc card read only banega"): the tag must already hold exactly this link
    // (read back first), then it is made read-only for ever. Result: window.__nfcL('{"ok":..,"err":"locked|already|mismatch|empty|cantlock|unsupported|error","uid":".."}')
    @JavascriptInterface public boolean lockNfc(final String url) {
      final android.nfc.NfcAdapter a = android.nfc.NfcAdapter.getDefaultAdapter(MainActivity.this);
      if (a == null || !a.isEnabled()) return false;
      runOnUiThread(new Runnable() { public void run() {
        try {
          a.enableReaderMode(MainActivity.this, new android.nfc.NfcAdapter.ReaderCallback() {
            public void onTagDiscovered(android.nfc.Tag tag) {
              String st;
              try {
                byte[] want = new android.nfc.NdefMessage(android.nfc.NdefRecord.createUri(url)).toByteArray();
                android.nfc.tech.Ndef nd = android.nfc.tech.Ndef.get(tag);
                if (nd == null) st = "unsupported";
                else {
                  nd.connect();
                  android.nfc.NdefMessage cur = null; try { cur = nd.getNdefMessage(); } catch (Exception er) {}
                  if (cur == null) st = "empty";
                  else if (!java.util.Arrays.equals(cur.toByteArray(), want)) st = "mismatch";
                  else if (!nd.isWritable()) st = "already";
                  else if (!nd.canMakeReadOnly()) st = "cantlock";
                  else st = nd.makeReadOnly() ? "locked" : "cantlock";
                  try { nd.close(); } catch (Exception e2) {}
                }
              } catch (Exception e) { st = "error"; }
              final String s2 = st;
              String uid = ""; try { byte[] id = tag.getId(); StringBuilder sb2 = new StringBuilder(); for (int i = 0; i < id.length; i++) { if (i > 0) sb2.append(':'); sb2.append(String.format("%02X", id[i])); } uid = sb2.toString(); } catch (Exception eu) {}
              boolean ok = "locked".equals(s2) || "already".equals(s2);
              runOnUiThread(new Runnable() { public void run() { try { a.disableReaderMode(MainActivity.this); } catch (Exception e) {} } });
              jsCall("window.__nfcL&&window.__nfcL('{\\\"ok\\\":" + (ok ? "true" : "false") + ",\\\"err\\\":\\\"" + s2 + "\\\",\\\"uid\\\":\\\"" + uid + "\\\"}')");
            }
          }, android.nfc.NfcAdapter.FLAG_READER_NFC_A | android.nfc.NfcAdapter.FLAG_READER_NFC_B | android.nfc.NfcAdapter.FLAG_READER_NFC_F | android.nfc.NfcAdapter.FLAG_READER_NFC_V | android.nfc.NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK | android.nfc.NfcAdapter.FLAG_READER_NO_PLATFORM_SOUNDS, null);
        } catch (Exception e) { jsCall("window.__nfcL&&window.__nfcL('{\\\"ok\\\":false,\\\"err\\\":\\\"error\\\",\\\"uid\\\":\\\"\\\"}')"); }
      } });
      return true;
    }
    @JavascriptInterface public void emailFile(final String uri, final String to, final String subject, final String body) {
      runOnUiThread(new Runnable() { public void run() {
        try {
          Intent i = new Intent(Intent.ACTION_SEND);
          i.setType("application/pdf");
          i.putExtra(Intent.EXTRA_EMAIL, new String[]{ to });
          i.putExtra(Intent.EXTRA_SUBJECT, subject);
          i.putExtra(Intent.EXTRA_TEXT, body);
          i.putExtra(Intent.EXTRA_STREAM, Uri.parse(uri));
          i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
          Intent g = new Intent(i); g.setPackage("com.google.android.gm");
          try { startActivity(g); } catch (Exception e) { startActivity(Intent.createChooser(i, "Email")); }
        } catch (Exception e) {}
      } });
    }
    @JavascriptInterface public void shareFile(final String uri, final String mime) {
      runOnUiThread(new Runnable() { public void run() {
        try {
          Intent i = new Intent(Intent.ACTION_SEND);
          i.setType(mime == null || mime.isEmpty() ? "application/pdf" : mime);
          i.putExtra(Intent.EXTRA_STREAM, android.net.Uri.parse(uri));
          i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
          startActivity(Intent.createChooser(i, "Share"));
        } catch (Exception e) {}
      } });
    }
    @JavascriptInterface public void shareFileText(final String uri, final String mime, final String text) {
      runOnUiThread(new Runnable() { public void run() {
        try {
          Intent i = new Intent(Intent.ACTION_SEND);
          i.setType(mime == null || mime.isEmpty() ? "video/mp4" : mime);
          i.putExtra(Intent.EXTRA_STREAM, android.net.Uri.parse(uri));
          if (text != null && !text.isEmpty()) i.putExtra(Intent.EXTRA_TEXT, text);
          i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
          startActivity(Intent.createChooser(i, "Share"));
        } catch (Exception e) {}
      } });
    }
    // 28 Dec 2026 (John: "more sharing options"): share a saved file straight to one app (WhatsApp, Facebook, Instagram...)
    @JavascriptInterface public String appsAvail() {
      String[] P = { "com.whatsapp", "com.whatsapp.w4b", "com.facebook.katana", "com.facebook.lite", "com.instagram.android" };
      StringBuilder b = new StringBuilder();
      for (String p : P) { try { getPackageManager().getPackageInfo(p, 0); if (b.length() > 0) b.append(','); b.append(p); } catch (Exception e) {} }
      return b.toString();
    }
    @JavascriptInterface public boolean shareTo(final String uri, final String mime, final String text, final String pkg) {
      try { getPackageManager().getPackageInfo(pkg, 0); } catch (Exception e) { return false; }
      runOnUiThread(new Runnable() { public void run() {
        try {
          Intent i = new Intent(Intent.ACTION_SEND);
          i.setType(mime == null || mime.isEmpty() ? "video/mp4" : mime);
          i.putExtra(Intent.EXTRA_STREAM, android.net.Uri.parse(uri));
          if (text != null && !text.isEmpty()) i.putExtra(Intent.EXTRA_TEXT, text);
          i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
          i.setPackage(pkg);
          startActivity(i);
        } catch (Exception e) {
          try { Intent c = new Intent(Intent.ACTION_SEND); c.setType(mime); c.putExtra(Intent.EXTRA_STREAM, android.net.Uri.parse(uri)); c.putExtra(Intent.EXTRA_TEXT, text); c.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION); startActivity(Intent.createChooser(c, "Share")); } catch (Exception e2) {}
        }
      } });
      return true;
    }
    @JavascriptInterface public void share(final String uri) {
      runOnUiThread(new Runnable() { public void run() {
        try {
          Intent i = new Intent(Intent.ACTION_SEND);
          i.setType("image/png");
          i.putExtra(Intent.EXTRA_STREAM, android.net.Uri.parse(uri));
          i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
          startActivity(Intent.createChooser(i, "Share"));
        } catch (Exception e) {}
      } });
    }
    @JavascriptInterface public void shareImgText(final String uri, final String text) {
      runOnUiThread(new Runnable() { public void run() {
        try {
          Intent i = new Intent(Intent.ACTION_SEND);
          i.setType("image/png");
          i.putExtra(Intent.EXTRA_STREAM, android.net.Uri.parse(uri));
          i.putExtra(Intent.EXTRA_TEXT, text);
          i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
          startActivity(Intent.createChooser(i, "Share"));
        } catch (Exception e) {}
      } });
    }
    @JavascriptInterface public void shareText(final String text) {
      runOnUiThread(new Runnable() { public void run() {
        try {
          Intent i = new Intent(Intent.ACTION_SEND);
          i.setType("text/plain");
          i.putExtra(Intent.EXTRA_TEXT, text);
          startActivity(Intent.createChooser(i, "Share"));
        } catch (Exception e) {}
      } });
    }
    @JavascriptInterface public boolean openWa(final String phone, final String text, final boolean biz) {
      try {
        String u = "https://wa.me/" + (phone == null ? "" : phone) + "?text=" + Uri.encode(text == null ? "" : text);
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(u));
        i.setPackage(biz ? "com.whatsapp.w4b" : "com.whatsapp");
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
        return true;
      } catch (Exception e) { return false; }
    }

    @JavascriptInterface public void openWeb(final String url) {
      runOnUiThread(new Runnable() { public void run() { showWeb(url); } });
    }
    @JavascriptInterface public void openAuth(final String url) {
      runOnUiThread(new Runnable() { public void run() {
        try {
          androidx.browser.customtabs.CustomTabsIntent t = new androidx.browser.customtabs.CustomTabsIntent.Builder().build();
          t.launchUrl(MainActivity.this, Uri.parse(url));
        } catch (Throwable e) {
          try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (Throwable e2) {}
        }
      } });
    }
    /* Native "Sign in with Google" sheet (no supabase.co page). Result: window.__gNat({ok,token,err}). */
    @JavascriptInterface public boolean googleSignIn(final String hashedNonce) {
      runOnUiThread(new Runnable() { public void run() {
        try {
          GetSignInWithGoogleOption opt = new GetSignInWithGoogleOption.Builder(GOOGLE_WEB_CLIENT).setNonce(hashedNonce).build();
          GetCredentialRequest req = new GetCredentialRequest.Builder().addCredentialOption(opt).build();
          CredentialManager.create(MainActivity.this).getCredentialAsync(MainActivity.this, req, null, Executors.newSingleThreadExecutor(),
            new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
              @Override public void onResult(GetCredentialResponse r) {
                try {
                  Credential c = r.getCredential();
                  if (c instanceof CustomCredential && GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(c.getType())) {
                    String tok = GoogleIdTokenCredential.createFrom(((CustomCredential) c).getData()).getIdToken();
                    jsCall("window.__gNat&&window.__gNat({ok:true,token:" + JSONObject.quote(tok) + "})");
                  } else jsCall("window.__gNat&&window.__gNat({ok:false,err:'type'})");
                } catch (Exception e) { jsCall("window.__gNat&&window.__gNat({ok:false,err:" + JSONObject.quote(String.valueOf(e.getMessage())) + "})"); }
              }
              @Override public void onError(GetCredentialException e) {
                String t = String.valueOf(e.getType());
                jsCall("window.__gNat&&window.__gNat({ok:false,cancel:" + (t.contains("CANCELED") ? "true" : "false") + ",err:" + JSONObject.quote(t + ": " + e.getMessage()) + "})");
              }
            });
        } catch (Throwable e) { jsCall("window.__gNat&&window.__gNat({ok:false,err:" + JSONObject.quote(String.valueOf(e.getMessage())) + "})"); }
      }});
      return true;
    }
    @JavascriptInterface public void scanQr() {
      runOnUiThread(new Runnable() { public void run() {
        try {
          com.google.mlkit.vision.codescanner.GmsBarcodeScanner sc = com.google.mlkit.vision.codescanner.GmsBarcodeScanning.getClient(MainActivity.this);
          sc.startScan()
            .addOnSuccessListener(new com.google.android.gms.tasks.OnSuccessListener<com.google.mlkit.vision.barcode.common.Barcode>() { public void onSuccess(com.google.mlkit.vision.barcode.common.Barcode b) { jsCall("window.__vcQr&&window.__vcQr(" + JSONObject.quote(String.valueOf(b.getRawValue())) + ")"); } })
            .addOnCanceledListener(new com.google.android.gms.tasks.OnCanceledListener() { public void onCanceled() { jsCall("window.__vcQr&&window.__vcQr('')"); } })
            .addOnFailureListener(new com.google.android.gms.tasks.OnFailureListener() { public void onFailure(Exception e) { jsCall("window.__vcQr&&window.__vcQr('ERR')"); } });
        } catch (Throwable e) { jsCall("window.__vcQr&&window.__vcQr('ERR')"); }
      } });
    }
    @JavascriptInterface public void pickContact() {
      runOnUiThread(new Runnable() { public void run() {
        try {
          Intent i = new Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI);
          contactLauncher.launch(i);
        } catch (Exception e) { jsCall("window.__vcContact&&window.__vcContact('','')"); }
      } });
    }
    //PLAY-CUT-START (Play Store: no call log permission)
    @JavascriptInterface public void recentCalls() {
      runOnUiThread(new Runnable() { public void run() {
        if (checkSelfPermission(Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED) { new Thread(new Runnable() { public void run() { sendCalls(); } }).start(); }
        else { requestPermissions(new String[]{Manifest.permission.READ_CALL_LOG}, 71); }
      } });
    }
    //PLAY-CUT-END
    // ---- admin: make a card from a phone contact / call log / shared text (WhatsApp) ----
    @JavascriptInterface public int cardSrcV() { return 1; }
    @JavascriptInterface public void pickContactFull() {
      runOnUiThread(new Runnable() { public void run() {
        if (checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) launchFullPick();
        else askContacts(74);
      } });
    }
    @JavascriptInterface public String takeShare() { String s = pendingShare; pendingShare = null; return s == null ? "" : s; }
    @JavascriptInterface public void setShareTarget(final boolean on) {
      try {
        getPackageManager().setComponentEnabledSetting(new android.content.ComponentName(getPackageName(), getPackageName() + ".ShareToCard"),
          on ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
      } catch (Exception e) {}
    }
    @JavascriptInterface public String clipText() {
      try {
        android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm == null || !cm.hasPrimaryClip() || cm.getPrimaryClip() == null || cm.getPrimaryClip().getItemCount() == 0) return "";
        CharSequence t = cm.getPrimaryClip().getItemAt(0).coerceToText(MainActivity.this);
        String s = t == null ? "" : t.toString();
        return s.length() > 4000 ? s.substring(0, 4000) : s;
      } catch (Exception e) { return ""; }
    }
    //PLAY-CUT-START (Play Store: updates only through Play)
    @JavascriptInterface public void downloadUpdate(final String url) {
      new Thread(new Runnable() { public void run() {
        try {
          java.io.File f = new java.io.File(getCacheDir(), "update.apk");
          String cur = url; java.net.HttpURLConnection c = null;
          for (int k = 0; k < 6; k++) {
            c = (java.net.HttpURLConnection) new java.net.URL(cur).openConnection();
            c.setInstanceFollowRedirects(false); c.setConnectTimeout(20000); c.setReadTimeout(30000);
            int rc = c.getResponseCode();
            if (rc >= 300 && rc < 400) { cur = new java.net.URL(new java.net.URL(cur), c.getHeaderField("Location")).toString(); c.disconnect(); continue; }
            break;
          }
          long total = c.getContentLengthLong(), got = 0; int last = -1;
          java.io.InputStream in = c.getInputStream(); java.io.FileOutputStream o = new java.io.FileOutputStream(f);
          byte[] b = new byte[65536]; int n;
          while ((n = in.read(b)) > 0) { o.write(b, 0, n); got += n;
            if (total > 0) { int p = (int) (got * 100 / total); if (p != last && p < 100) { last = p; jsCall("window.__lcUpd&&window.__lcUpd(" + p + ")"); } } }
          o.close(); in.close(); c.disconnect();
          if (got < 100000) throw new Exception("short");
          jsCall("window.__lcUpd&&window.__lcUpd(100)");
          runOnUiThread(new Runnable() { public void run() { installApk(); } });
        } catch (Exception e) { jsCall("window.__lcUpd&&window.__lcUpd(-1)"); }
      } }).start();
    }
    @JavascriptInterface public void installUpdate() { runOnUiThread(new Runnable() { public void run() { installApk(); } }); }
    //PLAY-CUT-END
    @JavascriptInterface public boolean isPlay() { return PLAY; }
    @JavascriptInterface public void pushSetup(final String key, final String since) {
      try {
        long sn = 0; try { sn = Long.parseLong(since); } catch (Exception e) {}
        PushWorker.setup(getApplicationContext(), key, sn);
        PushWorker.runNow(getApplicationContext());
        // Firebase (instant notifications when the app is closed). Only in builds that include LcFcm.
        try { Class.forName(MainActivity.class.getName().replace("MainActivity", "LcFcm")).getMethod("start", android.content.Context.class).invoke(null, getApplicationContext()); } catch (Throwable fe) {}
        if (android.os.Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
          runOnUiThread(new Runnable() { public void run() { requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 7711); } });
        }
      } catch (Throwable e) {}
    }
    @JavascriptInterface public String pushKey() { try { return PushWorker.prefs(getApplicationContext()).getString("key", ""); } catch (Throwable e) { return ""; } }
    @JavascriptInterface public void pushOff() { try { PushWorker.off(getApplicationContext()); } catch (Throwable e) {} }
    @JavascriptInterface public boolean pushAllowed() {
      try { return androidx.core.app.NotificationManagerCompat.from(getApplicationContext()).areNotificationsEnabled(); } catch (Throwable e) { return true; }
    }
    @JavascriptInterface public void pushSettings() {
      try { Intent i = new Intent("android.settings.APP_NOTIFICATION_SETTINGS"); i.putExtra("android.provider.extra.APP_PACKAGE", getPackageName()); i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(i); } catch (Throwable e) {}
    }
    // 26 Dec 2026 (John: "Or screenshots disable karne h"): no screenshots / screen recording while the QR page is open.
    // The page turns it on when the QR shows and off when it closes; everything else in the app stays normal.
    @JavascriptInterface public void secure(final boolean on) {
      runOnUiThread(new Runnable() { public void run() {
        try { if (on) getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE); else getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE); } catch (Throwable e) {}
      } });
    }
    // 28 Dec 2026: home-screen QR widget (LcWidget). The page sends the QR picture + name; no class reference so other builds still compile.
    @JavascriptInterface public boolean setWidget(String b64, String name, String url) {
      try {
        byte[] d = Base64.decode(b64, Base64.DEFAULT);
        if (d.length < 100 || d.length > 3000000) return false;
        java.io.File f = new java.io.File(getFilesDir(), "lc_widget_qr.png");
        java.io.FileOutputStream o = new java.io.FileOutputStream(f); o.write(d); o.close();
        getSharedPreferences("lc_widget", 0).edit().putString("name", name == null ? "" : (name.length() > 40 ? name.substring(0, 40) : name)).putString("url", url == null ? "" : url).apply();
        android.content.ComponentName cn = new android.content.ComponentName(MainActivity.this, getPackageName() + ".LcWidget");
        int[] ids = android.appwidget.AppWidgetManager.getInstance(MainActivity.this).getAppWidgetIds(cn);
        Intent u = new Intent(android.appwidget.AppWidgetManager.ACTION_APPWIDGET_UPDATE);
        u.setComponent(cn); u.putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_IDS, ids);
        sendBroadcast(u);
        return true;
      } catch (Exception e) { return false; }
    }
    @JavascriptInterface public int widgetCount() {
      try { return android.appwidget.AppWidgetManager.getInstance(MainActivity.this).getAppWidgetIds(new android.content.ComponentName(MainActivity.this, getPackageName() + ".LcWidget")).length; } catch (Exception e) { return -1; }
    }
    @JavascriptInterface public boolean pinWidget() {
      try {
        if (android.os.Build.VERSION.SDK_INT < 26) return false;
        android.appwidget.AppWidgetManager m = getSystemService(android.appwidget.AppWidgetManager.class);
        if (m == null || !m.isRequestPinAppWidgetSupported()) return false;
        return m.requestPinAppWidget(new android.content.ComponentName(MainActivity.this, getPackageName() + ".LcWidget"), null, null);
      } catch (Exception e) { return false; }
    }
    @JavascriptInterface public int versionCode() {
      try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionCode; } catch (Exception e) { return 0; }
    }
    // LiveCard CRM: call from the CRM, then a follow-up popup when the call ends
    @JavascriptInterface public void crmCall(final String json) { runOnUiThread(new Runnable() { public void run() { crmStart(json); } }); }
    @JavascriptInterface public String takeCallEnd() { return crmTake(); }
    @JavascriptInterface public String takeCallResults() { try { return CallPop.take(getApplicationContext()); } catch (Throwable e) { return "[]"; } }
    @JavascriptInterface public String callPopState() { return "{\"phone\":" + CallPop.phoneOk(MainActivity.this) + ",\"overlay\":" + CallPop.overlayOk(MainActivity.this) + "}"; }
    @JavascriptInterface public void addContact(final String json) {
      runOnUiThread(new Runnable() { public void run() {
        try {
          JSONObject o = new JSONObject(json);
          Intent i = new Intent(ContactsContract.Intents.Insert.ACTION);
          i.setType(ContactsContract.RawContacts.CONTENT_TYPE);
          i.putExtra(ContactsContract.Intents.Insert.NAME, o.optString("name"));
          if (o.optString("phone").length() > 0) { i.putExtra(ContactsContract.Intents.Insert.PHONE, o.optString("phone")); i.putExtra(ContactsContract.Intents.Insert.PHONE_TYPE, ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE); }
          if (o.optString("wa").length() > 0) { i.putExtra(ContactsContract.Intents.Insert.SECONDARY_PHONE, o.optString("wa")); i.putExtra(ContactsContract.Intents.Insert.SECONDARY_PHONE_TYPE, ContactsContract.CommonDataKinds.Phone.TYPE_WORK); }
          if (o.optString("email").length() > 0) i.putExtra(ContactsContract.Intents.Insert.EMAIL, o.optString("email"));
          if (o.optString("org").length() > 0) i.putExtra(ContactsContract.Intents.Insert.COMPANY, o.optString("org"));
          if (o.optString("title").length() > 0) i.putExtra(ContactsContract.Intents.Insert.JOB_TITLE, o.optString("title"));
          if (o.optString("addr").length() > 0) i.putExtra(ContactsContract.Intents.Insert.POSTAL, o.optString("addr"));
          if (o.optString("web").length() > 0) {
            java.util.ArrayList<ContentValues> data = new java.util.ArrayList<ContentValues>();
            ContentValues w = new ContentValues();
            w.put(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Website.CONTENT_ITEM_TYPE);
            w.put(ContactsContract.CommonDataKinds.Website.URL, o.optString("web"));
            w.put(ContactsContract.CommonDataKinds.Website.TYPE, ContactsContract.CommonDataKinds.Website.TYPE_WORK);
            data.add(w);
            i.putParcelableArrayListExtra(ContactsContract.Intents.Insert.DATA, data);
          }
          i.putExtra("finishActivityOnSaveCompleted", true);
          startActivity(i);
        } catch (Exception e) {}
      } });
    }
    @JavascriptInterface public void allContacts() {
      runOnUiThread(new Runnable() { public void run() {
        if (checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) { sendContacts(); }
        else { askContacts(73); }
      } });
    }
    @JavascriptInterface public void addEvents(final String json) {
      runOnUiThread(new Runnable() { public void run() {
        pendingEvents = json;
        if (checkSelfPermission(Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED && checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED) { insertEvents(); }
        else { requestPermissions(new String[]{Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR}, 72); }
      } });
    }
  }
  // Before asking for the contacts permission: say plainly what is read and where it goes (Play user data policy)
  private void askContacts(final int code) {
    if (!PLAY) { requestPermissions(new String[]{Manifest.permission.READ_CONTACTS}, code); return; }
    try {
      new android.app.AlertDialog.Builder(this)
        .setTitle("फ़ोन कॉन्टैक्ट्स की अनुमति")
        .setMessage("LiveCard आपके फ़ोन के कॉन्टैक्ट्स (नाम, नंबर, कंपनी, पता) पढ़ेगा ताकि आप उनमें से चुनकर Mini CRM / कार्ड में जोड़ सकें।\n\nसिर्फ़ वही कॉन्टैक्ट्स आपके LiveCard खाते में सेव होंगे जिन्हें आप खुद चुनेंगे। बाकी कॉन्टैक्ट्स फ़ोन से बाहर नहीं जाते और हम कोई कॉन्टैक्ट बेचते या शेयर नहीं करते।\n\nLiveCard reads your phone contacts only so you can pick the ones to add. Only the contacts you choose are saved to your LiveCard account.")
        .setPositiveButton("अनुमति दें", new android.content.DialogInterface.OnClickListener() { public void onClick(android.content.DialogInterface d, int w) { requestPermissions(new String[]{Manifest.permission.READ_CONTACTS}, code); } })
        .setNegativeButton("नहीं", new android.content.DialogInterface.OnClickListener() { public void onClick(android.content.DialogInterface d, int w) { contactsDenied(code); } })
        .setOnCancelListener(new android.content.DialogInterface.OnCancelListener() { public void onCancel(android.content.DialogInterface d) { contactsDenied(code); } })
        .show();
    } catch (Exception e) { requestPermissions(new String[]{Manifest.permission.READ_CONTACTS}, code); }
  }
  private void contactsDenied(int code) {
    if (code == 73) jsCall("window.__vcAllContacts&&window.__vcAllContacts('denied')");
    else if (code == 74) launchFullPick();
  }
  /*PLAY-ONLY
  // Play Store build: force update through Google Play (no app use on an old version)
  private com.google.android.play.core.appupdate.AppUpdateManager updMgr;
  private ActivityResultLauncher<androidx.activity.result.IntentSenderRequest> updLauncher;
  private void playUpdateInit() {
    try {
      updMgr = com.google.android.play.core.appupdate.AppUpdateManagerFactory.create(this);
      updLauncher = registerForActivityResult(new ActivityResultContracts.StartIntentSenderForResult(), r -> {
        if (r.getResultCode() != RESULT_OK) finishAffinity();
      });
    } catch (Throwable e) { updMgr = null; }
  }
  private void playUpdateCheck() {
    if (updMgr == null) return;
    try {
      updMgr.getAppUpdateInfo().addOnSuccessListener(info -> {
        try {
          int a = info.updateAvailability();
          boolean go = a == com.google.android.play.core.install.model.UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
            || (a == com.google.android.play.core.install.model.UpdateAvailability.UPDATE_AVAILABLE && info.isUpdateTypeAllowed(com.google.android.play.core.install.model.AppUpdateType.IMMEDIATE));
          if (go) updMgr.startUpdateFlowForResult(info, updLauncher, com.google.android.play.core.appupdate.AppUpdateOptions.newBuilder(com.google.android.play.core.install.model.AppUpdateType.IMMEDIATE).build());
        } catch (Throwable e) {}
      });
    } catch (Throwable e) {}
  }
  @Override public void onResume() { super.onResume(); playUpdateCheck(); crmResume(); }
  PLAY-ONLY*/
  private String pendingShare = null;
  private boolean fullPick = false;
  private void launchFullPick() {
    try {
      fullPick = true;
      contactLauncher.launch(new Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI));
    } catch (Exception e) { fullPick = false; jsCall("window.__vcContactFull&&window.__vcContactFull('')"); }
  }
  private static String nz(String s) { return s == null ? "" : s.trim(); }
  // name, number and (with the contacts permission) company, title, email, address, website of one picked contact
  private void sendFullContact(Uri row) {
    JSONObject o = new JSONObject();
    try {
      long cid = -1;
      Cursor c = getContentResolver().query(row, new String[]{ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER, ContactsContract.CommonDataKinds.Phone.CONTACT_ID}, null, null, null);
      if (c != null) {
        if (c.moveToFirst()) { o.put("name", nz(c.getString(0))); o.put("tel", nz(c.getString(1))); cid = c.getLong(2); }
        c.close();
      }
      if (cid >= 0 && checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
        Cursor d = getContentResolver().query(ContactsContract.Data.CONTENT_URI,
          new String[]{ContactsContract.Data.MIMETYPE, ContactsContract.Data.DATA1, ContactsContract.Data.DATA4, ContactsContract.Data.DATA7, ContactsContract.Data.DATA8, ContactsContract.Data.DATA9},
          ContactsContract.Data.CONTACT_ID + "=?", new String[]{String.valueOf(cid)}, null);
        JSONArray tels = new JSONArray();
        if (d != null) {
          while (d.moveToNext()) {
            String mt = d.getString(0), v = nz(d.getString(1));
            if (ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE.equals(mt)) { if (!v.isEmpty()) tels.put(v); }
            else if (ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE.equals(mt)) { if (!o.has("email") && !v.isEmpty()) o.put("email", v); }
            else if (ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE.equals(mt)) { if (!o.has("org") && !v.isEmpty()) o.put("org", v); String ti = nz(d.getString(2)); if (!o.has("title") && !ti.isEmpty()) o.put("title", ti); }
            else if (ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE.equals(mt)) { if (!o.has("addr") && !v.isEmpty()) { o.put("addr", v); o.put("city", nz(d.getString(3))); o.put("state", nz(d.getString(4))); o.put("pin", nz(d.getString(5))); } }
            else if (ContactsContract.CommonDataKinds.Website.CONTENT_ITEM_TYPE.equals(mt)) { if (!o.has("web") && !v.isEmpty()) o.put("web", v); }
          }
          d.close();
        }
        o.put("tels", tels);
      }
    } catch (Exception e) {}
    jsCall("window.__vcContactFull&&window.__vcContactFull(" + JSONObject.quote(o.toString()) + ")");
  }
  // text / vCard shared into LiveCard (e.g. from WhatsApp) – kept until the web app asks for it
  private void readShare(final Intent i) {
    if (i == null || !Intent.ACTION_SEND.equals(i.getAction())) return;
    new Thread(new Runnable() { public void run() {
      try {
        JSONObject o = new JSONObject();
        CharSequence t = i.getCharSequenceExtra(Intent.EXTRA_TEXT);
        String tx = t == null ? "" : t.toString();
        if (tx.length() > 20000) tx = tx.substring(0, 20000);
        o.put("text", tx);
        o.put("subject", nz(i.getStringExtra(Intent.EXTRA_SUBJECT)));
        String ty = nz(i.getType());
        o.put("type", ty);
        Uri u = null; try { u = i.getParcelableExtra(Intent.EXTRA_STREAM); } catch (Exception e) {}
        if (u != null) {
          String mt = ty; try { String r = getContentResolver().getType(u); if (r != null) mt = r; } catch (Exception e) {}
          if (mt.startsWith("text/")) {
            java.io.InputStream in = getContentResolver().openInputStream(u);
            if (in != null) {
              java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream(); byte[] buf = new byte[8192]; int n;
              while ((n = in.read(buf)) > 0 && bo.size() < 65536) bo.write(buf, 0, n);
              in.close();
              o.put("file", bo.toString("UTF-8"));
            }
          }
        }
        pendingShare = o.toString();
        jsCall("window.__vcShare&&window.__vcShare()");
      } catch (Exception e) {}
    } }).start();
  }
  private String pendingEvents = null;
  private ActivityResultLauncher<Intent> contactLauncher;
  private void jsCall(final String js) {
    runOnUiThread(new Runnable() { public void run() {
      try { getBridge().getWebView().evaluateJavascript(js, null); } catch (Exception e) {}
    } });
  }

  // company / city for each phone number, from the phone's contacts
  private java.util.HashMap<String, String[]> contactInfo() {
    java.util.HashMap<Long, String[]> byId = new java.util.HashMap<Long, String[]>();
    java.util.HashMap<String, String[]> byNum = new java.util.HashMap<String, String[]>();
    try {
      Cursor d = getContentResolver().query(ContactsContract.Data.CONTENT_URI,
        new String[]{ContactsContract.Data.CONTACT_ID, ContactsContract.Data.MIMETYPE, ContactsContract.Data.DATA1, ContactsContract.Data.DATA4, ContactsContract.Data.DATA7},
        ContactsContract.Data.MIMETYPE + "=? OR " + ContactsContract.Data.MIMETYPE + "=?",
        new String[]{ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE, ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE}, null);
      if (d != null) {
        while (d.moveToNext()) {
          long id = d.getLong(0); String mt = d.getString(1);
          String[] v = byId.get(id); if (v == null) { v = new String[]{"", ""}; byId.put(id, v); }
          if (ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE.equals(mt)) { String co = d.getString(2); if (co != null && v[0].isEmpty()) v[0] = co.trim(); }
          else { String city = d.getString(4); if (city == null || city.trim().isEmpty()) city = d.getString(2); if (city != null && v[1].isEmpty()) { city = city.trim().replace('\n', ' '); if (city.length() > 60) city = city.substring(0, 60); v[1] = city; } }
        }
        d.close();
      }
      if (byId.isEmpty()) return byNum;
      Cursor c = getContentResolver().query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
        new String[]{ContactsContract.CommonDataKinds.Phone.CONTACT_ID, ContactsContract.CommonDataKinds.Phone.NUMBER}, null, null, null);
      if (c != null) {
        while (c.moveToNext()) {
          String[] v = byId.get(c.getLong(0)); if (v == null) continue;
          String num = c.getString(1) == null ? "" : c.getString(1).replaceAll("[^0-9]", "");
          if (num.length() > 10) num = num.substring(num.length() - 10);
          if (num.length() == 10) byNum.put(num, v);
        }
        c.close();
      }
    } catch (Exception e) {}
    return byNum;
  }
  //PLAY-CUT-START
  private void sendCalls() {
    JSONArray out = new JSONArray();
    java.util.HashMap<String, String[]> info = null;
    try { if (checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) info = contactInfo(); } catch (Exception e) {}
    try {
      Cursor c = getContentResolver().query(CallLog.Calls.CONTENT_URI,
        new String[]{CallLog.Calls.NUMBER, CallLog.Calls.CACHED_NAME, CallLog.Calls.TYPE, CallLog.Calls.DATE, CallLog.Calls.DURATION},
        null, null, CallLog.Calls.DATE + " DESC");
      java.util.HashSet<String> seen = new java.util.HashSet<String>();
      if (c != null) {
        while (c.moveToNext() && out.length() < 1500) {
          String num = c.getString(0) == null ? "" : c.getString(0).replaceAll("[^0-9]", "");
          if (num.length() > 10) num = num.substring(num.length() - 10);
          if (num.length() < 3) continue;
          JSONObject o = new JSONObject();
          o.put("n", num); o.put("name", c.getString(1) == null ? "" : c.getString(1));
          o.put("t", c.getInt(2)); o.put("d", c.getLong(3)); o.put("s", c.getInt(4));
          if (info != null) { String[] iv = info.get(num); if (iv != null) { o.put("c", iv[0]); o.put("ci", iv[1]); } }
          out.put(o);
        }
        c.close();
      }
    } catch (Exception e) {}
    jsCall("window.__vcCalls&&window.__vcCalls(" + JSONObject.quote(out.toString()) + ")");
  }
  private void installApk() {
    try {
      java.io.File f = new java.io.File(getCacheDir(), "update.apk");
      if (!f.exists()) { jsCall("window.__lcUpd&&window.__lcUpd(-1)"); return; }
      if (android.os.Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
        jsCall("window.__lcUpd&&window.__lcUpd(-2)");
        startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
        return;
      }
      Uri u = androidx.core.content.FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", f);
      Intent i = new Intent(Intent.ACTION_VIEW);
      i.setDataAndType(u, "application/vnd.android.package-archive");
      i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
      startActivity(i);
    } catch (Exception e) { jsCall("window.__lcUpd&&window.__lcUpd(-1)"); }
  }
  //PLAY-CUT-END
  private void sendContacts() {
    new Thread(new Runnable() { public void run() {
      JSONArray out = new JSONArray();
      java.util.HashMap<String, String[]> info = contactInfo();
      try {
        Cursor c = getContentResolver().query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
          new String[]{ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER},
          null, null, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " COLLATE NOCASE ASC");
        java.util.HashSet<String> seen = new java.util.HashSet<String>();
        if (c != null) {
          while (c.moveToNext() && out.length() < 5000) {
            String num = c.getString(1) == null ? "" : c.getString(1).replaceAll("[^0-9]", "");
            if (num.length() > 10) num = num.substring(num.length() - 10);
            if (num.length() != 10 || seen.contains(num)) continue;
            seen.add(num);
            JSONObject o = new JSONObject();
            o.put("n", num); o.put("name", c.getString(0) == null ? "" : c.getString(0));
            String[] iv = info.get(num); if (iv != null) { o.put("c", iv[0]); o.put("ci", iv[1]); }
            out.put(o);
          }
          c.close();
        }
      } catch (Exception e) {}
      jsCall("window.__vcAllContacts&&window.__vcAllContacts(" + JSONObject.quote(out.toString()) + ")");
    } }).start();
  }
  private long writableCalendar() {
    try {
      Cursor c = getContentResolver().query(CalendarContract.Calendars.CONTENT_URI,
        new String[]{CalendarContract.Calendars._ID},
        CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL + ">=500 AND " + CalendarContract.Calendars.VISIBLE + "=1",
        null, CalendarContract.Calendars.IS_PRIMARY + " DESC");
      if (c != null) { long id = -1; if (c.moveToFirst()) id = c.getLong(0); c.close(); return id; }
    } catch (Exception e) {}
    return -1;
  }
  private void insertEvents() {
    int n = 0;
    String js = pendingEvents; pendingEvents = null;
    try {
      JSONArray a = new JSONArray(js);
      long cal = writableCalendar();
      if (cal < 0) {
        // no calendar account: open the calendar's own add-event screen for the first item
        JSONObject o = a.getJSONObject(0);
        Intent i = new Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
          .putExtra(CalendarContract.Events.TITLE, o.optString("t"))
          .putExtra(CalendarContract.Events.EVENT_LOCATION, o.optString("p"))
          .putExtra(CalendarContract.Events.DESCRIPTION, o.optString("note"))
          .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, o.optLong("s"))
          .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, o.optLong("e"))
          .putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, o.optBoolean("allDay"));
        startActivity(i);
        jsCall("window.__vcCal&&window.__vcCal(1)");
        return;
      }
      for (int k = 0; k < a.length(); k++) {
        JSONObject o = a.getJSONObject(k);
        ContentValues v = new ContentValues();
        v.put(CalendarContract.Events.CALENDAR_ID, cal);
        v.put(CalendarContract.Events.TITLE, o.optString("t"));
        v.put(CalendarContract.Events.EVENT_LOCATION, o.optString("p"));
        v.put(CalendarContract.Events.DESCRIPTION, o.optString("note"));
        v.put(CalendarContract.Events.DTSTART, o.optLong("s"));
        v.put(CalendarContract.Events.DTEND, o.optLong("e"));
        boolean all = o.optBoolean("allDay");
        v.put(CalendarContract.Events.ALL_DAY, all ? 1 : 0);
        v.put(CalendarContract.Events.EVENT_TIMEZONE, all ? "UTC" : java.util.TimeZone.getDefault().getID());
        v.put(CalendarContract.Events.HAS_ALARM, 1);
        Uri u = getContentResolver().insert(CalendarContract.Events.CONTENT_URI, v);
        if (u == null) continue;
        long eid = Long.parseLong(u.getLastPathSegment());
        JSONArray rm = o.optJSONArray("rem");
        if (rm != null) for (int r = 0; r < rm.length(); r++) {
          ContentValues rv = new ContentValues();
          rv.put(CalendarContract.Reminders.EVENT_ID, eid);
          rv.put(CalendarContract.Reminders.MINUTES, rm.getInt(r));
          rv.put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT);
          getContentResolver().insert(CalendarContract.Reminders.CONTENT_URI, rv);
        }
        n++;
      }
    } catch (Exception e) {}
    jsCall("window.__vcCal&&window.__vcCal(" + n + ")");
  }
  private boolean crmDialAfter = false;
  private void crmStart(String json) {
    try {
      JSONObject j = new JSONObject(json);
      j.put("ph", "dial"); j.put("t", System.currentTimeMillis());
      CallPop.setPending(this, j);
    } catch (Throwable e) { return; }
    CallPop.listen(this);
    final android.content.SharedPreferences p = CallPop.prefs(this);
    if (!CallPop.phoneOk(this) && !p.getBoolean("askPhone", false)) {
      new android.app.AlertDialog.Builder(this).setTitle("कॉल के बाद फ़ॉलो-अप")
        .setMessage("CRM से कॉल करने पर, कॉल कटते ही LiveCard एक छोटा पॉपअप दिखाएगा जिसमें आप फ़ॉलो-अप भर सकेंगे, ताकि कोई एंट्री न छूटे।\n\nइसके लिए अगली स्क्रीन पर \"फ़ोन\" की इजाज़त दें। इससे सिर्फ़ यह पता चलता है कि कॉल कब कटी। हम आपकी कॉल न सुनते हैं, न रिकॉर्ड करते हैं।")
        .setPositiveButton("ठीक है", (d, w) -> { p.edit().putBoolean("askPhone", true).apply(); requestPermissions(new String[]{Manifest.permission.READ_PHONE_STATE}, 75); })
        .setNegativeButton("अभी नहीं", (d, w) -> { p.edit().putBoolean("askPhone", true).apply(); crmOverlayStep(); })
        .setCancelable(false).show();
      return;
    }
    crmOverlayStep();
  }
  private void crmOverlayStep() {
    final android.content.SharedPreferences p = CallPop.prefs(this);
    if (CallPop.phoneOk(this) && !CallPop.overlayOk(this) && !p.getBoolean("askOverlay", false)) {
      new android.app.AlertDialog.Builder(this).setTitle("पॉपअप दिखाने की इजाज़त")
        .setMessage("कॉल कटने के बाद फ़ॉलो-अप का पॉपअप फ़ोन की स्क्रीन पर दिखे, इसके लिए अगली स्क्रीन पर LiveCard के लिए \"दूसरे ऐप के ऊपर दिखाएँ\" (Display over other apps) चालू करें, फिर वापस आएँ।")
        .setPositiveButton("ठीक है", (d, w) -> {
          p.edit().putBoolean("askOverlay", true).apply(); crmDialAfter = true;
          try { startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))); } catch (Throwable e) { crmDialAfter = false; crmDial(); }
        })
        .setNegativeButton("अभी नहीं", (d, w) -> { p.edit().putBoolean("askOverlay", true).apply(); crmDial(); })
        .setCancelable(false).show();
      return;
    }
    crmDial();
  }
  private void crmDial() {
    try {
      JSONObject j = CallPop.pending(this); if (j == null) return;
      j.put("ph", "dial"); j.put("t", System.currentTimeMillis()); CallPop.setPending(this, j);
      String m = j.optString("mobile", "").replaceAll("[^0-9+]", "");
      if (m.length() == 10) m = "+91" + m;
      Intent i = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(m)));
      startActivity(i);
    } catch (Throwable e) {}
  }
  /** The ended call for the CRM page to open its own follow-up sheet (no popup permission, or "open in app"). */
  private String crmTake() {
    try {
      JSONObject j = CallPop.pending(this); if (j == null) return "";
      String ph = j.optString("ph", "");
      boolean noWatch = !CallPop.phoneOk(this) || CallPop.cb == null;
      boolean ready = "app".equals(ph) || ("ended".equals(ph) && CallPop.shown == null)
        || ("dial".equals(ph) && noWatch && System.currentTimeMillis() - j.optLong("t", 0) > 8000);
      if (!ready) return "";
      CallPop.setPending(this, null);
      j.remove("tok"); j.remove("key");
      return j.toString();
    } catch (Throwable e) { return ""; }
  }
  // 21 Dec 2026: tells the page how long the app was away (WhatsApp / share sheet), so the share gate counts the share
  private long lcPausedAt = 0;
  @Override public void onPause() { super.onPause(); lcPausedAt = System.currentTimeMillis(); }
  private void crmResume() {
    try {
      if (lcPausedAt > 0) { long ms = System.currentTimeMillis() - lcPausedAt; lcPausedAt = 0; jsCall("window.__lcResume&&window.__lcResume(" + ms + ")"); }
    } catch (Throwable e) {}
    try {
      if (crmDialAfter) { crmDialAfter = false; crmDial(); return; }
      if (CallPop.pending(this) != null) jsCall("window.__vcCallEnd&&window.__vcCallEnd()");
    } catch (Throwable e) {}
  }
  @Override public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
    super.onRequestPermissionsResult(code, perms, res);
    boolean ok = res.length > 0;
    for (int r : res) if (r != PackageManager.PERMISSION_GRANTED) ok = false;
    //PLAY-CUT-START
    if (code == 71) { if (ok) new Thread(new Runnable() { public void run() { sendCalls(); } }).start(); else jsCall("window.__vcCalls&&window.__vcCalls('denied')"); }
    //PLAY-CUT-END
    if (code == 74) { launchFullPick(); }
    if (code == 75) { CallPop.listen(this); crmOverlayStep(); }
    if (code == 73) { if (ok) sendContacts(); else jsCall("window.__vcAllContacts&&window.__vcAllContacts('denied')"); }
    if (code == 72) { if (ok) insertEvents(); else { pendingEvents = null; jsCall("window.__vcCal&&window.__vcCal(-1)"); } }
  }
  private void placeholderEnd() {
  }
  private void openLink(Intent i, long delay) {
    if (i == null) return;
    final Uri d = i.getData();
    if (d == null || !"livecard.in".equals(d.getHost())) return;
    final String url = d.toString();
    new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
      public void run() {
        try { if (getBridge() != null) getBridge().getWebView().loadUrl(url); } catch (Exception e) {}
      }
    }, delay);
  }
  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    contactLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
      try {
        Intent d = result.getData();
        boolean full = fullPick; fullPick = false;
        if (result.getResultCode() != RESULT_OK || d == null || d.getData() == null) { if (full) jsCall("window.__vcContactFull&&window.__vcContactFull('')"); return; }
        if (full) { final Uri row = d.getData(); new Thread(new Runnable() { public void run() { sendFullContact(row); } }).start(); return; }
        Cursor c = getContentResolver().query(d.getData(), new String[]{ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER}, null, null, null);
        if (c != null && c.moveToFirst()) {
          String nm = c.getString(0) == null ? "" : c.getString(0), no = c.getString(1) == null ? "" : c.getString(1);
          c.close();
          jsCall("window.__vcContact&&window.__vcContact(" + JSONObject.quote(nm) + "," + JSONObject.quote(no) + ")");
        }
      } catch (Exception e) {}
    });
    try { getBridge().getWebView().addJavascriptInterface(new VcBridge(), "ViNative"); } catch (Exception e) {}
    try { CallPop.listen(this); } catch (Throwable e) {}
    /*PLAY-ONLY
    playUpdateInit();
    PLAY-ONLY*/
    // cache kept between launches (files are versioned) to save data
    openLink(getIntent(), 1800);
    readShare(getIntent());
    getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
      @Override public void handleOnBackPressed() {
        try {
          WebView w = getBridge().getWebView();
          String u = w.getUrl();
          if (w.canGoBack()) { w.goBack(); return; }
          if (u != null && u.startsWith("http") && !u.matches("https://livecard\\.in/studio/?(\\?.*)?(#.*)?")) { w.loadUrl("https://livecard.in/studio/"); return; }
        } catch (Exception e) {}
        setEnabled(false);
        getOnBackPressedDispatcher().onBackPressed();
      }
    });
  }
  //PLAY-CUT-START (Play build has its own onResume above)
  @Override public void onResume() { super.onResume(); crmResume(); }
  //PLAY-CUT-END
  @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); openLink(i, 50); readShare(i); }
}
