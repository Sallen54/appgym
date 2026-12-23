"""Dibuja las figuras de los ejercicios de casa y escribe app/.../data/Posturas.kt.

    pip install shapely
    python herramientas/figuras_estiramientos.py            # reescribe Posturas.kt
    python herramientas/figuras_estiramientos.py vista.svg  # además, una hoja para verlas

Cada figura es una persona de lado hecha con tramos de grosor variable (muslo, pierna,
torso...) sobre un marco de 400 x 300. Las articulaciones se dan a mano; las
proporciones salen de la talla S, así en todas es la misma persona. Los dibujos son
propios: no copian los de ningún programa de ejercicios.
"""
import math
import os
import sys

from shapely.geometry import Point, Polygon, box
from shapely.geometry.polygon import orient
from shapely.ops import unary_union
from shapely import affinity

ANCHO, ALTO = 400, 300



def circulo(x, y, r):
    return Point(x, y).buffer(r, quad_segs=20)


def capsula(a, b):
    return unary_union([circulo(*a), circulo(*b)]).convex_hull


def curva(pts, n=12):
    """Catmull-Rom por los puntos (x, y, r)."""
    if len(pts) == 2:
        a, b = pts
        return [tuple(a[k] + (b[k] - a[k]) * i / n for k in range(3)) for i in range(n + 1)]
    ext = [tuple(2 * pts[0][k] - pts[1][k] for k in range(3))] + list(pts) + \
          [tuple(2 * pts[-1][k] - pts[-2][k] for k in range(3))]
    out = []
    for i in range(1, len(ext) - 2):
        p0, p1, p2, p3 = ext[i - 1:i + 3]
        for j in range(n):
            t = j / n
            q = []
            for k in range(3):
                q.append(0.5 * (2 * p1[k] + (p2[k] - p0[k]) * t + (2 * p0[k] - 5 * p1[k] + 4 * p2[k] - p3[k]) * t * t
                                + (-p0[k] + 3 * p1[k] - 3 * p2[k] + p3[k]) * t ** 3))
            q[2] = max(q[2], min(p1[2], p2[2]) * 0.9)
            out.append(tuple(q))
    out.append(tuple(pts[-1]))
    return out


def tramo(pts, n=12):
    c = curva(pts, n)
    return unary_union([capsula(c[i], c[i + 1]) for i in range(len(c) - 1)])


def redondea(g, r):
    """Suaviza esquinas hacia dentro y hacia fuera: las articulaciones dejan de verse a trozos."""
    return g.buffer(r).buffer(-2 * r).buffer(r)


def rellena(g, r):
    """Solo rellena los rincones (codo, tobillo, ingle)."""
    return g.buffer(r).buffer(-r)


def musculo(pts, lado, desde=0.1, hasta=0.9, grosor=0.55, separa=0.5, n=14):
    """Franja con forma de músculo pegada a un lado del tramo. lado: +1 izquierda del avance, -1 derecha."""
    c = curva(pts, n)
    largo = [0.0]
    for i in range(1, len(c)):
        largo.append(largo[-1] + math.dist(c[i][:2], c[i - 1][:2]))
    total = largo[-1]
    ps = []
    for i, (x, y, r) in enumerate(c):
        f = largo[i] / total
        if f < desde or f > hasta:
            continue
        a = c[max(i - 1, 0)]; b = c[min(i + 1, len(c) - 1)]
        dx, dy = b[0] - a[0], b[1] - a[1]
        m = math.hypot(dx, dy) or 1
        nx, ny = dy / m * lado, -dx / m * lado      # y hacia abajo: +1 = izquierda del avance
        t = (f - desde) / (hasta - desde)
        g = max(math.sin(math.pi * t), 0) ** 0.55
        ps.append((x + nx * r * separa, y + ny * r * separa, max(r * grosor * g, 0.4)))
    forma = unary_union([capsula(ps[i], ps[i + 1]) for i in range(len(ps) - 1)])
    return forma


def desde(p, largo, grados):
    """Punto a [largo] de p. 0 = derecha, 90 = arriba."""
    a = math.radians(grados)
    return (p[0] + largo * math.cos(a), p[1] - largo * math.sin(a))


class Persona:
    """Proporciones de una persona de talla S."""

    def __init__(self, S):
        self.S = S
        self.muslo, self.pierna = 0.245 * S, 0.243 * S
        self.brazo, self.antebrazo = 0.172 * S, 0.150 * S
        self.torso, self.cuello = 0.300 * S, 0.098 * S
        self.rcabeza = 0.060 * S

    # --- piezas -------------------------------------------------------
    def pts_muslo(self, cadera, rodilla, k=1.0):
        S = self.S
        mx = (cadera[0] * 0.62 + rodilla[0] * 0.38, cadera[1] * 0.62 + rodilla[1] * 0.38)
        return [(*cadera, 0.064 * S * k), (*mx, 0.056 * S * k), (*rodilla, 0.036 * S * k)]

    def pts_pierna(self, rodilla, tobillo, atras=0, k=1.0):
        """atras: hacia qué lado abulta el gemelo (+1 izquierda del avance rodilla->tobillo)."""
        S = self.S
        dx, dy = tobillo[0] - rodilla[0], tobillo[1] - rodilla[1]
        m = math.hypot(dx, dy)
        nx, ny = dy / m, -dx / m
        g = (rodilla[0] + dx * 0.32 + nx * 0.007 * S * atras, rodilla[1] + dy * 0.32 + ny * 0.007 * S * atras)
        h = (rodilla[0] + dx * 0.68 + nx * 0.003 * S * atras, rodilla[1] + dy * 0.68 + ny * 0.003 * S * atras)
        return [(*rodilla, 0.035 * S * k), (*g, 0.038 * S * k), (*h, 0.027 * S * k), (*tobillo, 0.020 * S * k)]

    def pie(self, tobillo, grados, espejo=False, k=1.0):
        """Pie de lado. grados: hacia dónde apuntan los dedos (0 = derecha). espejo: planta al otro lado."""
        S = self.S * k
        s = -1 if espejo else 1
        talon = circulo(-0.016 * S, s * 0.026 * S, 0.0235 * S)
        puente = circulo(0.045 * S, s * 0.024 * S, 0.0225 * S)
        dedos = circulo(0.098 * S, s * 0.0345 * S, 0.0150 * S)
        tob = circulo(0, 0, 0.0205 * S)
        f = unary_union([unary_union([talon, tob]).convex_hull, unary_union([talon, puente]).convex_hull,
                         unary_union([puente, dedos, talon]).convex_hull, unary_union([tob, puente]).convex_hull])
        f = affinity.rotate(f, -grados, origin=(0, 0))
        return affinity.translate(f, *tobillo)

    def pts_brazo(self, hombro, codo, k=1.0):
        S = self.S
        return [(*hombro, 0.036 * S * k), ((hombro[0] + codo[0]) / 2, (hombro[1] + codo[1]) / 2, 0.030 * S * k),
                (*codo, 0.0225 * S * k)]

    def pts_antebrazo(self, codo, muneca, k=1.0):
        S = self.S
        m = (codo[0] * 0.65 + muneca[0] * 0.35, codo[1] * 0.65 + muneca[1] * 0.35)
        return [(*codo, 0.0225 * S * k), (*m, 0.0245 * S * k), (*muneca, 0.0150 * S * k)]

    def mano(self, muneca, grados, k=1.0):
        S = self.S * k
        p1 = desde(muneca, 0.020 * S, grados)
        p2 = desde(muneca, 0.056 * S, grados)
        return unary_union([capsula((*muneca, 0.0145 * S), (*p1, 0.0190 * S)), capsula((*p1, 0.0190 * S), (*p2, 0.0125 * S))])

    def cabeza(self, centro, grados):
        """Cabeza de lado. grados: hacia dónde mira (0 = derecha, 90 = arriba). Devuelve piel y pelo."""
        S = self.S
        craneo = affinity.scale(circulo(-0.004 * S, -0.010 * S, 0.056 * S), 1.04, 1.0)
        cara = Polygon([(x * S, y * S) for x, y in
                        [(-0.012, -0.050), (0.040, -0.042), (0.052, -0.016), (0.050, 0.006), (0.052, 0.022),
                         (0.046, 0.040), (0.032, 0.056), (0.012, 0.052), (-0.016, 0.034), (-0.030, 0.010)]]).buffer(0.004 * S)
        nariz = Polygon([(x * S, y * S) for x, y in [(0.050, -0.010), (0.067, 0.009), (0.050, 0.016)]]).buffer(0.003 * S)
        cara = redondea(cara, 0.011 * S)
        piel = unary_union([craneo.intersection(box(-0.2 * S, -0.2 * S, 0.2 * S, 0.02 * S)), cara])
        piel = rellena(unary_union([piel, nariz]), 0.010 * S)
        casco = affinity.scale(circulo(-0.006 * S, -0.012 * S, 0.0605 * S), 1.05, 1.0)
        libre = Polygon([(x * S, y * S) for x, y in
                         [(0.036, -0.060), (0.028, -0.036), (0.012, -0.022), (0.006, 0.000), (-0.016, 0.012),
                          (-0.034, 0.044), (-0.02, 0.2), (0.2, 0.2), (0.2, -0.060)]]).buffer(0.004 * S)
        pelo = redondea(casco.difference(libre), 0.006 * S)
        oreja = affinity.scale(circulo(-0.006 * S, 0.004 * S, 0.0105 * S), 0.8, 1.1)
        pelo = pelo.difference(oreja.buffer(0.002 * S))
        piel = unary_union([piel, oreja])
        out = []
        for g in (piel, pelo):
            g = affinity.rotate(g, -grados, origin=(0, 0))
            out.append(affinity.translate(g, *centro))
        return out


def flecha(cx, cy, r, a0, a1, grosor=3.2, punta=8.5):
    """Flecha curva sobre un arco: de a0 a a1 grados (90 = arriba)."""
    n = 26
    sg = 1 if a1 > a0 else -1
    fin = a1 - sg * math.degrees(punta * 0.8 / r)
    arco = [desde((cx, cy), r, a0 + (fin - a0) * i / n) for i in range(n + 1)]
    linea = unary_union([capsula((*arco[i], grosor / 2), (*arco[i + 1], grosor / 2)) for i in range(n)])
    b = desde((cx, cy), r, fin)
    t = math.radians(fin + sg * 90)
    ux, uy = math.cos(t), -math.sin(t)
    p = Polygon([(b[0] + ux * punta, b[1] + uy * punta), (b[0] - uy * punta * .62, b[1] + ux * punta * .62),
                 (b[0] + uy * punta * .62, b[1] - ux * punta * .62)]).buffer(0.8)
    return unary_union([linea, p])


SUELO_Y = 262


class Figura:
    def __init__(self, S):
        self.p = Persona(S)
        self.S = S
        self.piezas = []          # [capa, forma]

    def pon(self, capa, forma, corte=0.0):
        """Añade una pieza encima. corte: hueco fino que deja sobre lo que tapa, para que se lea."""
        if corte > 0:
            hueco = forma.buffer(corte)
            for it in self.piezas:
                if it[0] not in ('SUELO', 'OBJETO', 'PARED'):
                    it[1] = it[1].difference(hueco)
        self.piezas.append([capa, forma])
        return forma

    def suelo(self, x0, x1, y=SUELO_Y):
        self.pon('SUELO', box(x0 + 5, y, x1 - 5, y + 3).buffer(4))

    def esterilla(self, x0, x1, y=SUELO_Y, fondo=15):
        """Esterilla vista un poco desde arriba, para las posturas de suelo."""
        self.pon('SUELO', Polygon([(x0 + 16, y - fondo * .55), (x1 - 16, y - fondo * .55), (x1, y + fondo * .45),
                                   (x0, y + fondo * .45)]).buffer(3).union(box(x0, y + fondo * .45, x1, y + fondo * .45 + 3).buffer(3)))

    def pierna(self, cadera, rodilla, tobillo, pie, espejo=False, atras=0, lejos=False, corto=0.70, corte=0.0,
               zona_muslo=None, zona_pierna=None, k=1.0):
        P = self.p
        piel, ropa = ('PIEL_LEJOS', 'ROPA_LEJOS') if lejos else ('PIEL', 'PANTALON')
        pm, pp = P.pts_muslo(cadera, rodilla, k), P.pts_pierna(rodilla, tobillo, atras, k)
        muslo, pierna = tramo(pm), tramo(pp)
        entera = rellena(unary_union([muslo, pierna, P.pie(tobillo, pie, espejo, k)]), 0.014 * self.S)
        self.pon(piel, entera, corte)
        # Pantalón corto: la parte alta del muslo, con el bajo recto.
        dx, dy = rodilla[0] - cadera[0], rodilla[1] - cadera[1]
        m = math.hypot(dx, dy)
        ux, uy = dx / m, dy / m
        fin = (cadera[0] + dx * corto, cadera[1] + dy * corto)
        L = 200
        medio = Polygon([(fin[0] - uy * L, fin[1] + ux * L), (fin[0] + uy * L, fin[1] - ux * L),
                         (fin[0] + uy * L - ux * 2 * L, fin[1] - ux * L - uy * 2 * L),
                         (fin[0] - uy * L - ux * 2 * L, fin[1] + ux * L - uy * 2 * L)])
        self.pon(ropa, muslo.buffer(0.012 * self.S).intersection(medio))
        for z, pts, forma in ((zona_muslo, pm, muslo), (zona_pierna, pp, pierna)):
            if z:
                self.pon('ZONA', musculo(pts, **z).intersection(forma.buffer(-0.004 * self.S)))
        return muslo, pierna

    def brazo(self, hombro, codo, muneca, mano, lejos=False, corte=0.0, manga=0.62):
        P = self.p
        piel, ropa = ('PIEL_LEJOS', 'ROPA_LEJOS') if lejos else ('PIEL', 'CAMISETA')
        pb = P.pts_brazo(hombro, codo)
        sup = tramo(pb)
        entero = rellena(unary_union([sup, tramo(P.pts_antebrazo(codo, muneca)), P.mano(muneca, mano)]), 0.014 * self.S)
        self.pon(piel, entero, corte)
        dx, dy = codo[0] - hombro[0], codo[1] - hombro[1]
        m = math.hypot(dx, dy); ux, uy = dx / m, dy / m
        fin = (hombro[0] + dx * manga, hombro[1] + dy * manga)
        L = 200
        medio = Polygon([(fin[0] - uy * L, fin[1] + ux * L), (fin[0] + uy * L, fin[1] - ux * L),
                         (fin[0] + uy * L - ux * 2 * L, fin[1] - ux * L - uy * 2 * L),
                         (fin[0] - uy * L - ux * 2 * L, fin[1] + ux * L - uy * 2 * L)])
        self.pon(ropa, sup.buffer(0.010 * self.S).intersection(medio))
        return sup

    def torso(self, pts, zona=None, corte=0.0, cintura=0.27):
        """pts: de cadera a hombro, con radios relativos a S. cintura: hasta dónde sube el pantalón."""
        q = [(x, y, r * self.S) for x, y, r in pts]
        forma = tramo(q)
        self.pon('CAMISETA', forma, corte)
        c = curva(q)
        largo = [0.0]
        for i in range(1, len(c)):
            largo.append(largo[-1] + math.dist(c[i][:2], c[i - 1][:2]))
        i = next(k for k, l in enumerate(largo) if l >= cintura * largo[-1])
        dx, dy = c[i + 1][0] - c[i - 1][0], c[i + 1][1] - c[i - 1][1]
        m = math.hypot(dx, dy); ux, uy = dx / m, dy / m
        L = 60
        abajo = Polygon([(c[i][0] - uy * L, c[i][1] + ux * L), (c[i][0] + uy * L, c[i][1] - ux * L),
                         (c[i][0] + uy * L - ux * 1.2 * L, c[i][1] - ux * L - uy * 1.2 * L),
                         (c[i][0] - uy * L - ux * 1.2 * L, c[i][1] + ux * L - uy * 1.2 * L)])
        baja = unary_union([capsula(c[k], c[k + 1]) for k in range(i + 1)]).buffer(0.4)
        self.pon('PANTALON', baja.intersection(abajo))
        if zona:
            self.pon('ZONA', musculo(q, **zona).intersection(forma.buffer(-0.004 * self.S)))
        return forma

    def cuello_y_cabeza(self, base, centro, mira, corte=0.0):
        S = self.S
        cuello = capsula((*base, 0.030 * S), (*centro, 0.030 * S))
        cara, pelo = self.p.cabeza(centro, mira)
        self.pon('PIEL', rellena(unary_union([cuello, cara]), 0.010 * S), corte)
        self.pon('PELO', pelo)
        # Cuello de la camiseta: une hombro y nuca sin dejar un bulto.
        dx, dy = centro[0] - base[0], centro[1] - base[1]
        self.pon('CAMISETA', capsula((*base, 0.047 * S), (base[0] + dx * .34, base[1] + dy * .34, 0.0325 * S)))



def encuadra(figuras, margen=12, maximo=1.16):
    """Agranda y centra en el marco. Varias figuras se mueven juntas: así el cuerpo no salta entre una y otra."""
    x0, y0, x1, y1 = unary_union([g for f in figuras for _, g in f.piezas]).bounds
    e = min((ANCHO - 2 * margen) / (x1 - x0), (ALTO - 2 * margen) / (y1 - y0), maximo)
    for f in figuras:
        for it in f.piezas:
            g = affinity.scale(it[1], e, e, origin=(0, 0))
            it[1] = affinity.translate(g, ANCHO / 2 - e * (x0 + x1) / 2, ALTO / 2 - e * (y0 + y1) / 2)
    return figuras


def pose_nino():
    f = Figura(330); S = f.S; P = f.p
    f.esterilla(44, 366)
    rod = (212, SUELO_Y - 0.036 * S)
    tob = (212 - P.pierna, SUELO_Y - 0.024 * S)
    cad = (rod[0] - 76, rod[1] - 27)
    hom = (238, 208)
    f.brazo((hom[0] + 6, hom[1] + 2), (290, 230), (334, SUELO_Y - 13), -4, lejos=True)
    f.pierna(cad, rod, tob, 178, espejo=True, atras=0)
    f.torso([(cad[0] - 1, cad[1] - 3, .070), (cad[0] + 26, cad[1] - 31, .066), (cad[0] + 68, cad[1] - 36, .070), (hom[0], hom[1], .052)],
            zona=dict(lado=1, desde=.03, hasta=.74, grosor=.50, separa=.46), corte=1.6)
    f.cuello_y_cabeza((hom[0] + 6, hom[1] + 4), (hom[0] + 35, hom[1] + 25), -70)
    f.brazo(hom, (288, 238), (336, SUELO_Y - 6), -2, corte=1.6)
    return f


def pose_sauce():
    f = Figura(330); S = f.S; P = f.p
    y = 256
    f.esterilla(56, 366, y + 4, fondo=30)
    cad = (128, y - 0.066 * S)
    rod = desde(cad, P.muslo, -6)
    tob = desde(rod, P.pierna, -4)
    f.pierna(cad, rod, tob, 80, espejo=True, atras=-1, corto=.60,
             zona_muslo=dict(lado=-1, desde=.20, hasta=1.0, grosor=.42, separa=.48),
             zona_pierna=dict(lado=-1, desde=.0, hasta=.62, grosor=.38, separa=.5))
    hom = (222, 170)
    f.brazo((hom[0] + 4, hom[1] + 2), (268, 200), (304, 222), -18, lejos=True)
    f.torso([(cad[0] - 2, cad[1] - 4, .072), (cad[0] + 10, cad[1] - 48, .063), (cad[0] + 50, cad[1] - 72, .068), (hom[0], hom[1], .052)],
            zona=dict(lado=1, desde=.05, hasta=.80, grosor=.46, separa=.48), corte=1.6)
    f.cuello_y_cabeza((hom[0] + 6, hom[1] + 2), (hom[0] + 36, hom[1] + 18), -52)
    # Pierna doblada, la que queda del lado de quien mira: rodilla al suelo y pie contra el otro muslo.
    rc = (106, y + 1); tc = (178, y + 7)
    pierna = unary_union([tramo([(*rc, .040 * S), (rc[0] + 24, rc[1] + 1, .039 * S), (rc[0] + 50, rc[1] + 4, .028 * S), (*tc, .021 * S)]),
                          capsula((tc[0] - 4, tc[1], .023 * S), (tc[0] + 20, tc[1] - 3, .021 * S)),
                          capsula((tc[0] + 20, tc[1] - 3, .021 * S), (tc[0] + 37, tc[1] - 8, .013 * S))])
    f.pon('PIEL', pierna, 1.6)
    f.pon('PANTALON', tramo([(134, y - 13, .056 * S), (118, y - 5, .053 * S), (106, y + 1, .043 * S)]), 1.6)
    f.brazo(hom, (270, 206), (309, 220), 4, corte=1.6)
    return f


def pose_piramidal():
    f = Figura(330); S = f.S; P = f.p
    f.esterilla(26, 376)
    y = SUELO_Y - 0.060 * S
    cad = (208, y)
    f.pierna(cad, desde(cad, P.muslo, -1), desde(desde(cad, P.muslo, -1), P.pierna, -5), 86, espejo=True, atras=-1, lejos=True)
    hom = (cad[0] - P.torso + 4, y + 2)
    f.torso([(cad[0], y, .066), (cad[0] - 46, y + 2, .058), (hom[0] + 18, y - 1, .066), (hom[0], y + 2, .050)])
    f.cuello_y_cabeza((hom[0] - 2, y + 4), (hom[0] - 34, y + 2), 90)
    rod = desde(cad, P.muslo, 114)
    tob = desde(rod, P.pierna, -12)
    f.pierna(cad, rod, tob, 44, espejo=True, atras=-1, corte=1.6)
    muslo = tramo(P.pts_muslo(cad, rod))
    f.pon('ZONA', tramo([(cad[0] + 2, cad[1] + 11, 2), (cad[0] + 9, cad[1] + 4, 7.5), (cad[0] + 9, cad[1] - 14, 8.5), (cad[0] - 1, cad[1] - 34, 2)]).intersection(muslo.buffer(-1.2)))
    f.brazo((hom[0] + 6, y - 4), (hom[0] + 40, y - 52), (rod[0] - 14, rod[1] - 2), 20, corte=1.6)
    f.pon('FLECHA', flecha(rod[0] + 4, rod[1] + 8, 37, 62, 128))
    return f


def pose_ciatico():
    f = Figura(330); S = f.S; P = f.p
    f.esterilla(50, 372)
    cad = (138, SUELO_Y - 0.064 * S)
    rod = desde(cad, P.muslo, -5)
    tob = desde(rod, P.pierna, -3)
    f.pierna(cad, rod, tob, 90, espejo=True, atras=-1)
    hom = (140, 148)
    esp = [(cad[0] - 1, cad[1] - 4, .069), (cad[0] - 18, cad[1] - 42, .057), (cad[0] - 17, cad[1] - 74, .065), (hom[0], hom[1], .050)]
    f.torso(esp, corte=1.6)
    f.cuello_y_cabeza((hom[0] + 3, hom[1] + 1), (hom[0] + 32, hom[1] + 2), -62)
    # El nervio: una línea fina de la zona lumbar al talón.
    nervio = [(cad[0] - 32, cad[1] - 52), (cad[0] - 24, cad[1] - 14), (cad[0] + 12, cad[1] + 11), (rod[0], rod[1] + 5), (rod[0] + 34, rod[1] + 6), (tob[0] - 4, tob[1] + 3)]
    f.pon('ZONA', tramo([(a, b, 2.7) for a, b in nervio]))
    f.brazo((hom[0] - 5, hom[1] + 6), (106, 196), (88, SUELO_Y - 16), 268, corte=1.6)
    f.pon('FLECHA', flecha(hom[0] + 2, hom[1] + 12, 62, 84, 30))
    return f


def pose_cuadriceps():
    f = Figura(262); S = f.S; P = f.p
    y = 284
    f.suelo(112, 300, y)
    f.pon('OBJETO', box(290, 26, 296, y - 5).buffer(1.5))
    cad = (194, y - 0.049 * S - P.pierna - P.muslo)
    rl = desde(cad, P.muslo, -88); tl = desde(rl, P.pierna, -91)
    f.pierna(cad, rl, tl, 0, atras=-1, lejos=True)
    hom = (197, cad[1] - P.torso)
    f.brazo((hom[0] + 2, hom[1] + 6), (240, hom[1] + 26), (281, hom[1] + 16), 84, lejos=True)
    f.torso([(cad[0], cad[1], .067), (cad[0] + 3, cad[1] - 40, .057), (hom[0] + 1, hom[1] + 18, .066), (hom[0], hom[1] + 3, .048)])
    f.cuello_y_cabeza((hom[0], hom[1]), (hom[0] + 5, hom[1] - 0.098 * S), 0)
    rod = desde(cad, P.muslo, -91)
    tob = desde(rod, P.pierna, 124)
    f.pierna(cad, rod, tob, 152, atras=-1, corte=1.5,
             zona_muslo=dict(lado=1, desde=.08, hasta=1.0, grosor=.50, separa=.44))
    f.brazo((hom[0] - 3, hom[1] + 6), (164, hom[1] + 44), (tob[0] - 9, tob[1] - 24), 268, corte=1.5)
    return f


def pose_femoral():
    f = Figura(296); S = f.S; P = f.p
    y = 274
    f.suelo(66, 350, y)
    sy = y - 0.243 * S - 0.049 * S + 6        # altura del asiento
    # Silla
    f.pon('OBJETO', unary_union([box(92, sy + 14, 178, sy + 22).buffer(2), capsula((98, sy + 20, 3.2), (92, y - 6, 3.0)),
                                 capsula((170, sy + 20, 3.2), (176, y - 6, 3.0)), capsula((94, sy + 16, 3.6), (84, sy - 84, 3.2)),
                                 capsula((85, sy - 74, 6), (88, sy - 44, 6))]))
    cad = (160, sy - 5)
    rl = (cad[0] + 66, cad[1] - 4); tl = (rl[0] - 8, y - 0.049 * S)
    f.pierna(cad, rl, tl, 0, atras=-1, lejos=True)
    ang = -math.degrees(math.asin((y - 0.036 * S - cad[1]) / (P.muslo + P.pierna)))
    rod = desde(cad, P.muslo, ang); tob = desde(rod, P.pierna, ang)
    hom = desde(cad, P.torso, 58)
    f.pierna(cad, rod, tob, ang + 84, espejo=True, atras=-1,
             zona_muslo=dict(lado=-1, desde=.10, hasta=1.0, grosor=.46, separa=.46))
    f.torso([(cad[0] - 1, cad[1] - 2, .070), (*desde(cad, P.torso * .42, 62), .058), (*desde(cad, P.torso * .80, 60), .066), (*hom, .050)], corte=1.6)
    f.cuello_y_cabeza(hom, desde(hom, 0.100 * S, 48), -22)
    f.brazo((hom[0] - 2, hom[1] + 4), (hom[0] - 40, hom[1] + 34), (cad[0] + 6, cad[1] - 26), -30, corte=1.6)
    return f


def pose_cuclillas():
    f = Figura(340); S = f.S; P = f.p
    y = 278
    f.suelo(116, 312, y)
    tob = (206, y - 0.049 * S)
    rod = desde(tob, P.pierna, 56)
    cad = desde(rod, P.muslo, 207)
    f.pierna((cad[0] + 8, cad[1] + 4), (rod[0] + 8, rod[1] + 5), (tob[0] + 14, tob[1] - 1), 0, atras=-1, lejos=True)
    hom = (222, 118)
    f.torso([(cad[0], cad[1] - 2, .070), (cad[0] - 2, cad[1] - 48, .062), (cad[0] + 20, cad[1] - 88, .068), (*hom, .052)],
            zona=dict(lado=1, desde=.03, hasta=.93, grosor=.48, separa=.48))
    f.cuello_y_cabeza((hom[0] + 4, hom[1]), (hom[0] + 33, hom[1] + 16), -50)
    f.pierna(cad, rod, tob, 0, atras=-1, corte=1.6)
    f.brazo((hom[0], hom[1] + 5), (hom[0] + 50, hom[1] + 36), (hom[0] + 34, hom[1] + 84), 232, corte=1.6)
    return f


def pose_flexion():
    f = Figura(292); S = f.S; P = f.p
    y = 284
    f.suelo(112, 292, y)
    tob = (176, y - 0.049 * S)
    rod = desde(tob, P.pierna, 92); cad = desde(rod, P.muslo, 95)
    f.pierna((cad[0] + 5, cad[1]), (rod[0] + 8, rod[1]), (tob[0] + 11, tob[1]), 0, atras=-1, lejos=True)
    hom = (240, 164)
    f.brazo((hom[0], hom[1] + 2), (234, 211), (216, 250), 250, lejos=True)
    f.pierna(cad, rod, tob, 0, atras=-1,
             zona_muslo=dict(lado=-1, desde=.16, hasta=1.0, grosor=.46, separa=.46), zona_pierna=dict(lado=-1, desde=.02, hasta=.70, grosor=.40, separa=.5))
    f.torso([(cad[0] + 2, cad[1] + 1, .069), (cad[0] + 34, cad[1] - 11, .059), (cad[0] + 62, cad[1] + 14, .066), (*hom, .050)], corte=1.6)
    f.cuello_y_cabeza((hom[0] + 2, hom[1] + 4), (hom[0] + 17, hom[1] + 34), -104)
    f.brazo((hom[0] - 5, hom[1] + 4), (222, 212), (203, 252), 246, corte=1.6)
    return f


def pose_pared():
    """Vista desde encima de la cabeza: piernas en V sobre la pared y brazos en cruz."""
    f = Figura(290); S = f.S
    cx = 200
    linea = 152
    f.pon('PARED', box(44, 12, 356, linea).buffer(4))
    f.pon('OBJETO', box(42, linea - 2, 358, linea + 1).buffer(1.5))
    f.pon('SUELO', box(cx - 42, linea + 8, cx + 42, 291).buffer(4))
    cy = linea + 14
    hy = cy + 0.270 * S
    cortos, zonas = [], []
    for s in (-1, 1):
        h = (cx + s * 0.050 * S, cy - 2)
        r = desde(h, 0.225 * S, 90 - s * 25); t = desde(r, 0.225 * S, 90 - s * 24)
        muslo = [(*h, .060 * S), (h[0] * .6 + r[0] * .4, h[1] * .6 + r[1] * .4, .053 * S), (*r, .035 * S)]
        gem = [(*r, .034 * S), (r[0] * .68 + t[0] * .32, r[1] * .68 + t[1] * .32, .037 * S), (*t, .020 * S)]
        pie = unary_union([capsula((*t, .021 * S), (*desde(t, 0.030 * S, 90 - s * 34), .024 * S)), capsula((*desde(t, 0.030 * S, 90 - s * 34), .024 * S), (*desde(t, 0.066 * S, 90 - s * 48), .017 * S))])
        f.pon('PIEL', unary_union([tramo(muslo), tramo(gem), pie]))
        fin = desde(h, 0.225 * S * .50, 90 - s * 25)
        a = math.radians(90 - s * 25); ux, uy = math.cos(a), -math.sin(a); L = 120
        medio = Polygon([(fin[0] - uy * L, fin[1] + ux * L), (fin[0] + uy * L, fin[1] - ux * L), (fin[0] + uy * L - ux * L, fin[1] - ux * L - uy * L), (fin[0] - uy * L - ux * L, fin[1] + ux * L - uy * L)])
        cortos.append(tramo(muslo).buffer(.009 * S).intersection(medio))
        zonas.append(musculo(muslo, lado=s, desde=.18, hasta=1.0, grosor=.44, separa=.46).intersection(tramo(muslo).buffer(-1)))
    for s in (-1, 1):
        ho = (cx + s * 0.098 * S, hy - 5); co = desde(ho, 0.172 * S, 90 - s * 97); mu = desde(co, 0.150 * S, 90 - s * 94)
        f.brazo(ho, co, mu, 90 - s * 90)
    w = .112 * S
    torso = Polygon([(cx - .094 * S, cy + 2), (cx - .080 * S, cy + .10 * S), (cx - w, hy - .025 * S), (cx - .07 * S, hy + .020 * S), (cx + .07 * S, hy + .020 * S), (cx + w, hy - .025 * S), (cx + .080 * S, cy + .10 * S), (cx + .094 * S, cy + 2)]).buffer(6).buffer(-5)
    f.pon('CAMISETA', torso)
    pelvis = Polygon([(cx - .104 * S, cy - 6), (cx + .104 * S, cy - 6), (cx + .097 * S, cy + .056 * S), (cx - .097 * S, cy + .056 * S)]).buffer(1)
    f.pon('PANTALON', rellena(unary_union(cortos + [pelvis]), 5))
    f.pon('ZONA', unary_union(zonas))
    cab = (cx, hy + 0.082 * S)
    f.pon('PIEL', affinity.scale(circulo(*cab, .052 * S), 1, 1.16), 1.6)
    casco = affinity.scale(circulo(cab[0], cab[1] + 1, .0555 * S), 1, 1.16)
    f.pon('PELO', casco.difference(affinity.scale(circulo(cab[0], cab[1] - .030 * S, .050 * S), 1, 1)))
    return f


def de_pie(f, x, y):
    """Piernas rectas de lado, sobre el suelo en [y]. Devuelve la cadera."""
    P, S = f.p, f.S
    cad = (x, y - 0.049 * S - P.pierna - P.muslo)
    for dx, lejos in ((7, True), (0, False)):
        rod = desde((cad[0] + dx, cad[1]), P.muslo, -89)
        f.pierna((cad[0] + dx, cad[1]), rod, desde(rod, P.pierna, -91), 0, atras=-1, lejos=lejos)
    return cad


PECHO = dict(lado=-1, desde=.60, hasta=1.0, grosor=.50, separa=.46)


def pose_respirar():
    f = Figura(262); P = f.p
    y = 284
    f.suelo(120, 280, y)
    cad = de_pie(f, 196, y)
    hom = (cad[0] - 3, cad[1] - P.torso)
    f.torso([(*cad, .067), (cad[0] + 6, cad[1] - 38, .057), (hom[0] + 9, hom[1] + 24, .071), (hom[0] + 1, hom[1] + 3, .049)],
            zona=PECHO)
    f.cuello_y_cabeza((hom[0], hom[1] + 1), (hom[0] + 5, hom[1] - 0.098 * f.S), 14)
    f.brazo((hom[0] - 4, hom[1] + 8), (hom[0] - 19, hom[1] + 51), (hom[0] - 20, hom[1] + 90), 264, corte=1.5)
    f.pon('FLECHA', flecha(hom[0] + 2, hom[1] + 22, 44, 128, 186))
    return f


def pose_palo():
    f = Figura(262); P = f.p
    y = 284
    f.suelo(120, 280, y)
    cad = de_pie(f, 206, y)
    hom = (cad[0] - 1, cad[1] - P.torso)
    h = (hom[0] - 3, hom[1] + 8)
    codo = desde(h, P.brazo, 229); mun = desde(codo, P.antebrazo, 223); mano = desde(mun, 0.040 * f.S, 223)
    f.brazo((h[0] + 8, h[1] + 1), (codo[0] + 11, codo[1] + 2), (mun[0] + 13, mun[1] - 7), 223, lejos=True)
    # De lado un palo sería un punto: se gira para que se vea que lo hay.
    f.pon('PALO', capsula((*desde(mano, 27, 135), 4.2), (*desde(mano, 27, -45), 4.2)))
    f.torso([(*cad, .067), (cad[0] + 5, cad[1] - 38, .057), (hom[0] + 7, hom[1] + 24, .070), (hom[0], hom[1] + 3, .049)],
            zona=PECHO)
    f.cuello_y_cabeza((hom[0], hom[1] + 1), (hom[0] + 5, hom[1] - 0.098 * f.S), 4)
    f.brazo(h, codo, mun, 223, corte=1.5)
    f.pon('FLECHA', flecha(h[0], h[1], P.brazo + P.antebrazo + 34, 262, 238))
    return f


def pose_manos():
    """De espaldas y de cintura para arriba: una mano por encima del hombro y otra por debajo."""
    f = Figura(430); S = f.S
    f.pon('PANTALON', Polygon([(160, 236), (240, 236), (246, 292), (154, 292)]))
    f.pon('PIEL', capsula((200, 100, 14), (200, 132, 16)))
    f.pon('CAMISETA', Polygon([(150, 134), (178, 124), (222, 124), (250, 134), (249, 176), (239, 226), (242, 246), (158, 246),
                               (161, 226), (151, 176)]).buffer(6).buffer(-3))
    f.pon('PIEL', unary_union([affinity.scale(circulo(cx, 76, 6), .7, 1.1) for cx in (172, 228)]))
    f.pon('PELO', affinity.scale(circulo(200, 70, 28), 1, 1.16))
    # Brazo de arriba: codo al techo y antebrazo por detrás de la cabeza.
    a = ((158, 144), (131, 74), (177, 116))
    f.brazo(*a, 312, corte=2.2)
    f.pon('ZONA', musculo(f.p.pts_brazo(*a[:2]), lado=-1, desde=.05, hasta=.95, grosor=.46, separa=.44))
    b = ((244, 146), (272, 214), (226, 176))
    f.brazo(*b, 138, corte=2.2)
    f.pon('ZONA', musculo(f.p.pts_brazo(*b[:2]), lado=1, desde=-.05, hasta=.80, grosor=.52, separa=.34))
    return f


# ---------------------------------------------------------------------------
#  Con banda elástica
#
#  Son ejercicios y no posturas: cada uno tiene dos dibujos, el principio (fin=False) y el
#  final (fin=True), y la app pasa de uno a otro al ritmo de una repetición.
# ---------------------------------------------------------------------------

def recta(x0, y0, x1, y1, punta=9):
    """Flecha recta."""
    d = math.hypot(x1 - x0, y1 - y0); ux, uy = (x1 - x0) / d, (y1 - y0) / d
    b = (x1 - ux * punta, y1 - uy * punta)
    return unary_union([capsula((x0, y0, 1.6), (*b, 1.6)),
                        Polygon([(x1, y1), (b[0] - uy * punta * .62, b[1] + ux * punta * .62),
                                 (b[0] + uy * punta * .62, b[1] - ux * punta * .62)]).buffer(.8)])


def cinta(a, b, grosor=2.5):
    """Un tramo de banda tensa."""
    return capsula((*a, grosor), (*b, grosor))


def busto(f, de_frente, entero=False):
    """De frente o de espaldas, con S = 400. Hombros en (150, 142) y (250, 142). entero: con piernas."""
    P, S = f.p, f.S
    if entero:
        piel, cortos = [], [Polygon([(160, 236), (240, 236), (246, 262), (154, 262)]).buffer(2)]
        for s in (-1, 1):
            cad, rod, tob = (200 + s * 22, 250), (200 + s * 29, 343), (200 + s * 33, 437)
            muslo = tramo(P.pts_muslo(cad, rod, .92))
            piel += [muslo, tramo(P.pts_pierna(rod, tob, 0, .95)),
                     capsula((tob[0], tob[1] + 2, 8), (tob[0] + s * 5, tob[1] + 13, 10))]
            cortos.append(muslo.buffer(.010 * S).intersection(box(0, 200, 400, 306)))
        f.pon('PIEL', rellena(unary_union(piel), 4))
        f.pon('PANTALON', rellena(unary_union(cortos), 4))
    else:
        f.pon('PANTALON', Polygon([(160, 236), (240, 236), (246, 292), (154, 292)]))
    f.pon('PIEL', capsula((200, 100, 14), (200, 132, 16)))
    f.pon('CAMISETA', Polygon([(150, 134), (178, 124), (222, 124), (250, 134), (249, 176), (239, 226), (242, 246), (158, 246),
                               (161, 226), (151, 176)]).buffer(6).buffer(-3))
    orejas = unary_union([affinity.scale(circulo(cx, 76, 6), .7, 1.1) for cx in (172, 228)])
    if de_frente:
        f.pon('PIEL', unary_union([affinity.scale(circulo(200, 73, 26), 1, 1.2), orejas]))
        casco = affinity.scale(circulo(200, 68, 28.5), 1, 1.14)
        f.pon('PELO', casco.difference(affinity.scale(circulo(200, 86, 29), .93, 1.1)))
    else:
        f.pon('PIEL', orejas)
        f.pon('PELO', affinity.scale(circulo(200, 70, 28), 1, 1.16))


def pose_jalon(fin):
    f = Figura(296); S = f.S; P = f.p
    y = 280
    f.suelo(70, 336, y)
    sy = y - 0.243 * S - 0.049 * S + 6
    f.pon('OBJETO', unary_union([box(104, sy + 14, 196, sy + 22).buffer(2), capsula((112, sy + 20, 3.2), (106, y - 6, 3.0)),
                                 capsula((188, sy + 20, 3.2), (194, y - 6, 3.0))]))
    cad = (152, sy - 5)
    for d, lejos in ((8, True), (0, False)):
        rod = (cad[0] + 70 + d, cad[1] - 2)
        f.pierna((cad[0] + d, cad[1]), rod, (rod[0] - 4, y - 0.049 * S), 0, atras=-1, lejos=lejos, corte=0 if lejos else 1.5)
    hom = (cad[0] - 5, cad[1] - P.torso)
    f.pon('OBJETO', box(312, 10, 318, y - 5).buffer(1.5))
    arriba = (313, 20)
    if fin:
        codo, mun, mano = (hom[0] + 3, hom[1] + 58), (hom[0] + 37, hom[1] + 19), 74
        lejos = ((hom[0] + 13, hom[1] + 54), (hom[0] + 44, hom[1] + 15))
    else:
        codo = desde((hom[0], hom[1] + 5), P.brazo, 34); mun = desde(codo, P.antebrazo, 36); mano = 36
        lejos = ((codo[0] + 5, codo[1] + 8), (mun[0] + 6, mun[1] + 8))
    f.pon('BANDA', cinta(desde(mun, .035 * S, mano), arriba, 2.4))
    f.brazo((hom[0] + 6, hom[1] + 6), *lejos, mano, lejos=True)
    f.torso([(cad[0], cad[1] - 2, .069), (cad[0] - 1, cad[1] - 38, .058), (hom[0] - 1, hom[1] + 22, .068), (hom[0], hom[1] + 3, .049)],
            zona=dict(lado=1, desde=.34, hasta=.98, grosor=.50, separa=.46))
    f.cuello_y_cabeza((hom[0], hom[1] + 1), (hom[0] + 7, hom[1] - 0.098 * S), 8)
    f.brazo((hom[0] - 2, hom[1] + 8), codo, mun, mano, corte=1.6)
    f.pon('FLECHA', recta(268, 78, 236, 104))
    return f


def pose_remo(fin):
    f = Figura(262); P = f.p
    y = 284
    f.suelo(104, 326, y)
    cad = de_pie(f, 170, y)
    hom = (cad[0] - 2, cad[1] - P.torso)
    h = (hom[0] - 1, hom[1] + 9)
    f.pon('OBJETO', box(312, 26, 318, y - 5).buffer(1.5))
    if fin:
        codo = desde(h, P.brazo, 216); mun = desde(codo, P.antebrazo, -6)
        lejos = ((codo[0] + 9, codo[1] - 2), (mun[0] + 9, mun[1] - 3))
    else:
        codo = desde(h, P.brazo, -30); mun = desde(codo, P.antebrazo, -16)
        lejos = ((codo[0] + 6, codo[1] - 4), (mun[0] + 6, mun[1] - 4))
    f.pon('BANDA', cinta(desde(mun, .03 * f.S, 0), (313, hom[1] + 40), 2.3))
    f.brazo((h[0] + 6, h[1]), *lejos, -4, lejos=True)
    f.torso([(*cad, .067), (cad[0] + 4, cad[1] - 38, .057), (hom[0] + 5, hom[1] + 22, .069), (hom[0], hom[1] + 3, .049)],
            zona=dict(lado=1, desde=.36, hasta=.98, grosor=.54, separa=.46))
    f.cuello_y_cabeza((hom[0], hom[1] + 1), (hom[0] + 5, hom[1] - 0.098 * f.S), 2)
    f.brazo(h, codo, mun, -4, corte=1.5)
    f.pon('FLECHA', recta(284, hom[1] + 70, 244, hom[1] + 70))
    return f


def pose_aperturas(fin):
    f = Figura(400)
    busto(f, True)
    for s in (-1, 1):
        h = (200 + s * 46, 143)
        if fin:
            c = (200 + s * 112, 146); m = (200 + s * 168, 141)
            f.brazo(h, c, m, 2 if s > 0 else 178, corte=2.0)
            f.pon('ZONA', musculo(f.p.pts_brazo(h, c), lado=s, desde=-.10, hasta=.62, grosor=.56, separa=.30))
        else:
            # Los brazos vienen hacia quien mira: se ven de punta.
            f.pon('CAMISETA', capsula((200 + s * 48, 144, 16.5), (200 + s * 44, 154, 16)), 2.0)
            f.pon('PIEL_LEJOS', capsula((200 + s * 43, 157, 13), (200 + s * 38, 168, 12.5)), 1.6)
            f.pon('PIEL', capsula((200 + s * 38, 170, 12), (200 + s * 33, 172, 12)), 1.6)
        f.pon('FLECHA', recta(200 + s * 122, 108, 200 + s * 166, 108))
    if fin:
        f.pon('BANDA', unary_union([cinta((24, 141), (200, 156)), cinta((200, 156), (376, 141))]))
    else:
        f.pon('BANDA', cinta((164, 172), (236, 172)))
        for s in (-1, 1):       # los dedos, por encima de la banda
            f.pon('PIEL', capsula((200 + s * 34, 166, 5.5), (200 + s * 34, 177, 5.5)))
    return f


def pose_elevacion(fin):
    f = Figura(400)
    f.suelo(110, 290, 452)
    busto(f, True, entero=True)
    f.pon('BANDA', cinta((160, 450), (240, 450), 3))
    for s in (-1, 1):
        h = (200 + s * 46, 143)
        if fin:
            c = desde(h, 66, 90 - s * 88); m = desde(c, 58, 90 - s * 85); mano = 90 - s * 84
        else:
            c = desde(h, 67, 90 - s * 171); m = desde(c, 58, 90 - s * 175); mano = 90 - s * 178
        f.pon('BANDA', cinta(desde(m, 14, mano), (200 + s * 42, 449), 3))
        f.brazo(h, c, m, mano, corte=2.0)
        f.pon('ZONA', musculo(f.p.pts_brazo(h, c), lado=-s, desde=-.10, hasta=.66, grosor=.56, separa=.34))
        f.pon('FLECHA', flecha(h[0], h[1], 158, 90 - s * 128, 90 - s * 102))
    return f


def pose_paletillas(fin):
    f = Figura(400)
    # Al principio los antebrazos van hacia delante, así que desde atrás se ven cortos.
    mun = (112, 190) if fin else (81, 200)
    manos = [(200 + s * (mun[0] + 14), mun[1] - 6) for s in (-1, 1)]
    f.pon('BANDA', cinta(*manos, 3))        # por delante del cuerpo: desde atrás solo asoma a los lados
    busto(f, False)
    for s in (-1, 1):
        # Entre las paletillas, pegado a la columna.
        f.pon('ZONA', tramo([(200 + s * 13, 142, 3), (200 + s * 17, 160, 8.5), (200 + s * 16, 180, 7.5), (200 + s * 8, 204, 2)]))
        f.pon('FLECHA', recta(200 + s * 104, 118, 200 + s * 66, 118))
    for s, mano in zip((-1, 1), manos):
        f.brazo((200 + s * 47, 145), (200 + s * 60, 212), (200 + s * mun[0], mun[1]), 90 - s * 72, corte=2.0)
        f.pon('BANDA', unary_union([capsula((mano[0], mano[1] - 5, 4), (mano[0] + s * 3, mano[1] + 9, 4)),
                                    capsula((mano[0] + s * 3, mano[1] + 9, 3.4), (mano[0] + s * 11, mano[1] + 36, 5.2))]))
    return f


POSES = [('respirar', pose_respirar), ('palo', pose_palo), ('manos', pose_manos),
         ('nino', pose_nino), ('sauce', pose_sauce), ('piramidal', pose_piramidal), ('ciatico', pose_ciatico),
         ('cuadriceps', pose_cuadriceps), ('femoral', pose_femoral), ('cuclillas', pose_cuclillas),
         ('flexion', pose_flexion), ('pared', pose_pared)]

MOVIMIENTOS = [('banda_jalon', pose_jalon), ('banda_remo', pose_remo), ('banda_aperturas', pose_aperturas),
               ('banda_elevacion', pose_elevacion), ('banda_paletillas', pose_paletillas)]


# ---------------------------------------------------------------------------
#  Salida
# ---------------------------------------------------------------------------

COLORES = {'SUELO': '#3A352B', 'PARED': '#2A2620', 'OBJETO': '#494335', 'PIEL_LEJOS': '#A0957F',
           'ROPA_LEJOS': '#4E4839', 'PIEL': '#EADFCA', 'PANTALON': '#6E6753', 'CAMISETA': '#B0A690',
           'PELO': '#6B5C45', 'PALO': '#94805A', 'BANDA': '#92BFE0', 'FLECHA': '#B3AC9D', 'ZONA': '#CBF24C'}


def trazo(geom):
    """Geometría -> 'M..L..Z'. Los huecos van en sentido contrario para la regla nonzero."""
    partes = [geom] if isinstance(geom, Polygon) else [g for g in getattr(geom, 'geoms', []) if isinstance(g, Polygon)]
    out = []
    for g in partes:
        g = g.simplify(0.18)
        if g.is_empty or g.area < 1.5:
            continue
        g = orient(g)
        for anillo in [g.exterior] + [i for i in g.interiors if Polygon(i).area > 1.0]:
            ps = []
            for x, y in list(anillo.coords)[:-1]:
                q = ('%.1f' % x).rstrip('0').rstrip('.') + ' ' + ('%.1f' % y).rstrip('0').rstrip('.')
                if not ps or ps[-1] != q:
                    ps.append(q)
            out.append('M' + 'L'.join(ps) + 'Z')
    return ''.join(out)


def figuras():
    """Todas, ya encuadradas: {nombre: [(capa, forma)]}. Los movimientos son «x_inicio» y «x»."""
    out = {n: encuadra([fn()])[0].piezas for n, fn in POSES}
    for n, fn in MOVIMIENTOS:
        inicio, fin = encuadra([fn(False), fn(True)])
        out[n + '_inicio'], out[n] = inicio.piezas, fin.piezas
    return out


def trazos():
    return {n: [(c, d) for c, d in ((c, trazo(g)) for c, g in ps) if d] for n, ps in figuras().items()}


def kotlin():
    li = ['package com.alejandro.appgym.data', '',
          '/**',
          ' * Las figuras de lo que se hace en casa, como trazos por capas: una por estiramiento',
          ' * ([Estiramientos]) y dos por ejercicio de banda ([Banda]), el principio y el final.',
          ' *',
          ' * GENERADO por herramientas/figuras_estiramientos.py: no editar a mano. Los trazos',
          ' * van en coordenadas absolutas (solo M, L y Z) sobre un marco de [ANCHO] x [ALTO] y',
          ' * se pintan en orden: lo último de la lista queda encima.',
          ' */',
          'object Posturas {', '',
          '    const val ANCHO = %df' % ANCHO, '    const val ALTO = %df' % ALTO, '',
          '    enum class Capa {', '        ' + ', '.join(COLORES), '    }', '',
          '    class Pieza(val capa: Capa, val trazo: String)', '',
          '    /** Las piezas de una figura; vacía si no existe. */',
          '    fun de(id: String): List<Pieza> = figuras[id]?.value.orEmpty()', '',
          '    /** El principio del movimiento, si [id] es un ejercicio y no una postura. */',
          '    fun inicioDe(id: String): List<Pieza> = de(id + INICIO)', '',
          '    const val INICIO = "_inicio"', '',
          '    val ids: Set<String> get() = figuras.keys', '',
          '    private val figuras: Map<String, Lazy<List<Pieza>>> = mapOf(']
    todas = trazos()
    li.append(',\n'.join('        "%s" to lazy { %s() }' % (n, n) for n in todas))
    li.append('    )')
    for n, ps in todas.items():
        li += ['', '    private fun %s() = listOf(' % n]
        li.append(',\n'.join('        Pieza(Capa.%s, "%s")' % (c, d) for c, d in ps))
        li.append('    )')
    li += ['}', '']
    return '\n'.join(li)


def vista():
    m, cols = 12, 4
    todas = trazos()
    out = ['<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 %d %d">' % ((ANCHO + m) * cols + m, (ALTO + m) * -(-len(todas) // cols) + m),
           '<rect width="100%" height="100%" fill="#171511"/>']
    for i, ps in enumerate(todas.values()):
        out.append('<g transform="translate(%d %d)"><rect width="%d" height="%d" rx="18" fill="#211E18"/>'
                   % (m + (i % cols) * (ANCHO + m), m + (i // cols) * (ALTO + m), ANCHO, ALTO))
        out += ['<path d="%s" fill="%s"/>' % (d, COLORES[c]) for c, d in ps]
        out.append('</g>')
    return '\n'.join(out + ['</svg>'])


if __name__ == '__main__':
    raiz = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    destino = os.path.join(raiz, 'app/src/main/java/com/alejandro/appgym/data/Posturas.kt')
    with open(destino, 'w', encoding='utf-8', newline='\n') as fh:
        fh.write(kotlin())
    print('Escrito', destino)
    if len(sys.argv) > 1:
        with open(sys.argv[1], 'w', encoding='utf-8') as fh:
            fh.write(vista())
