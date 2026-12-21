import sys, os, json, shutil, zipfile
sys.path.insert(0, os.path.dirname(__file__))
from lib import *
import gen_mobs as GM, gen_misc as MI
ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
PACK = os.path.join(ROOT, 'pack'); NS = PACK + '/assets/firestar'
OUT = os.path.join(ROOT, 'out'); RES = os.path.join(ROOT, 'plugin/src/main/resources')
shutil.rmtree(PACK, ignore_errors=True); os.makedirs(OUT, exist_ok=True); os.makedirs(RES, exist_ok=True)
def wj(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    json.dump(obj, open(path, 'w'), indent=1)

GM.build(); MI.candy(); MI.santa(); MI.build_icons(GM.MOBM)
# textures
for n, t in GM.ATLAS.items(): t.save(f'{NS}/textures/entity/{n}.png')
for n, t in MI.CH_ATLAS.items(): t.save(f'{NS}/textures/entity/{n}.png')
for n, t in MI.ICONS.items(): t.save(f'{NS}/textures/item/{n}.png')
# models + item definitions
items = []
for n, m in {**GM.MODELS, **MI.CH_MODELS}.items():
    wj(f'{NS}/models/item/{n}.json', m); items.append(n)
for n in MI.ICONS:
    wj(f'{NS}/models/item/{n}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'firestar:item/{n}'}}); items.append(n)
for n in items:
    wj(f'{NS}/items/{n}.json', {'model': {'type': 'minecraft:model', 'model': f'firestar:item/{n}'}})

# ---------- GUI backgrounds ----------
THEMES = {
 'candy': dict(bg=hx('5a1743'), bg2=hx('3d0e2d'), line=hx('ff8fc8'), bar=hx('8a2266'), slot=hx('2a0820')),
 'santa': dict(bg=hx('6a1117'), bg2=hx('3f0a0e'), line=hx('ffd24a'), bar=hx('8f1a22'), slot=hx('2a0608')),
 'green': dict(bg=hx('133f26'), bg2=hx('0b2616'), line=hx('ffd24a'), bar=hx('1d5c37'), slot=hx('07190e')),
}
def gui_bg(theme, rows):
    T = THEMES[theme]; w, h = 176, 114 + rows*18; t = Tex(w, h)
    for y in range(h):
        for x in range(w):
            t.px(x, y, nz(mix(T['bg'], T['bg2'], y/h), x, y, .05, 1))
    gold_, dg = hx('f2c14e'), hx('8a6a1a')
    t.rect(0, 0, w, 1, dg); t.rect(0, h-1, w, 1, dg); t.rect(0, 0, 1, h, dg); t.rect(w-1, 0, 1, h, dg)
    t.rect(1, 1, w-2, 1, gold_); t.rect(1, h-2, w-2, 1, gold_); t.rect(1, 1, 1, h-2, gold_); t.rect(w-2, 1, 1, h-2, gold_)
    t.rect(3, 3, w-6, 12, T['bar']); t.rect(3, 14, w-6, 1, T['line'])
    # snow cap
    dr = [3, 5, 4, 2, 4, 6, 3, 2, 3, 5, 4, 3, 2, 4]
    for x in range(2, w-2):
        d = dr[(x//3) % len(dr)]
        for y in range(2, 2+d): t.px(x, y, nz(hx('f4f8fb'), x, y, .03))
    # lights
    cols_ = [hx('ff4040'), hx('ffd23f'), hx('4cd964'), hx('3fa9f5')]
    for i, x in enumerate(range(8, w-8, 14)):
        t.px(x, 10, cols_[i % 4]); t.px(x+1, 10, cols_[i % 4]); t.px(x, 11, sh(cols_[i % 4], .7))
    def slot(x, y):
        t.rect(x, y, 18, 18, sh(T['line'], .5)); t.rect(x+1, y+1, 17, 17, hx('f0f0f0') if False else sh(T['line'], .8))
        t.rect(x+1, y+1, 16, 16, T['slot'])
    for r in range(rows):
        for c in range(9): slot(7+18*c, 17+18*r)
    py = rows*18+31
    for r in range(3):
        for c in range(9): slot(7+18*c, py-1+18*r)
    for c in range(9): slot(7+18*c, rows*18+89-1)
    # stars in margin
    for i in range(14):
        x, y = hsh(i, 1, 4) % (w-8)+4, 16 + hsh(i, 2, 4) % 4
        if t.p[x, y][3]: pass
    return t
glyph_chars = {}
code = 0xE000
for th in THEMES:
    for rows_ in (3, 6):
        name = f'bg_{th}_{rows_}'; gui_bg(th, rows_).save(f'{NS}/textures/gui/{name}.png'); glyph_chars[name] = (chr(code), 114+rows_*18); code += 1
prov = [{'type': 'space', 'advances': {chr(0xF800+v): -v for v in (1, 2, 4, 8, 16, 32, 64, 128)}}]
for name, (ch, hh) in glyph_chars.items():
    prov.append({'type': 'bitmap', 'file': f'firestar:gui/{name}.png', 'ascent': 13, 'height': hh, 'chars': [ch]})
wj(f'{NS}/font/gui.json', {'providers': prov})
wj(f'{ROOT}/plugin/src/main/resources/gui-glyphs.json', {k: v[0] for k, v in glyph_chars.items()})
# mcmeta + icon
wj(PACK + '/pack.mcmeta', {'pack': {'description': '§c§lFIRESTAR.PL §f» §aEvent Świąteczny', 'pack_format': 46,
   'supported_formats': {'min_inclusive': 46, 'max_inclusive': 99}, 'min_format': 46, 'max_format': 99}})
MI.ICONS['pierniczek'].im.resize((64, 64), 0).save(PACK + '/pack.png')
# rigs
wj(RES + '/rigs.json', GM.RIGS)
# zip
zp = OUT + '/FireStarEvent-ResourcePack.zip'
with zipfile.ZipFile(zp, 'w', zipfile.ZIP_DEFLATED) as z:
    for d, _, fs in os.walk(PACK):
        for f in sorted(fs):
            p = os.path.join(d, f); z.write(p, os.path.relpath(p, PACK))
shutil.copy(zp, RES + '/firestar-pack.zip')
print('items:', len(items), 'zip KB:', os.path.getsize(zp)//1024)
