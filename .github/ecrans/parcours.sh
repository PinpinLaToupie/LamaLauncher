#!/bin/bash
# Walks the launcher on an emulator and prints each screen into the log, small, as base64.
P=fr.lamadigital.launcher
shot() { sleep "${2:-1.2}"; adb exec-out screencap -p > /tmp/$1.png; convert /tmp/$1.png -resize 380x -quality 72 /tmp/$1.jpg; echo "IMG $1 $(base64 -w0 /tmp/$1.jpg)"; }
me() { adb shell input motionevent "$1" "$2" "$3"; }
adb shell settings put system screen_off_timeout 1800000
adb shell wm size 1080x2340; adb shell wm density 408
adb install -r "$1"
python3 .github/ecrans/reglages.py /tmp/prefs.pb
adb push /tmp/prefs.pb /data/local/tmp/prefs.pb
adb shell chmod 644 /data/local/tmp/prefs.pb
adb shell "run-as $P sh -c 'mkdir -p files/datastore && cp /data/local/tmp/prefs.pb files/datastore/victoria_prefs.preferences_pb'"
adb shell cmd locale set-app-locales $P --locales fr-FR
adb shell am force-stop $P
adb shell cmd package set-home-activity $P/dev.victorialauncher.MainActivity
adb logcat -c
adb shell input keyevent KEYCODE_HOME
shot 01-accueil 12
X=960;  T=1006; B=2200          # the strip: 43 % to 94 % of 2340
me DOWN $X 1020; me MOVE $X 1030; me MOVE $X 1060; shot 02-dossiers-doigt 2; me UP $X 1060
adb shell input keyevent KEYCODE_HOME; sleep 2
adb shell input swipe 600 1900 600 1300 600; shot 03-defile-un-peu 2
adb shell input swipe 600 2000 600 500 120; shot 04-fin-sans-recherche 3
for k in 1 2 3 4; do adb shell input swipe 600 2000 600 500 400; sleep 2; done; shot 04b-vraie-fin 1
adb shell input swipe 600 1900 600 1800 150; shot 05-petit-coup 2
me DOWN 600 1900; me MOVE 600 1850; me MOVE 600 1750; shot 06-tire .5
me MOVE 600 1600; me MOVE 600 1500; me MOVE 600 1450; shot 07-pret .5
me MOVE 600 1700; me MOVE 600 1880; shot 08-annule .5
me UP 600 1880; shot 09-annule-relache 2
adb shell dumpsys gfxinfo $P reset > /dev/null
for k in 1 2; do adb shell input swipe 600 600 600 2000 150; sleep 1; done; for k in 1 2 3 4; do adb shell input swipe 600 2000 600 600 400; sleep 2; done
adb shell dumpsys gfxinfo $P | grep -E "Total frames|Janky|percentile"
me DOWN 600 1900; me MOVE 600 1800; me MOVE 600 1600; me MOVE 600 1450; me MOVE 600 1440; me UP 600 1440; shot 10-recherche-ouverte 2
adb shell input keyevent KEYCODE_HOME; shot 11-accueil-en-haut 2
adb shell input swipe 850 1300 850 1300 900; sleep 2
adb shell input swipe 500 1900 500 700 250; sleep 1; adb shell input swipe 500 1900 500 900 400; shot 12-volet-geste 2
echo "--- crash"; adb logcat -d -b crash | tail -60
