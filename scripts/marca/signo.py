import sys,re,glob,subprocess
from PIL import Image,ImageDraw,ImageFont
import io
R=sys.argv[1]
def piezas(cx,cy,u):
    P=[]
    for r in range(3):
        for c in range(3):
            x=cx+(c-1)*.68*u;y=cy+(r-1)*.68*u;s=-1 if (r+c)%2 else 1
            yb=y+s*.26*u
            P.append(f"M{x-.29*u:.2f} {yb:.2f}A{.29*u:.2f} {.52*u:.2f} 0 0 {1 if s>0 else 0} {x+.29*u:.2f} {yb:.2f}Z")
    return ''.join(P)
def vec(name,vp,size,cx,cy,u,fill='#FFFFFF',stroke=None,sw=0,note=''):
    st=f'''
        android:strokeColor="{stroke}"
        android:strokeWidth="{sw}"
        android:strokeLineJoin="round"''' if stroke else ''
    open(f'{R}/drawable/{name}.xml','w').write(f'''<?xml version="1.0" encoding="utf-8"?>
<!-- {note} -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="{size}dp"
    android:height="{size}dp"
    android:viewportWidth="{vp}"
    android:viewportHeight="{vp}">
    <path
        android:pathData="{piezas(cx,cy,u)}"
        android:fillColor="{fill}"{st} />
</vector>
''')
U=.58*72/1.94
n='el signo de Moody: un domo que sube y baja, nueve veces (scripts/marca/signo.py)'
vec('ic_launcher_mark',108,108,54,54,U,note=n)
vec('ic_launcher_mark_dark',108,108,54,54,U,'#141416',note=n+', en tinta para fondos claros')
vec('ic_launcher_monochrome',108,108,54,54,U,note=n+', capa de los iconos con tema')
vec('ic_launcher_foreground',108,108,54,54,U,note=n)
vec('ic_launcher_outline',108,108,54,54,U*.96,'#00000000','#FFFFFF',1.3,note=n+', solo el trazo')
vec('ic_launcher_outline_dark',108,108,54,54,U*.96,'#00000000','#141416',1.3,note=n+', solo el trazo, en tinta')
vec('ic_moody_mark',24,24,12,12,10.4,note=n)
vec('moody_notification',24,24,12,12,10.4,note=n+', para las notificaciones')
# la pantalla de arranque: 288dp, el signo mide lo que en la portada de un telefono de 360dp (48 %)
vec('ic_splash_mark',288,288,144,144,68,note=n+', en la pantalla de arranque')
# iconos de android 7 (sin capas): luz, signo y esquinas
bg=Image.open('/tmp/maq/icvis.png').convert('RGB')
def dib(px,redondo):
    k=4;S=px*k;im=bg.resize((S,S),Image.LANCZOS).convert('RGBA');d=ImageDraw.Draw(im);u=.58*S/1.94
    for r in range(3):
        for c in range(3):
            x=S/2+(c-1)*.68*u;y=S/2+(r-1)*.68*u;s=-1 if (r+c)%2 else 1;yb=y+s*.26*u
            box=[x-.29*u,yb-.52*u,x+.29*u,yb+.52*u]
            d.pieslice(box,180 if s>0 else 0,360 if s>0 else 180,fill='white')
    m=Image.new('L',(S,S),0);e=ImageDraw.Draw(m)
    if redondo:e.ellipse([0,0,S-1,S-1],fill=255)
    else:e.rounded_rectangle([0,0,S-1,S-1],S*.24,fill=255)
    im.putalpha(m);return im.resize((px,px),Image.LANCZOS)
for q,px in(('mdpi',48),('hdpi',72),('xhdpi',96),('xxhdpi',144),('xxxhdpi',192)):
    dib(px,0).save(f'{R}/mipmap-{q}/ic_launcher.png');dib(px,1).save(f'{R}/mipmap-{q}/ic_launcher_round.png')
dib(512,0).save('/tmp/maq/icono-final.png')
Image.open('/tmp/maq/icbg.png').convert('RGB').save(f'{R}/drawable-nodpi/icono_luz.webp',quality=82)
Image.open('/tmp/maq/luz.png').convert('RGB').save(f'{R}/drawable-nodpi/luz.webp',quality=80)
# los fondos claros llevan el signo en tinta
for f in glob.glob(f'{R}/mipmap-anydpi-v26/app_icon_*.xml'):
    s=open(f).read();b=f.split('app_icon_')[1]
    claro=re.search(r'white|yellow|sky|cream',b)
    if b.startswith('mark') and claro: s=s.replace('foreground android:drawable="@drawable/ic_launcher_mark"','foreground android:drawable="@drawable/ic_launcher_mark_dark"')
    if b.startswith('outline'): s=s.replace('foreground android:drawable="@drawable/ic_launcher_monochrome"','foreground android:drawable="@drawable/ic_launcher_outline"')
    open(f,'w').write(s)
for f in('ic_launcher','ic_launcher_round'):
    p=f'{R}/mipmap-anydpi-v26/{f}.xml';s=open(p).read();s=s.replace('@color/ic_launcher_background','@drawable/icono_luz');open(p,'w').write(s)
p=f'{R}/drawable-v26/ic_launcher.xml';s=open(p).read();open(p,'w').write(s.replace('@color/ic_launcher_background','@drawable/icono_luz'))
