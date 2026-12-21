#!/usr/bin/env python3
"""Zkouška převodu řádků vestavěné čtečky Windows na čtyřúhelníky jako z RapidOCR a záložního čtení (bez Windows).

Pouští se v sestavení balíčku (.github/workflows/pc.yml) přibaleným Pythonem i lokálně: python pc/test_windows_ocr.py"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np

import cteni


def zkouska_opravy(puvodni, druhe):
    pokusy = []
    def cti(obraz, **kwargs):
        pokusy.append(obraz.shape)
        t = puvodni if len(pokusy) == 1 else druhe
        return [([[20, 20], [180, 20], [180, 42], [20, 42]], t, 1.0)], None
    ctecka = cteni.CteniSZalohou(cti, None)
    vysledek = cteni.cti_titulky(ctecka, np.zeros((80, 200, 3), dtype=np.uint8))
    return vysledek[0][1], len(pokusy)


assert zkouska_opravy("Wait for me!", "") == ("Wait for me!", 1)
assert zkouska_opravy("Where are yoWgoingktonight?", "Where are you going tonight?") == ("Where are you going tonight?", 2)
assert zkouska_opravy("Meet us at Gate12", "Meet us at Gate 13") == ("Meet us at Gate12", 2)
assert zkouska_opravy("Worker: Excuseqme!tStop!", "Excuse me! Stop!")[0].startswith("Worker:")

# Stejné průměry jako původní výpočet i u lichých rozměrů a výřezu s mezerami v paměti.
obraz = np.random.default_rng(42).integers(0, 256, (117, 207, 3), dtype=np.uint8)[:, 4:205]
stary = obraz[:112, :200].mean(axis=2).reshape(14, 8, 25, 8).mean(axis=(1, 3))
np.testing.assert_allclose(cteni.otisk_titulku(obraz), stary, atol=1e-10)
assert cteni.otisk_titulku(obraz[:4]).size == 0
for box in [(0, 0, 201, 117), (10, 4, 190, 32), (-5, 101, 220, 133)]:
    np.testing.assert_array_equal(cteni.vzorky_jasu(obraz, *box),
                                  cteni.vzorky_jasu(cteni.jas_bgr(obraz), *box))


def hrana(ctyruhelnik):
    l = min(p[0] for p in ctyruhelnik); r = max(p[0] for p in ctyruhelnik)
    t = min(p[1] for p in ctyruhelnik); b = max(p[1] for p in ctyruhelnik)
    return l, t, r, b


def sklon(ctyruhelnik):
    dx = ctyruhelnik[1][0] - ctyruhelnik[0][0]
    return (ctyruhelnik[1][1] - ctyruhelnik[0][1]) / dx if dx > 8 else 0.0


# 1) rovný řádek titulku: jedna část, rámeček kolem slov
radek = [("Okay", 100, 50, 60, 20), ("you", 170, 50, 40, 20), ("know", 220, 50, 60, 20)]
v = cteni.radky_z_slov([radek])
assert len(v) == 1 and v[0][1] == "Okay you know" and v[0][2] == 1.0
l, t, r, b = hrana(v[0][0])
assert (l, r) == (100, 280) and abs(t - 50) < 0.01 and abs(b - 70) < 0.01, (l, t, r, b)
assert abs(sklon(v[0][0])) < 1e-6

# 2) zvětšené čtení: souřadnice se vrátí do obrazu před zvětšením
v = cteni.radky_z_slov([[("Hello", 150, 75, 90, 30)]], 1.5)
assert hrana(v[0][0]) == (100.0, 50.0, 160.0, 70.0), hrana(v[0][0])

# 3) šikmý řádek telefonu (sklon 0,1): horní hrana má stejný sklon
sikmo = [("Brian", 100, 100, 50, 20), ("called.", 160, 106, 60, 20), ("He's", 230, 112, 40, 20), ("in", 280, 118, 20, 20)]
v = cteni.radky_z_slov([sikmo])
assert abs(sklon(v[0][0]) - 0.1) < 0.01, sklon(v[0][0])
l, t, r, b = hrana(v[0][0])
assert t <= 100 + 0.5 and b >= 138 - 0.5, (t, b)      # rámeček pokrývá všechna slova

# 4) dlouhá mezera rozdělí titulek od nápovědy tlačítka na stejné výšce
radek = [("Check", 700, 900, 80, 24), ("bags", 790, 900, 70, 24), ("SELECT", 1709, 901, 70, 24)]
v = cteni.radky_z_slov([radek])
assert [x[1] for x in v] == ["Check bags", "SELECT"], [x[1] for x in v]

# 5) šum bez písmen a číslic se zahodí, číslo ne
v = cteni.radky_z_slov([[("•", 5, 5, 8, 8)], [("---", 10, 10, 30, 4)], [("9", 20, 20, 10, 14)]])
assert [x[1] for x in v] == ["9"], [x[1] for x in v]

# 6) záloha: výjimka Windows OCR → RapidOCR; po 3 chybách se Windows OCR vypne; zvetseni RapidOCR nedostane
volani = []


class Rapid:
    def __call__(self, obraz, use_cls=False):
        volani.append("rapid")
        return [("q", "text", 0.9)], None


class Rozbite:
    def __call__(self, obraz, use_cls=False, zvetseni=1.0):
        volani.append("win")
        raise RuntimeError("zkouška")


class Dobre:
    def __call__(self, obraz, use_cls=False, zvetseni=1.0):
        volani.append("win%.1f" % zvetseni)
        return [], None


img = np.zeros((10, 10, 3), dtype=np.uint8)
rapid = cteni.RapidLeny(lambda: Rapid())
z = cteni.CteniSZalohou(Rozbite(), rapid)
for _ in range(4):
    assert z(img, use_cls=False, zvetseni=1.5)[0][0][1] == "text"
assert volani == ["win", "rapid", "win", "rapid", "win", "rapid", "rapid"], volani
assert z.rychle is None

volani.clear()
z = cteni.CteniSZalohou(Dobre(), rapid)
assert z(img, use_cls=False, zvetseni=1.5)[0] == []      # prázdný výsledek je v pořádku – RapidOCR se nezkouší
assert volani == ["win1.5"], volani

print("test_windows_ocr: OK")
