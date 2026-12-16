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
me MOVE $X 1300; me MOVE $X 1420; shot 03-lettre-doigt .8
me MOVE $X 2150; shot 04-fin-doigt .8
me UP $X 2150; shot 05-fin-relache
me DOWN $X 1020; me MOVE $X 1030; me MOVE $X 1031; me UP $X 1031; shot 06-dossiers
adb shell input tap 250 1100; shot 07-dossier-ouvert
adb shell input keyevent KEYCODE_BACK; shot 08-retour
me DOWN $X 1020; me MOVE $X 1030; me MOVE 800 1030; me MOVE 700 1040; me MOVE 480 1150; me MOVE 470 1150; shot 09-choix-sans-lacher .6
me UP 470 1150; shot 10-apres-choix
adb shell input keyevent KEYCODE_HOME; sleep 1
adb shell input keyevent KEYCODE_HOME; sleep 1
adb shell input swipe 900 600 900 600 900; shot 11-volet-moitie
adb shell input swipe 500 1400 500 300 250; shot 12-volet-plein
adb shell input tap 400 420; shot 13-horloge
adb shell input tap 800 700; shot 14-horloge-choisie
adb shell input keyevent KEYCODE_BACK; shot 15-retour-racine
adb shell input keyevent KEYCODE_BACK; shot 16-ferme
adb shell input swipe 600 2100 600 1300 200; shot 17-recherche 2
adb shell input keyevent KEYCODE_HOME; sleep 1; adb shell input keyevent KEYCODE_HOME; shot 18-accueil-final
echo "--- crash"; adb logcat -d -b crash | tail -60
