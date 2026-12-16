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
me MOVE $X 1300; me MOVE $X 1420; shot 03-lettre-f 3
me MOVE $X 1230; shot 04-lettre-c 3
me MOVE $X 2150; shot 05-fin 3
me UP $X 2150; shot 06-relache
adb shell input swipe 400 900 400 1700 300; shot 07-defile-librement
me DOWN $X 1300; me MOVE $X 1340; me MOVE $X 1420; shot 08-vague-encore 2
me UP $X 1420; sleep 1
me DOWN $X 1020; me MOVE $X 1030; me MOVE $X 1060; me MOVE $X 1040; sleep 1
me MOVE 800 1040; me MOVE 700 1040; me MOVE 420 1000; me MOVE 415 1000; shot 09-choix-sans-lacher 2
me UP 415 1000; shot 10-dossier-au-relache 2
adb shell input keyevent KEYCODE_BACK; sleep 1
adb shell input keyevent KEYCODE_HOME; shot 11-accueil 2
adb shell input swipe 800 1300 800 1300 900; shot 12-volet-moitie 2
adb shell input swipe 500 1500 500 300 250; shot 13-volet-plein 2
adb shell input swipe 500 600 500 2000 300; sleep 1
adb shell input swipe 500 500 500 800 200; shot 14-volet-haut 2
adb shell input tap 400 $(adb exec-out uiautomator dump /dev/tty | grep -o 'text="Horloge"[^>]*bounds="[^"]*"' | head -1 | sed 's/.*\]\[[0-9]*,\([0-9]*\).*/\1/'); shot 15-horloge 2
adb shell input swipe 500 1800 500 900 300; shot 16-horloges-suite 2
adb shell input keyevent KEYCODE_BACK; shot 17-retour 2
adb shell input keyevent KEYCODE_BACK; shot 18-ferme 2
adb shell input swipe 600 2080 600 1200 250; shot 19-recherche 3
adb shell input text gma; shot 20-resultat 2
adb shell input keyevent KEYCODE_HOME; sleep 1
adb shell input tap 340 435; shot 21-meteo 3
echo "--- crash"; adb logcat -d -b crash | tail -60
