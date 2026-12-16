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
adb shell pm grant $P android.permission.ACCESS_COARSE_LOCATION
adb emu geo fix -0.58 44.84
adb shell cmd locale set-app-locales $P --locales fr-FR
adb shell am force-stop $P
adb shell cmd package set-home-activity $P/dev.victorialauncher.MainActivity
adb logcat -c
adb shell input keyevent KEYCODE_HOME
shot 01-accueil 12
X=960;  T=1006; B=2200          # the strip: 43 % to 94 % of 2340
lp() { swipe $1 $2 $1 $2 900; sleep 2; }
lp 300 480; shot 02-menu-appli 1
adb shell input keyevent KEYCODE_BACK; sleep 1
lp 850 1300; shot 03-volet 1
swipe 500 1900 500 700 250; sleep 2; shot 04-volet-plein 1
Y() { adb exec-out uiautomator dump /dev/tty | grep -o "text=\"$1\"[^>]*bounds=\"[^\"]*\"" | head -1 | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]"/\1 \2 \3 \4/'; }
go() { set -- $(Y "$1"); [ -n "$4" ] && adb shell input tap $((($1 + $3) / 2)) $((($2 + $4) / 2)); sleep 2; }
go Couleurs; shot 05-couleurs 1
adb shell input tap 190 190; shot 06-couleur-choisie 2
adb shell input keyevent KEYCODE_BACK; sleep 1; go "Deuxième ville"; shot 07-deuxieme-ville 1
adb shell input keyevent KEYCODE_BACK; sleep 1; go "Météo"; shot 08-meteo 1
go "Position automatique"; sleep 6; shot 09-meteo-auto 1
adb shell input keyevent KEYCODE_BACK; sleep 1; go Widgets; shot 10-widgets 1
adb shell input keyevent KEYCODE_HOME; shot 11-accueil 2
for k in 1 2 3 4 5 6; do swipe 600 2000 600 500 110; sleep 1; done; shot 12-six-balayages 1
swipe 600 1900 600 1300 130; shot 13-balayage-apres-pause 2
adb shell input keyevent KEYCODE_HOME; sleep 2
me DOWN 960 1020; me MOVE 960 1030; me MOVE 960 1060; sleep 1; me UP 960 1060; sleep 1
lp 250 400; shot 14-menu-dossier 1
echo "--- crash"; adb logcat -d -b crash | tail -60
