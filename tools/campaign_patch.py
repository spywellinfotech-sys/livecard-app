"""LiveCard Campaign Studio app: a thin wrapper of livecard.in/studio/campaign/.

Usage (run by .github/workflows/campaign.yml): python3 tools/campaign_patch.py pre   (before `npx cap add android`)
Package com.spywell.livecard.campaign, name "LiveCard Campaign Studio". Login is the normal LiveCard login
(the page shares the website session inside this app's own storage).
"""
import json
import shutil
import sys

PKG = "com.spywell.livecard.campaign"
NAME = "LiveCard Campaign Studio"
HOME = "https://livecard.in/studio/campaign/"


def pre():
    c = json.load(open("capacitor.config.json"))
    c["appId"] = PKG
    c["appName"] = NAME
    json.dump(c, open("capacitor.config.json", "w"), indent=2)
    h = open("www/index.html", encoding="utf8").read()
    old = "var URL='https://livecard.in/studio/';"
    assert old in h, "start URL not found"
    h = h.replace(old, "var URL='" + HOME + "';")
    h = h.replace("<title>LiveCard</title>", "<title>" + NAME + "</title>")
    open("www/index.html", "w", encoding="utf8").write(h)
    import shutil
    shutil.copy("ci/campaign/icon.png", "assets/icon.png")
    shutil.copy("ci/campaign/icon.png", "www/icon.png")
    print("pre done")


def java(src):
    return open(src, encoding="utf8").read().replace("package com.spywell.vicard;", "package " + PKG + ";", 1)


def post():
    """Native code of the main LiveCard app (Google sign-in via Credential Manager, push, call popup).
    Without it, Google login in the WebView is blocked by Google."""
    import os
    jd = "android/app/src/main/java/" + PKG.replace(".", "/")
    assert os.path.isdir(jd), "android project for the campaign package not found: " + jd
    for f in ("MainActivity.java", "PushWorker.java", "CallPop.java", "LcFcm.java", "LcMsgService.java"):
        open(jd + "/" + f, "w", encoding="utf8").write(java("ci/" + f))
    shutil.copytree("ci/res", "android/app/src/main/res", dirs_exist_ok=True)
    print("post done")


if __name__ == "__main__":
    if sys.argv[1:] == ["pre"]:
        pre()
    elif sys.argv[1:] == ["post"]:
        post()
    else:
        sys.exit("usage: campaign_patch.py pre|post")
