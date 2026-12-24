#!/usr/bin/env bash
# mide el consumo y saca capturas de uno o varios APK en el mismo emulador y de la misma forma.
# uso: medir.sh SALIDA etiqueta=ruta.apk [etiqueta=ruta.apk ...]
set -u
OUT=$1; shift
mkdir -p "$OUT"
PKG=com.saerling.moody
# ninguna orden al emulador puede quedarse colgada: si no responde en su tiempo, se sigue
adb() { local t=45; case "$1" in install|wait-for-device) t=180;; esac; timeout "$t" "$ADB" "$@"; }
ADB=$(type -P adb)
DATOS=/data/data/$PKG
AQUI=$(cd "$(dirname "$0")" && pwd)
python3 "$AQUI/sembrar.py" archivos "$OUT/muestra"
adb root >/dev/null 2>&1; adb wait-for-device; sleep 3
# el celular en español de Colombia, como el de verdad
adb shell "setprop persist.sys.locale es-CO; stop; sleep 2; setprop sys.boot_completed 0; start"
for n in $(seq 40); do sleep 3; [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ] && break; done; sleep 10; adb shell input keyevent 82
# sin avisos de «no responde» de otras apps encima de las capturas, y con el sistema ya asentado
adb shell settings put global hide_error_dialogs 1; adb shell settings put secure immersive_mode_confirmations confirmed
adb shell cmd package disable-user --user 0 com.google.android.googlequicksearchbox >/dev/null 2>&1; sleep 25
[ -s "$OUT/muestra/settings.preferences_pb" ] || { echo "::error::faltan los datos de muestra"; exit 1; }
HZ=$(adb shell getconf CLK_TCK | tr -d '\r'); HZ=${HZ:-100}

vuelca() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml "$OUT/ui.xml" >/dev/null 2>&1; }
# si otra app del emulador saca su aviso de «no responde», se quita antes de seguir
ui() { vuelca; if grep -qE "responding|no responde" "$OUT/ui.xml"; then tap 'Close app|Wait|Cerrar app|Esperar'; sleep 2; vuelca; fi; if grep -q 'text="Entendido"' "$OUT/ui.xml"; then tap 'Entendido'; sleep 2; vuelca; fi; }
delante() { adb shell dumpsys activity activities | grep -m1 -i ResumedActivity | grep -q "$PKG" || { nota no_estaba_delante "$1"; adb shell am start -n "$ACT" >/dev/null 2>&1; sleep 8; }; ui; }
# si el emulador mismo se murió, no tiene sentido seguir
muerto() { adb get-state 2>/dev/null | grep -q device && return 1; sleep 10; adb get-state 2>/dev/null | grep -q device && return 1; echo "::error::el emulador se cayó en $1"; sudo dmesg | tail -15; free -m; pgrep -af qemu | cut -c1-120; exit 1; }
shot() { muerto "$1"; ui; adb exec-out screencap -p > "$OUT/$1.png"; cp "$OUT/ui.xml" "$OUT/$1.xml" 2>/dev/null; echo "== $1: $(grep -o 'text="[^"]\+"' "$OUT/ui.xml" | sed 's/text=//' | tr '\n' ' ' | head -c 300)"; }
# toca el centro del primer nodo cuyo texto o descripción coincide (el último con T=1, útil para la barra)
tap() {
  local b n
  b=$(python3 - "$OUT/ui.xml" "$1" "${T:-0}" <<'P'
import re,sys
try: x=open(sys.argv[1],encoding='utf8').read()
except OSError: sys.exit()
r=[]
for n in re.findall(r'<node[^>]*>',x):
    for k in('text','content-desc'):
        m=re.search(k+r'="([^"]*)"',n)
        if m and re.fullmatch(sys.argv[2],m[1],re.I):
            r.append(re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n).groups()); break
if r:
    a=list(map(int,r[-1 if sys.argv[3]=='1' else 0])); print((a[0]+a[2])//2,(a[1]+a[3])//2)
P
)
  [ -z "$b" ] && return 1
  adb shell input tap $b
}
cpu() { local p; p=$(adb shell pidof $PKG | tr -d '\r' | cut -d' ' -f1); [ -z "$p" ] && { echo 0; return; }; adb shell cat /proc/$p/stat | awk '{print $14+$15}'; }
pss() { adb shell dumpsys meminfo $PKG | tr -d '\r' | awk '/TOTAL PSS:/{print $3; exit} /^ *TOTAL /{print $2; exit}'; }
gasto() { local a b; a=$(cpu); sleep "$1"; b=$(cpu); echo $(( (b-a)*1000/HZ )); }
nota() { echo "$TAG|$1|$2" | tee -a "$OUT/medidas.txt"; }

for par in "$@"; do
  TAG=${par%%=*}; APK=${par#*=}
  echo "######## $TAG ($APK)"
  # con ENCIMA=1 la segunda se instala sobre la primera, como cuando la app se actualiza sola
  [ -n "${ENCIMA:-}" ] && [ -z "${LIMPIA:-}" ] || adb uninstall $PKG 2>&1 | tail -1
  adb install -g "$APK" || continue
  adb shell cmd locale set-app-locales $PKG --user 0 --locales es-CO
  adb shell cmd package compile -m speed-profile -f $PKG >/dev/null 2>&1
  adb logcat -c
  nota apk_bytes "$(stat -c %s "$APK")"
  nota instalada_kb "$(adb shell du -s "$(adb shell pm path $PKG | head -1 | sed 's/package://;s#/base.apk##' | tr -d '\r')" | awk '{print $1}')"
  # datos de muestra: se salta la bienvenida y se llena la biblioteca, igual en las dos versiones
  U=$(adb shell stat -c %u $DATOS | tr -d '\r')
  adb shell mkdir -p $DATOS/files/datastore $DATOS/no_backup $DATOS/files/muestra
  for f in "$OUT"/muestra/*.png "$OUT"/muestra/*.wav; do adb push "$f" $DATOS/files/muestra/ >/dev/null; done
  adb push "$OUT/muestra/settings.preferences_pb" $DATOS/files/datastore/settings.preferences_pb >/dev/null
  adb shell touch $DATOS/no_backup/setup_wizard_completed
  arregla() { adb shell "chown -R $U:$U $DATOS/files $DATOS/no_backup $DATOS/databases 2>/dev/null; chcon -R \$(stat -c %C $DATOS) $DATOS/files $DATOS/no_backup $DATOS/databases 2>/dev/null"; }
  arregla
  adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; sleep 15
  adb exec-out screencap -p > "$OUT/$TAG-vacia.png"
  if [ -n "${ENCIMA:-}" ] && [ -n "${YA:-}" ]; then
    sleep 5; adb exec-out screencap -p > "$OUT/$TAG-encima.png"; adb logcat -d -b crash,main,system | grep -E "MoodyCrash|AndroidRuntime|DEBUG  " | cut -c1-260 | head -90
    echo "encima: pid=$(adb shell pidof $PKG)"; adb shell dumpsys package $PKG | grep -E "versionName|firstInstallTime|lastUpdateTime"; continue
  fi; YA=1
  # si no aguanta ni abierta, se cuenta por qué y no se mide nada
  [ -n "$(adb shell pidof $PKG | tr -d '\r')" ] || { echo "::error::$TAG se cierra al abrir"; adb logcat -d -b crash,main,system | grep -E "MoodyCrash|AndroidRuntime|DEBUG  |libc  " | cut -c1-260 | head -90; exit 1; }
  adb shell am force-stop $PKG; sleep 1
  rm -f "$OUT"/moody.db*
  for f in moody.db moody.db-wal moody.db-shm; do adb pull $DATOS/databases/$f "$OUT/$f" >/dev/null 2>&1; done
  python3 "$AQUI/sembrar.py" base "$OUT/moody.db" && adb shell "rm -f $DATOS/databases/moody.db-wal $DATOS/databases/moody.db-shm" && adb push "$OUT/moody.db" $DATOS/databases/moody.db >/dev/null
  rm -f "$OUT"/moody.db*; arregla
  ACT=$(adb shell cmd package resolve-activity --brief $PKG | tail -1 | tr -d '\r')
  # la primera vez la app se reinicia sola para tomar el idioma: esa no cuenta
  adb shell am start -n "$ACT" >/dev/null 2>&1; sleep 14; adb shell am force-stop $PKG; sleep 2
  adb shell am start -n "$ACT" >/dev/null 2>&1
  for k in 1 2 3 4 5 6 7 8 9; do sleep 0.4; adb exec-out screencap -p > "$OUT/$TAG-apertura$k.png"; done
  adb logcat -d -b main,system,events | grep -E "LaunchIntro|Displayed com.saer|wm_relaunch|wm_on_create|wm_destroy|wm_create_activity|am_proc_start|am_proc_died|am_kill|MoodyCrash|START u0.*saerling|locale" | grep -E "saerling|LaunchIntro|MoodyCrash" | cut -c1-230 | tail -45
  adb get-state >/dev/null 2>&1 || { echo "::error::el emulador se cayó"; break; }
  sleep 9; delante portada; shot "$TAG-portada"
  if [ -n "${ENCIMA:-}" ]; then
    # con uso de verdad: una canción sonando, ajustes tocados y la app cerrada a medias
    for n in 1 2 3; do ui; T=1 tap 'Volver a pie' && break; adb shell input swipe 540 1500 540 900 400; sleep 2; done; sleep 40; shot "$TAG-toca"
    timeout 100 "$ADB" shell monkey -p $PKG -s 11 --throttle 120 --pct-syskeys 0 --pct-anyevent 0 --ignore-timeouts --ignore-crashes 700 2>&1 | grep -E "CRASH|Events injected" | head -5
    adb shell input keyevent 3; sleep 5; adb shell am force-stop $PKG; adb logcat -c; continue
  fi
  shot "$TAG-inicio"
  adb shell input swipe 540 1700 540 500 500; sleep 3; shot "$TAG-inicio2"
  adb shell input swipe 540 1700 540 500 500; sleep 3; shot "$TAG-inicio3"
  T=1 tap 'Buscar|Search' && sleep 8 && shot "$TAG-buscar"
  T=1 tap 'Tu biblioteca|Biblioteca|Your Library|Library' && sleep 6 && shot "$TAG-biblioteca"
  tap 'Listas de reproducción|Playlists|Listas' && sleep 5 && shot "$TAG-listas" && adb shell input keyevent 4 && sleep 2; ui
  T=1 tap 'Ajustes|Configuración|Settings' && sleep 5 && shot "$TAG-ajustes"
  adb shell input swipe 540 1700 540 500 500; sleep 2; shot "$TAG-ajustes2"
  T=1 tap 'Inicio|Home' && sleep 4
  adb shell input swipe 540 500 540 1900 300; sleep 2; adb shell input swipe 540 1700 540 900 400; sleep 2; ui
  # una canción de muestra: se toca su fila y luego el reproductor pequeño
  T=1 tap 'Tu biblioteca|Biblioteca|Your Library|Library'; sleep 4; ui
  # la misma canción desde el inicio en todas las versiones, para medirlas en el mismo estado
  delante inicio; T=1 tap 'Inicio|Home'; sleep 3; for n in 1 2 3; do ui; T=1 tap 'Volver a pie' && break; adb shell input swipe 540 1500 540 900 400; sleep 2; done; sleep 6; shot "$TAG-toca"
  delante canciones; T=1 tap 'Tu biblioteca|Biblioteca|Your Library|Library'; sleep 3; ui
  tap 'Canciones|Songs' && sleep 5 && shot "$TAG-canciones"
  tap 'Tarde larga|Calle vacía|Volver a pie' && sleep 6 && shot "$TAG-sonando"
  delante reproductor; adb shell input tap 400 2050; sleep 5; shot "$TAG-reproductor"
  adb shell input keyevent 4; sleep 2; delante inicio; T=1 tap 'Inicio|Home'; sleep 3; shot "$TAG-inicio-sonando"
  tap '.*de música esta semana.*|.*music this week.*|.*[Ee]sta semana.*|Replay' && sleep 5 && shot "$TAG-resumen"; adb shell input keyevent 4; sleep 2
  adb shell input keyevent 127; sleep 2
  adb shell input keyevent 3; sleep 2
  # arranque en frío: mediana de 7
  adb shell am force-stop $PKG; sleep 3
  for i in 1 2 3 4 5 6 7; do
    adb shell am start -W -n "$ACT" | tr -d '\r' | awk -F': ' '/TotalTime/{print $2}'
    sleep 4; adb shell am force-stop $PKG; sleep 1
  done | sort -n > "$OUT/arr.txt"
  nota arranque_ms "$(sed -n 4p "$OUT/arr.txt") ($(tr '\n' ' ' < "$OUT/arr.txt"))"
  adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; sleep 40
  nota memoria_inicio_kb "$(pss)"
  adb shell dumpsys gfxinfo $PKG reset >/dev/null
  nota cpu_quieta_60s_ms "$(gasto 60)"
  nota cuadros_quieta_60s "$(adb shell dumpsys gfxinfo $PKG | tr -d '\r' | awk -F': ' '/Total frames rendered/{print $2; exit}')"
  adb shell dumpsys gfxinfo $PKG reset >/dev/null
  for i in 1 2 3 4 5; do adb shell input swipe 540 1700 540 600 250; sleep 1; adb shell input swipe 540 700 540 1800 250; sleep 1; done
  adb shell dumpsys gfxinfo $PKG | tr -d '\r' | grep -E 'Total frames|Janky frames:|50th|90th|95th' | head -5 | while IFS= read -r l; do nota desplazar "$l"; done
  adb shell input keyevent 3; sleep 20
  nota cpu_fondo_60s_ms "$(gasto 60)"
  nota memoria_fondo_kb "$(pss)"
  nota servicios "$(adb shell dumpsys activity services $PKG | grep -c 'ServiceRecord{')"
  nota trabajos "$(adb shell dumpsys jobscheduler | grep -c "JOB #.*$PKG")"
  nota alarmas "$(adb shell dumpsys alarm | grep -c "^ *[A-Z_]* #.*$PKG")"
  if [ -z "${CORTO:-}" ]; then
  # recorrido: abre cada página de la biblioteca y de los ajustes y toca al azar un rato, buscando cierres
  vive() { [ -n "$(adb shell pidof $PKG | tr -d '\r')" ] || { nota se_cerro_en "$1"; adb shell am start -n "$ACT" >/dev/null 2>&1; sleep 8; }; }
  adb shell am start -n "$ACT" >/dev/null 2>&1; sleep 8
  for par2 in "Tu biblioteca|Biblioteca|Your Library|Library=Artistas;Álbumes;Canciones;Canciones que me gustan|Tus \"me gusta\";Descargados?;Añadido hace poco;En caché;Música de este celular;Importar" \
              "Ajustes|Configuración|Settings=Personalizar;Gestos;Laboratorio de audio;Calidad en streaming;Ecualizador;Transición entre canciones;Reproducción;Módulos;Last.fm, Discord y Spotify;Importar;Proxy;Reproduciendo|Sonando ahora;Actualizaciones;Almacenamiento y copias;General;Experimental;Todos los ajustes"; do
    pest=${par2%%=*}; IFS=';' read -ra sitios <<< "${par2#*=}"
    for x in "${sitios[@]}"; do
      adb shell am start -n "$ACT" >/dev/null 2>&1; sleep 1; ui
      T=1 tap "$pest" || { adb shell input keyevent 4; sleep 1; adb shell am start -n "$ACT" >/dev/null 2>&1; sleep 4; ui; T=1 tap "$pest"; } || { adb exec-out screencap -p > "$OUT/$TAG-perdido.png"; echo "sin pestaña $pest: $(grep -oE '(text|content-desc)="[^"]+"' "$OUT/ui.xml" | tr '\n' ' ' | head -c 400)"; }
      sleep 2; ui
      tap "$x" || { adb shell input swipe 540 1700 540 700 300; sleep 1; ui; tap "$x"; } || { adb shell input swipe 540 1700 540 500 300; sleep 1; ui; tap "$x"; } || { echo "sin $x: $(grep -oE '(text|content-desc)="[^"]+"' "$OUT/ui.xml" | sed 's/^[^=]*=//' | tr '\n' ' ' | head -c 300)"; continue; }
      sleep 4; adb exec-out screencap -p > "$OUT/$TAG-sitio-$(echo "$x" | tr -cd 'A-Za-z' | head -c 18).png"; vive "$x"; adb shell input keyevent 4; sleep 1; vive "atrás de $x"
    done
  done
  timeout 100 "$ADB" shell monkey -p $PKG -s 11 --throttle 120 --pct-syskeys 0 --pct-anyevent 0 --ignore-timeouts 700 2>&1 | grep -E "CRASH|Events injected|aborted" | head -5
  vive "toques al azar"
  fi
  adb shell dumpsys jobscheduler $PKG > "$OUT/$TAG-trabajos.txt" 2>&1
  adb logcat -d > "$OUT/$TAG-registro.txt"
  nota cierres "$(grep -c 'MoodyCrash: Moody Crash Report' "$OUT/$TAG-registro.txt")"
  grep -A3 'MoodyCrash: Stacktrace' "$OUT/$TAG-registro.txt" | grep -oE '(java|android|kotlin|androidx)[a-zA-Z.]*(Exception|Error).*' | sort | uniq -c | tee "$OUT/$TAG-cierres.txt"
  grep 'MoodyCrash' "$OUT/$TAG-registro.txt" | cut -c1-300 | head -400 > "$OUT/$TAG-cierre-detalle.txt"
  gzip -f "$OUT/$TAG-registro.txt"
done
rm -rf "$OUT/ui.xml" "$OUT/arr.txt" "$OUT/muestra"
echo; cat "$OUT/medidas.txt"
