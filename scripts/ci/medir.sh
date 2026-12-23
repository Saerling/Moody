#!/usr/bin/env bash
# mide el consumo y saca capturas de uno o varios APK en el mismo emulador y de la misma forma.
# uso: medir.sh SALIDA etiqueta=ruta.apk [etiqueta=ruta.apk ...]
set -u
OUT=$1; shift
mkdir -p "$OUT"
PKG=com.saerling.moody
adb root >/dev/null 2>&1; adb wait-for-device; sleep 3
HZ=$(adb shell getconf CLK_TCK | tr -d '\r'); HZ=${HZ:-100}

ui() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml "$OUT/ui.xml" >/dev/null 2>&1; }
shot() { adb exec-out screencap -p > "$OUT/$1.png"; ui; cp "$OUT/ui.xml" "$OUT/$1.xml" 2>/dev/null; echo "== $1: $(grep -o 'text="[^"]\+"' "$OUT/ui.xml" | sed 's/text=//' | tr '\n' ' ' | head -c 300)"; }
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
  adb uninstall $PKG >/dev/null 2>&1
  adb install -g "$APK" || continue
  adb shell cmd locale set-app-locales $PKG --user 0 --locales es-CO
  adb shell cmd package compile -m speed-profile -f $PKG >/dev/null 2>&1
  adb logcat -c
  nota apk_bytes "$(stat -c %s "$APK")"
  nota instalada_kb "$(adb shell du -s "$(adb shell pm path $PKG | head -1 | sed 's/package://;s#/base.apk##' | tr -d '\r')" | awk '{print $1}')"
  adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
  sleep 3; adb exec-out screencap -p > "$OUT/$TAG-apertura.png"
  sleep 17
  for i in $(seq 1 16); do
    ui
    if grep -qiE '(text|content-desc)="(Inicio|Home)"' "$OUT/ui.xml" && ! grep -qiE 'text="(Continuar|Continue|Siguiente|Next)"' "$OUT/ui.xml"; then break; fi
    adb exec-out screencap -p > "$OUT/$TAG-bienvenida-$i.png"
    if grep -q 'class="android.widget.EditText"' "$OUT/ui.xml"; then
      b=$(grep -o '<node[^>]*class="android.widget.EditText"[^>]*>' "$OUT/ui.xml" | head -1 | grep -o 'bounds="[^"]*"' | grep -oE '[0-9]+' | tr '\n' ' ')
      set -- $b "$@"; adb shell input tap $(( ($1+$3)/2 )) $(( ($2+$4)/2 )); shift 4
      sleep 1; adb shell input text Juan; adb shell input keyevent 4; sleep 1
    fi
    tap 'Continuar|Siguiente|Omitir|Empezar|Comenzar|Listo|Ahora no|Más tarde|Permitir|Aceptar|Saltar|Continue|Next|Skip|Get started|Done|Start|Not now|Later|Allow|OK' || adb shell input tap 540 1200
    sleep 4
  done
  sleep 25
  shot "$TAG-inicio"
  adb shell input swipe 540 1700 540 500 500; sleep 3; shot "$TAG-inicio2"
  adb shell input swipe 540 1700 540 500 500; sleep 3; shot "$TAG-inicio3"
  T=1 tap 'Buscar|Search' && sleep 8 && shot "$TAG-buscar"
  T=1 tap 'Tu biblioteca|Biblioteca|Your Library|Library' && sleep 6 && shot "$TAG-biblioteca"
  tap 'Listas de reproducción|Playlists|Listas' && sleep 5 && shot "$TAG-listas" && adb shell input keyevent 4 && sleep 2; ui
  T=1 tap 'Ajustes|Configuración|Settings' && sleep 5 && shot "$TAG-ajustes"
  adb shell input swipe 540 1700 540 500 500; sleep 2; shot "$TAG-ajustes2"
  T=1 tap 'Inicio|Home' && sleep 4
  # una canción de verdad: por enlace, igual en las dos versiones
  adb shell am start -a android.intent.action.VIEW -d "https://music.youtube.com/watch?v=dQw4w9WgXcQ" $PKG >/dev/null 2>&1
  sleep 15; shot "$TAG-cancion"
  if ! grep -qiE 'Pausar|Pause' "$OUT/ui.xml"; then adb shell input tap 400 2050; sleep 6; shot "$TAG-reproductor"; fi
  adb shell input keyevent 127; sleep 2
  adb shell input keyevent 3; sleep 2
  # arranque en frío: mediana de 7
  adb shell am force-stop $PKG; sleep 3
  for i in 1 2 3 4 5 6 7; do
    adb shell am start -W -n "$(adb shell cmd package resolve-activity --brief $PKG | tail -1 | tr -d '\r')" | tr -d '\r' | awk -F': ' '/TotalTime/{print $2}'
    sleep 5; adb shell am force-stop $PKG; sleep 2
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
  nota cpu_fondo_120s_ms "$(gasto 120)"
  nota memoria_fondo_kb "$(pss)"
  nota servicios "$(adb shell dumpsys activity services $PKG | grep -c 'ServiceRecord{')"
  nota trabajos "$(adb shell dumpsys jobscheduler | grep -c "JOB #.*$PKG")"
  nota alarmas "$(adb shell dumpsys alarm | grep -c "^ *[A-Z_]* #.*$PKG")"
  adb shell dumpsys jobscheduler $PKG > "$OUT/$TAG-trabajos.txt" 2>&1
  adb logcat -d > "$OUT/$TAG-registro.txt"
  nota cierres "$(grep -c 'FATAL EXCEPTION' "$OUT/$TAG-registro.txt")"
  grep -A25 'FATAL EXCEPTION' "$OUT/$TAG-registro.txt" | head -60
done
rm -f "$OUT/ui.xml" "$OUT/arr.txt"
echo; cat "$OUT/medidas.txt"
