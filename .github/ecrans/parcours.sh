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
adb shell appops set shell android:mock_location allow
for q in network fused gps; do adb shell cmd location providers add-test-provider $q; adb shell cmd location providers set-test-provider-enabled $q true; adb shell cmd location providers set-test-provider-location $q --location 44.84,-0.58; done
adb shell cmd locale set-app-locales $P --locales fr-FR
adb shell am force-stop $P
adb shell cmd package set-home-activity $P/dev.victorialauncher.MainActivity
adb logcat -c
adb shell input keyevent KEYCODE_HOME
shot 01-accueil 12
X=960;  T=1006; B=2200          # the strip: 43 % to 94 % of 2340
lp() { swipe $1 $2 $1 $2 900; sleep 2; }
for k in 1 2 3 4 5 6; do swipe 600 2000 600 500 110; sleep 1; done; shot 01b-dernieres-applis 1; adb shell input keyevent KEYCODE_HOME; sleep 2
Y() { adb exec-out uiautomator dump /dev/tty | grep -oi "text=\"$1\"[^>]*bounds=\"[^\"]*\"" | head -1 | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]"/\1 \2 \3 \4/'; }
go() { set -- $(Y "$1"); [ -n "$4" ] && adb shell input tap $((($1 + $3) / 2)) $((($2 + $4) / 2)); sleep 3; }
backup() { lp 850 1300; swipe 500 1900 500 700 250; sleep 1; for k in 1 2 3; do swipe 500 1900 500 700 200; sleep 1; done; go Sauvegarde; }
backup; shot 02-sauvegarde 1
go "Exporter les paramètres"; shot 03-export 3
adb exec-out uiautomator dump /dev/tty | grep -o 'text="[^"]\+"' | sort -u | tr '\n' ' '; echo
go "Enregistrer"; go "Save"; shot 04-enregistre 2
F=$(adb shell 'find /sdcard/ -name "LamaLauncher-sauvegarde*" 2>/dev/null' < /dev/null | head -1 | tr -d '\r'); echo "FICHIER [$F]"
[ -n "$F" ] && { adb exec-out cat "$F" < /dev/null > /tmp/s.json; python3 -c 'import json; d=json.load(open("/tmp/s.json")); print("SAUVEGARDE VALIDE", d["app"], len(d["values"]))'; }
adb shell pm clear $P; adb shell input keyevent KEYCODE_HOME; sleep 6; shot 05-remise-a-zero 1
adb shell input keyevent KEYCODE_BACK; sleep 2; go Rechercher; shot 06-recherche-sans-reglage 3
echo "--- crash"; adb logcat -d -b crash | tail -60
