"""LiveCard Admin app: turns this repo's customer app into the separate admin APK.

Usage (run by .github/workflows/admin.yml):
  python3 tools/admin_patch.py pre    # before `npx cap add android`
  python3 tools/admin_patch.py post   # after `npx cap add android`

Admin app = package com.spywell.livecard.admin, name "LiveCard Admin", opens
https://livecard.in/studio/admin/ (the admin panel). It shares the native code of
the customer app (ci/MainActivity.java) and adds isAdminApp() to the JS bridge,
so the website knows it runs inside the admin app (own force update, password
login, admin-only check). The admin data itself is protected on the server
(every admin RPC checks studio_roles), not by this app.
It claims no livecard.in links, so customer links keep opening in LiveCard.
"""
import json
import os
import re
import shutil
import sys

PKG = "com.spywell.livecard.admin"
NAME = "LiveCard Admin"
HOME = "https://livecard.in/studio/admin/"


def pre():
    c = json.load(open("capacitor.config.json"))
    c["appId"] = PKG
    c["appName"] = NAME
    json.dump(c, open("capacitor.config.json", "w"), indent=2)
    h = open("www/index.html", encoding="utf8").read()
    assert "var URL='https://livecard.in/studio/';" in h, "start URL not found"
    h = h.replace("var URL='https://livecard.in/studio/';", "var URL='" + HOME + "';")
    h = h.replace("<title>LiveCard</title>", "<title>" + NAME + "</title>")
    h = h.replace("संस्करण __VER__", "LiveCard Admin · संस्करण __VER__")
    open("www/index.html", "w", encoding="utf8").write(h)
    shutil.copy("ci/admin/icon.png", "assets/icon.png")
    shutil.copy("ci/admin/icon.png", "www/icon.png")
    print("pre done")


def java(src):
    s = open(src, encoding="utf8").read()
    s = s.replace("package com.spywell.vicard;", "package " + PKG + ";", 1)
    return s


def post():
    jd = "android/app/src/main/java/" + PKG.replace(".", "/")
    assert os.path.isdir(jd), "android project for the admin package not found: " + jd
    m = java("ci/MainActivity.java")
    flag = "@JavascriptInterface public boolean isPlay() { return PLAY; }"
    assert flag in m, "isPlay() not found"
    m = m.replace(flag, flag + "\n    @JavascriptInterface public boolean isAdminApp() { return true; }", 1)
    back_re = 'u.matches("https://livecard\\\\.in/studio/?(\\\\?.*)?(#.*)?")) { w.loadUrl("https://livecard.in/studio/"); return; }'
    assert back_re in m, "back handler not found"
    m = m.replace(back_re, 'u.matches("https://livecard\\\\.in/studio/admin/?(\\\\?.*)?(#.*)?")) { w.loadUrl("' + HOME + '"); return; }', 1)
    open(jd + "/MainActivity.java", "w", encoding="utf8").write(m)
    open(jd + "/PushWorker.java", "w", encoding="utf8").write(java("ci/PushWorker.java"))
    open(jd + "/CallPop.java", "w", encoding="utf8").write(java("ci/CallPop.java"))  # CRM call follow-up popup (used by MainActivity)
    # 23 Dec 2026: Firebase (instant admin notifications when the app is closed), same as the user app.
    # Settings come from LiveCard's server (lc_fcm_app_cfg; the admin package may use the user app's Firebase entry).
    open(jd + "/LcFcm.java", "w", encoding="utf8").write(java("ci/LcFcm.java"))
    open(jd + "/LcMsgService.java", "w", encoding="utf8").write(java("ci/LcMsgService.java"))
    shutil.copytree("ci/res", "android/app/src/main/res", dirs_exist_ok=True)

    p = "android/app/src/main/AndroidManifest.xml"
    s = open(p, encoding="utf8").read()
    pm = ('<uses-permission android:name="android.permission.NFC"/><uses-feature android:name="android.hardware.nfc" android:required="false"/>'
          '<uses-permission android:name="android.permission.CAMERA"/><uses-feature android:name="android.hardware.camera" android:required="false"/>'
          '<uses-permission android:name="android.permission.READ_CALL_LOG"/><uses-permission android:name="android.permission.READ_CONTACTS"/>'
          '<uses-permission android:name="android.permission.READ_PHONE_STATE"/><uses-permission android:name="android.permission.SYSTEM_ALERT_WINDOW"/>'
          '<uses-permission android:name="android.permission.REQUEST_INSTALL_PACKAGES"/>'
          '<uses-permission android:name="android.permission.READ_CALENDAR"/><uses-permission android:name="android.permission.WRITE_CALENDAR"/>'
          '<uses-permission android:name="android.permission.POST_NOTIFICATIONS"/>'
          '<uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION"/><uses-permission android:name="android.permission.ACCESS_FINE_LOCATION"/>'
          '<uses-feature android:name="android.hardware.location.gps" android:required="false"/>')
    j = s.index("<application")
    s = s[:j] + pm + s[j:]
    # admin: "share to LiveCard Admin" (WhatsApp contact / text) -> new card; the web app turns it on
    al = ('<activity-alias android:name=".ShareToCard" android:targetActivity=".MainActivity" android:enabled="false" android:exported="true" android:label="LiveCard Admin: Make card">'
          '<intent-filter><action android:name="android.intent.action.SEND"/><category android:name="android.intent.category.DEFAULT"/>'
          '<data android:mimeType="text/plain"/><data android:mimeType="text/x-vcard"/><data android:mimeType="text/vcard"/><data android:mimeType="text/directory"/></intent-filter></activity-alias>')
    i = s.index("</activity>") + len("</activity>")
    s = s[:i] + al + s[i:]
    fx = ('<provider android:name=".LcFcm" android:authorities="${applicationId}.lcfcm" android:exported="false" android:initOrder="200"/>'
          '<service android:name=".LcMsgService" android:exported="false"><intent-filter><action android:name="com.google.firebase.MESSAGING_EVENT"/></intent-filter></service>')
    k = s.rindex("</application>")
    s = s[:k] + fx + s[k:]
    assert "fileprovider" in s, "no FileProvider in manifest"
    assert "autoVerify" not in s
    open(p, "w", encoding="utf8").write(s)

    fp = "android/app/src/main/res/xml/file_paths.xml"
    os.makedirs(os.path.dirname(fp), exist_ok=True)
    if not os.path.exists(fp) or "cache-path" not in open(fp).read():
        open(fp, "w").write('<?xml version="1.0" encoding="utf-8"?><paths xmlns:android="http://schemas.android.com/apk/res/android"><external-path name="my_images" path="." /><cache-path name="my_cache_images" path="." /></paths>')

    # signed with APK Signature Scheme v2+ only -> Android 7.0 or newer
    v = "android/variables.gradle"
    t = open(v).read()
    t2 = re.sub(r"minSdkVersion\s*=\s*\d+", "minSdkVersion = 24", t)
    assert t2 != t or "minSdkVersion = 24" in t, "minSdkVersion not found"
    open(v, "w").write(t2)
    print("post done")


if __name__ == "__main__":
    {"pre": pre, "post": post}[sys.argv[1]]()
