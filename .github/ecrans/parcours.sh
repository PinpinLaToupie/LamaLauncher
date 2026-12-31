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
adb shell pm grant $P android.permission.READ_CALENDAR; adb shell pm grant $P android.permission.READ_CONTACTS
A='caller_is_syncadapter=true&account_name=t&account_type=LOCAL'
adb shell "content insert --uri 'content://com.android.calendar/calendars?$A' --bind account_name:s:t --bind account_type:s:LOCAL --bind name:s:t --bind calendar_displayName:s:t --bind calendar_color:i:255 --bind calendar_access_level:i:700 --bind ownerAccount:s:t --bind visible:i:1 --bind sync_events:i:1"
N=$(adb shell date +%s | tr -d '\r'); C=$(adb shell content query --uri content://com.android.calendar/calendars --projection _id:name | grep "name=t" | sed -E 's/.*_id=([0-9]+).*/\1/' | head -1)
adb shell "content insert --uri content://com.android.calendar/events --bind calendar_id:i:$C --bind title:s:Dentiste --bind dtstart:l:$((N + 2700))000 --bind dtend:l:$((N + 6300))000 --bind eventTimezone:s:UTC"
Y() { adb exec-out uiautomator dump /dev/tty < /dev/null | grep -oi "text=\"$1\"[^>]*bounds=\"[^\"]*\"" | head -1 | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]"/\1 \2 \3 \4/'; }
go() { set -- $(Y "$1"); [ -n "$4" ] && adb shell input tap $((($1 + $3) / 2)) $((($2 + $4) / 2)); sleep 3; }
adb shell content insert --uri content://com.android.contacts/raw_contacts --bind account_type:n: --bind account_name:n:
adb shell content insert --uri content://com.android.contacts/data --bind raw_contact_id:i:1 --bind mimetype:s:vnd.android.cursor.item/name --bind data1:s:Camille
adb shell content insert --uri content://com.android.contacts/data --bind raw_contact_id:i:1 --bind mimetype:s:vnd.android.cursor.item/phone_v2 --bind data1:s:0600000000
for k in 1 2 3 4 5 6; do swipe 600 2000 600 500 110; sleep .3; done; shot 02-dernieres-applis 2
go Rechercher; adb shell input text 45*1,2; shot 03-calcul 2
for k in 1 2 3 4 5 6; do adb shell input keyevent KEYCODE_DEL; done; adb shell input text cam; shot 04-contact 2
for k in 1 2 3; do adb shell input keyevent KEYCODE_DEL; done; adb shell input text blue; shot 05-reglage 2
for k in 1 2 3 4; do adb shell input keyevent KEYCODE_DEL; done; adb shell input text ban; shot 06-dossier 2
adb shell input keyevent KEYCODE_HOME; sleep 2
lp 300 900; shot 07-menu 1; go "Glisser à droite pour..."; shot 08-geste 1
adb shell input keyevent KEYCODE_BACK; sleep 1
lp 850 1500; shot 09-volet 1; swipe 500 1900 500 700 250; sleep 2; shot 10-volet 1
go Thèmes; shot 11-themes 1; go Crépuscule; shot 12-crepuscule 2
adb shell input keyevent KEYCODE_BACK; sleep 1
for k in 1 2 3 4; do swipe 500 1900 500 700 200; sleep 1; done; shot 13-volet-bas 1
go "Dernières applis"; shot 13b-recentes 1; adb shell input keyevent KEYCODE_BACK; sleep 1; for k in 1 2 3 4; do swipe 500 1900 500 700 200; sleep 1; done
go "Mises à jour"; go "Vérifier maintenant"; shot 14-mises-a-jour 3
adb shell input keyevent KEYCODE_BACK; sleep 1; for k in 1 2 3 4; do swipe 500 1900 500 700 200; sleep 1; done; go Sauvegarde; shot 15-sauvegarde 1
adb shell input keyevent KEYCODE_HOME; shot 16-accueil 2
swipe 980 1040 980 1026 700; sleep 2; shot 16a-liste 1
for k in 1 2 3; do set -- $(Y "Dernières téléchargées"); [ -n "$4" ] && [ "$2" -lt 700 ] && break; swipe 400 1700 400 1000 500; sleep 2; done; shot 16b-telechargees 1
set -- $(Y Gmail); [ -n "$4" ] && adb shell input swipe $((($1 + $3) / 2)) $((($2 + $4) / 2 - 50)) $((($1 + $3) / 2)) $((($2 + $4) / 2 - 50)) 900; shot 16c-menu 3; go "Modifier cette rangée"; shot 16d-reglages 1
adb shell input keyevent KEYCODE_HOME; sleep 1; adb shell input keyevent KEYCODE_HOME; sleep 2
set -- $(adb exec-out uiautomator dump /dev/tty < /dev/null | grep -o 'content-desc="Drive"[^>]*bounds="[^"]*"' | head -1 | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]"/\1 \2 \3 \4/')
[ -n "$4" ] && adb shell input swipe $((($1 + $3) / 2)) $((($2 + $4) / 2)) $((($1 + $3) / 2)) $((($2 + $4) / 2)) 900; shot 17a-menu-rangee 2; adb shell input keyevent KEYCODE_BACK; sleep 1
lp 850 1500; swipe 500 1900 500 700 250; sleep 2; shot 17b-volet 1; go "Mes widgets"; go "Créer un widget"; shot 17c-mon-widget 1
adb shell input keyevent KEYCODE_BACK; sleep 1; go "Lecteur de musique"; shot 17d-musique 1
adb shell input keyevent KEYCODE_HOME; sleep 1; adb shell input keyevent KEYCODE_HOME; shot 17e-accueil-widget 2
# A second start, with an app just installed, a full widget, and then a crash on record.
S=$(ls $ANDROID_HOME/build-tools/*/aapt2 | tail -1); S=${S%/aapt2}; J=$(ls $ANDROID_HOME/platforms/*/android.jar | tail -1)
cat > /tmp/AndroidManifest.xml <<'M'
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.binance.essai"><uses-sdk android:minSdkVersion="26" android:targetSdkVersion="34"/>
<application android:label="Binance" android:hasCode="false"><activity android:name="android.app.Activity" android:exported="true"><intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter></activity></application></manifest>
M
$S/aapt2 link -I $J --manifest /tmp/AndroidManifest.xml -o /tmp/essai.apk
[ -f /tmp/k.jks ] || keytool -genkeypair -keystore /tmp/k.jks -storepass android -keypass android -alias a -keyalg RSA -validity 99 -dname CN=a
$S/zipalign -f 4 /tmp/essai.apk /tmp/essai2.apk; $S/apksigner sign --ks /tmp/k.jks --ks-pass pass:android /tmp/essai2.apk; adb install -r /tmp/essai2.apk
restart() { adb shell am force-stop $P; adb push /tmp/prefs.pb /data/local/tmp/prefs.pb; adb shell "cp /data/local/tmp/prefs.pb $D/files/datastore/victoria_prefs.preferences_pb && chown -R $U:$U $D/files && restorecon -R $D/files"; adb shell input keyevent KEYCODE_HOME; sleep 10; }
SUITE=1 python3 .github/ecrans/reglages.py /tmp/prefs.pb; restart; shot 18a-nouvelle-appli 1
go Pain; lp 850 2100; find() { for k in 1 2 3 4 5 6 7; do [ -n "$(Y "$1")" ] && break; swipe 500 1800 500 900 350; sleep 1; done; go "$1"; }
find Couleurs; shot 18b-couleurs 1
adb shell input keyevent KEYCODE_BACK; sleep 1; find "Ranger mes applis"; shot 18c-ranger 1; go "Tout ranger"; shot 18d-range 1
adb shell input keyevent KEYCODE_BACK; sleep 1; find "Signaler un problème"; shot 18e-rapport 1
adb shell input keyevent KEYCODE_HOME; sleep 1
adb shell "printf 'LamaLauncher essai\nthread: main\n\njava.lang.IllegalStateException: essai\n' > $D/files/last_crash.txt; chown $U:$U $D/files/last_crash.txt"
restart; shot 18f-plantage 1; go "Envoyer le rapport"; shot 18g-envoi 3
adb shell input keyevent KEYCODE_HOME; sleep 1
adb shell am start -a android.settings.APPLICATION_DETAILS_SETTINGS -d package:$P; shot 17-logo 12
echo "--- crash"; adb logcat -d -b crash | tail -60
