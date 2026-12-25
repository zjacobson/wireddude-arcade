#!/usr/bin/env python3
"""Generate every white-label variant from config/apps.json.
For each game + the 2 bundles it writes:
  generated/<slug>/Config.json, <slug>.xcconfig, fastlane/metadata/<slug>/...
Run sync_games.py first. On a Mac, feed these into XcodeGen/Fastlane (see fastlane/Fastfile)."""
import json, pathlib
ROOT = pathlib.Path(__file__).resolve().parent.parent
apps = json.loads((ROOT/"config/apps.json").read_text())
out = ROOT/"generated"; out.mkdir(exist_ok=True)
def emit(slug, name, bundle_id, mode, files, titles, lbs, price=None):
    d = out/slug; d.mkdir(parents=True, exist_ok=True)
    (d/"Config.json").write_text(json.dumps({
        "mode":mode,"displayName":name,"bundleSlug":slug,"gameFiles":files,
        "gameTitles":titles,"leaderboardIDs":lbs,"showAds":False,"accentHex":"#FFD54A"},indent=2))
    (d/f"{slug}.xcconfig").write_text(
        f"PRODUCT_BUNDLE_IDENTIFIER = {bundle_id}\nINFOPLIST_KEY_DisplayName = {name}\n")
    m = ROOT/"fastlane"/"metadata"/slug/"en-US"; m.mkdir(parents=True, exist_ok=True)
    (m/"name.txt").write_text(name); (m/"subtitle.txt").write_text("Offline arcade — no wifi, no accounts")
    (m/"description.txt").write_text(f"{name}. Plays fully offline. Game Center leaderboards. No ads, no tracking, no in-app purchases.")
    (m/"keywords.txt").write_text("arcade,offline game,retro,breakout,classic")
    if price: (ROOT/"fastlane"/"metadata"/slug/"price.txt").write_text(str(price))
    print(f"generated {slug:24} {bundle_id}  {mode}  {len(files)} game(s)")
for g in apps["games"]:
    emit(g["slug"], g["storeName"], g["bundleId"], "single", [g["file"]], [g["storeName"]], [g["leaderboardId"]])
for b in apps["bundles"]:
    sel = [g for g in apps["games"] if g["top10"]] if b["contents"]=="top10" else apps["games"]
    emit(b["slug"], b["storeName"], b["bundleId"], "collection",
         [g["file"] for g in sel], [g["storeName"] for g in sel], [g["leaderboardId"] for g in sel], b["priceUSD"])
print(f"\nTotal variants: {len(apps['games'])+len(apps['bundles'])}")
