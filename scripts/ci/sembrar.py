#!/usr/bin/env python3
"""datos de muestra, inventados, para medir y sacar capturas de Moody con una biblioteca puesta (solo en el emulador).
uso: sembrar.py archivos DIR   -> carátulas, audio y ajustes en DIR
     sembrar.py base moody.db  -> llena la base que la app ya creó"""
import math, os, random, sqlite3, struct, sys, time, wave, zlib

RAIZ = "file:///data/user/0/com.saerling.moody/files/muestra"
DISCOS = [("Tarde larga", "Marea Baja", (236, 92, 140), (60, 15, 56)), ("Calle vacía", "Lucía Prado", (241, 157, 98), (96, 24, 60)),
          ("Verano lento", "Los Faroles", (120, 170, 214), (28, 40, 92)), ("Casa de agua", "Nube Norte", (120, 196, 160), (18, 62, 66)),
          ("Domingo", "Ana Rivas", (232, 200, 120), (120, 52, 40)), ("Después del ruido", "Marea Baja", (170, 130, 220), (44, 20, 84))]
CANCIONES = [("Calle vacía", 1), ("Tarde larga", 0), ("Luz de cocina", 0), ("Volver a pie", 1), ("El último bus", 2), ("Verano lento", 2),
             ("Agua quieta", 3), ("Casa de agua", 3), ("Domingo", 4), ("Sin despertador", 4), ("Después del ruido", 5), ("Ventana abierta", 5),
             ("Mil balcones", 2), ("Dos cafés", 1), ("Ruta de siempre", 0), ("Mañana te cuento", 4)]


def png(ruta, a, b, lado=640):
    filas = bytearray()
    for y in range(lado):
        filas.append(0)
        for x in range(lado):
            d = min(1.0, math.hypot(x - lado * .7, y - lado * .25) / lado)
            filas += bytes(int(a[i] + (b[i] - a[i]) * d) for i in range(3))
    trozo = lambda t, d: struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d))
    open(ruta, "wb").write(b"\x89PNG\r\n\x1a\n" + trozo(b"IHDR", struct.pack(">IIBBBBB", lado, lado, 8, 2, 0, 0, 0)) + trozo(b"IDAT", zlib.compress(bytes(filas), 6)) + trozo(b"IEND", b""))


def archivos(d):
    os.makedirs(d, exist_ok=True)
    for i, (_, _, a, b) in enumerate(DISCOS): png(f"{d}/c{i}.png", a, b)
    seg = b"".join(struct.pack("<h", int(5000 * sum(math.sin(2 * math.pi * f * n / 22050) for f in (220, 277, 330)) / 3)) for n in range(22050))
    w = wave.open(f"{d}/tono.wav", "wb"); w.setnchannels(1); w.setsampwidth(2); w.setframerate(22050)
    w.writeframes(seg * 214); w.close()
    # el archivo de ajustes de DataStore (protobuf): solo lo que salta la bienvenida
    campo = lambda n, b: bytes([n << 3 | 2, len(b)]) + b
    pares = [("setupCompleted", b"\x08\x01"), ("isFirstRun", b"\x08\x00"), ("hideUpdateNotice", b"\x08\x01"), ("username", campo(5, b"Juan"))]
    open(f"{d}/settings.preferences_pb", "wb").write(b"".join(campo(1, campo(1, k.encode()) + campo(2, v)) for k, v in pares))


def base(ruta):
    db = sqlite3.connect(ruta); ahora = int(time.time() * 1000); dia = 86400000; azar = random.Random(7)
    def meter(tabla, **v):
        # lo obligatorio que no conozco va en cero, así sirve aunque la tabla tenga columnas nuevas
        for _, n, t, nn, defecto, _ in db.execute(f"PRAGMA table_info({tabla})"):
            if n not in v and nn and defecto is None: v[n] = 0 if "INT" in t else ""
        cols = {c[1] for c in db.execute(f"PRAGMA table_info({tabla})")}; v = {k: x for k, x in v.items() if k in cols}
        db.execute(f"INSERT OR REPLACE INTO {tabla} ({','.join('`' + k + '`' for k in v)}) VALUES ({','.join('?' * len(v))})", list(v.values()))
    artistas = list(dict.fromkeys(a for _, a, _, _ in DISCOS))
    for i, a in enumerate(artistas): meter("artist", id=f"LA{i}", name=a, thumbnailUrl=f"{RAIZ}/c{i}.png", lastUpdateTime=ahora, bookmarkedAt=ahora - i * dia, isLocal=1)
    for i, (t, a, _, _) in enumerate(DISCOS):
        meter("album", id=f"LB{i}", title=t, year=2024, thumbnailUrl=f"{RAIZ}/c{i}.png", songCount=3, duration=600, lastUpdateTime=ahora, bookmarkedAt=ahora - i * dia, inLibrary=ahora - i * dia, isLocal=1)
        meter("album_artist_map", albumId=f"LB{i}", artistId=f"LA{artistas.index(a)}", order=0)
    for i, (t, d) in enumerate(CANCIONES):
        meter("song", id=f"LS{i:02d}", title=t, duration=214, thumbnailUrl=f"{RAIZ}/c{d}.png", albumId=f"LB{d}", albumName=DISCOS[d][0], liked=int(i % 3 == 0), likedDate=ahora - i * dia,
              totalPlayTime=214000 * (20 - i), inLibrary=ahora - i * dia, isLocal=1, romanizeLyrics=1, localUri=f"{RAIZ}/tono.wav", isDownloaded=0)
        meter("song_artist_map", songId=f"LS{i:02d}", artistId=f"LA{artistas.index(DISCOS[d][1])}", position=0)
        meter("song_album_map", songId=f"LS{i:02d}", albumId=f"LB{d}", index=i)
    for i, n in enumerate(["Para caminar", "Noche en casa", "Trancones"]):
        meter("playlist", id=f"LP{i}", name=n, createdAt=ahora - i * dia, lastUpdateTime=ahora - i * dia, isEditable=1, bookmarkedAt=ahora - i * dia, isLocal=1)
        for p in range(6): db.execute("INSERT INTO playlist_song_map (playlistId, songId, position) VALUES (?,?,?)", (f"LP{i}", f"LS{(i * 4 + p) % 16:02d}", p))
    # seis horas y algo esta semana, y tres semanas antes para comparar
    n = 0
    for semana, veces in enumerate((104, 80, 92, 60)):
        for _ in range(veces):
            n += 1; meter("event", id=n, songId=f"LS{min(15, int(azar.expovariate(.25))):02d}", timestamp=ahora - 18000000 - semana * 7 * dia - azar.randrange(6 * dia), playTime=214000)
    db.commit(); db.execute("PRAGMA wal_checkpoint(TRUNCATE)"); db.close()


{"archivos": archivos, "base": base}[sys.argv[1]](sys.argv[2])
