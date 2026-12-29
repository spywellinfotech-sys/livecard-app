"""LiveCard Campaign Studio app: a thin wrapper of livecard.in/studio/campaign/.

Usage (run by .github/workflows/campaign.yml): python3 tools/campaign_patch.py pre   (before `npx cap add android`)
Package com.spywell.livecard.campaign, name "LiveCard Campaign Studio". Login is the normal LiveCard login
(the page shares the website session inside this app's own storage).
"""
import json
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


if __name__ == "__main__":
    if sys.argv[1:] == ["pre"]:
        pre()
    else:
        sys.exit("usage: campaign_patch.py pre")
