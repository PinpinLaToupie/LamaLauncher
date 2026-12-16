#!/bin/bash
# Walks the launcher on an emulator and prints each screen into the log, small, as base64.
P=fr.lamadigital.launcher
shot() { sleep "${2:-1.2}"; adb exec-out screencap -p > /tmp/$1.png; convert /tmp/$1.png -resize 380x -quality 72 /tmp/$1.jpg; echo "IMG $1 $(base64 -w0 /tmp/$1.jpg)"; }
# Half the pixels, or the software renderer takes 150 ms a frame and no flick looks like one.
h() { for v in "$@"; do echo $((v / 2)); done; }
swipe() { adb shell input swipe $(h $1 $2 $3 $4) $5; }
tap() { adb shell input tap $(h $1 $2); }
me() { adb shell input motionevent "$1" $(h $2 $3); }
adb shell settings put system screen_off_timeout 1800000
adb shell wm size 540x1170; adb shell wm density 204
adb install -r "$1"
python3 .github/ecrans/reglages.py /tmp/prefs.pb
adb push /tmp/prefs.pb /data/local/tmp/prefs.pb
adb shell chmod 644 /data/local/tmp/prefs.pb
adb root; sleep 4; adb wait-for-device
D=/data/data/$P; U=$(adb shell stat -c %u $D | tr -d '\r')
adb shell "mkdir -p $D/files/datastore && cp /data/local/tmp/prefs.pb $D/files/datastore/victoria_prefs.preferences_pb && chown -R $U:$U $D/files && restorecon -R $D/files"
adb shell cmd package compile -m speed -f $P
adb shell cmd locale set-app-locales $P --locales fr-FR
adb shell am force-stop $P
adb shell cmd package set-home-activity $P/dev.victorialauncher.MainActivity
adb logcat -c
adb shell input keyevent KEYCODE_HOME
shot 01-accueil 12
X=960;  T=1006; B=2200          # the strip: 43 % to 94 % of 2340
me DOWN $X 1020; me MOVE $X 1030; me MOVE $X 1060; shot 02-dossiers-doigt 2; me UP $X 1060
adb shell input keyevent KEYCODE_HOME; sleep 2
swipe 600 2000 600 1400 80; shot 03-elan 3
for k in 1 2 3 4 5 6; do swipe 600 2000 600 500 110; sleep 1; done; shot 04-six-balayages 2
me DOWN 600 1900; me MOVE 600 1850; me MOVE 600 1700; shot 05-tire .5
me MOVE 600 1600; me MOVE 600 1500; me MOVE 600 1450; shot 06-pret .5
me MOVE 600 1700; me MOVE 600 1880; shot 07-annule .5
me UP 600 1880; shot 08-annule-relache 2
adb shell dumpsys gfxinfo $P reset > /dev/null
for k in 1 2 3; do swipe 600 600 600 2000 110; sleep 1; swipe 600 2000 600 600 110; sleep 1; done
adb shell dumpsys gfxinfo $P | grep -E "Total frames|Janky frames:|50th percentile"
for k in 1 2 3; do swipe 600 2000 600 600 110; sleep 1; done
me DOWN 600 1900; me MOVE 600 1800; me MOVE 600 1600; me MOVE 600 1450; me MOVE 600 1445; sleep .3; me MOVE 600 1444; me UP 600 1444; shot 09-recherche-ouverte 3
adb shell input keyevent KEYCODE_HOME; shot 10-accueil-en-haut 2
echo "--- crash"; adb logcat -d -b crash | tail -60
