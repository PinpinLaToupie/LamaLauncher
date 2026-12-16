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
me DOWN $X 1020; me MOVE $X 1030; me MOVE $X 1032; shot 02-dossiers-doigt .8
me UP $X 1032; sleep 1
adb shell input keyevent KEYCODE_HOME; sleep 2
me DOWN 600 2080; me MOVE 600 2000; me MOVE 600 1900; me MOVE 600 1800; shot 03-tire-un-peu .5
me MOVE 600 1600; me MOVE 600 1400; shot 04-tire-beaucoup .5
me MOVE 600 1200; me UP 600 1200; shot 05-relache .4; shot 06-apres 3
adb shell input keyevent KEYCODE_HOME; sleep 2
adb shell input swipe 600 2080 600 1200 250; shot 07-geste-rapide .3; shot 08-apres 2
adb shell input keyevent KEYCODE_HOME; sleep 2
adb shell input swipe 800 1500 800 600 400; shot 09-depuis-le-milieu .3; shot 10-apres 2
adb shell input text gma; shot 11-texte 2
adb shell dumpsys window | grep -i "mCurrentFocus\|mImeWindowVis"
echo "--- crash"; adb logcat -d -b crash | tail -60
