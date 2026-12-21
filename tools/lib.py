import math, json, os
from PIL import Image

def hx(s):
    s = s.lstrip('#'); return tuple(int(s[i:i+2], 16) for i in (0, 2, 4)) + (255,)
def sh(c, f):
    return tuple(max(0, min(255, int(c[i]*f))) for i in range(3)) + (c[3],)
def hsh(x, y, s=0):
    return ((x*73856093) ^ (y*19349663) ^ (s*83492791)) & 0xffff
def nz(c, x, y, amt=.07, s=0):
    return sh(c, 1 + ((hsh(x, y, s) % 100)/100 - .5)*2*amt)
def mix(a, b, t):
    return tuple(int(a[i]*(1-t)+b[i]*t) for i in range(3)) + (255,)

class Tex:
    def __init__(s, w, h):
        s.w, s.h = w, h; s.im = Image.new('RGBA', (w, h), (0, 0, 0, 0)); s.p = s.im.load()
    def px(s, x, y, c):
        if 0 <= x < s.w and 0 <= y < s.h and c: s.p[x, y] = c
    def rect(s, x, y, w, h, c):
        for i in range(int(w)):
            for j in range(int(h)): s.px(int(x)+i, int(y)+j, c)
    def fill(s, r, fn):
        x0, y0, w, h = [int(v) for v in r]
        for ly in range(h):
            for lx in range(w):
                c = fn(lx, ly, w, h)
                if c: s.px(x0+lx, y0+ly, c)
    def ov(s, r, rows, legend, ox=0, oy=0):
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch in legend: s.px(int(r[0])+ox+i, int(r[1])+oy+j, legend[ch])
    def save(s, path):
        os.makedirs(os.path.dirname(path), exist_ok=True); s.im.save(path)

FACES = ('south', 'north', 'east', 'west', 'up', 'down')
def rects(u, v, w, h, d):
    return {'up': (u+d, v, w, d), 'down': (u+d+w, v, w, d), 'east': (u, v+d, d, h),
            'south': (u+d, v+d, w, h), 'west': (u+d+w, v+d, d, h), 'north': (u+2*d+w, v+d, w, h)}

class Atlas:
    def __init__(s, name, W=128, H=128):
        s.name, s.W, s.H = name, W, H; s.t = Tex(W, H); s.x = s.y = s.rowh = 0
    def alloc(s, w, h):
        if s.x + w > s.W: s.x = 0; s.y += s.rowh; s.rowh = 0
        assert s.y + h <= s.H, 'atlas full ' + s.name
        u, v = s.x, s.y; s.x += w; s.rowh = max(s.rowh, h); return u, v

class Model:
    def __init__(s, atlas):
        s.a = atlas; s.parts = {}; s.rect = {}
    def box(s, part, frm, size, paint=None, rot=None, key=None):
        w, h, d = [math.ceil(v) for v in size]
        u, v = s.a.alloc(2*d+2*w, d+h)
        R = rects(u, v, w, h, d)
        if paint:
            for f in FACES:
                fn = paint.get(f, paint.get('all'))
                if fn: s.a.t.fill(R[f], fn)
        el = {'from': list(frm), 'to': [frm[i]+size[i] for i in range(3)],
              'faces': {f: {'uv': [R[f][0], R[f][1], R[f][0]+R[f][2], R[f][1]+R[f][3]], 'texture': '#0'} for f in FACES}}
        if rot: el['rotation'] = {'angle': rot[1], 'axis': rot[0], 'origin': rot[2]}
        s.parts.setdefault(part, []).append(el)
        if key: s.rect[key] = R
        return R
    def model_json(s, part, display=None):
        m = {'texture_size': [s.a.W, s.a.H],
             'textures': {'0': 'firestar:entity/' + s.a.name, 'particle': 'firestar:entity/' + s.a.name},
             'elements': s.parts[part]}
        if display: m['display'] = display
        return m

# ---- painter factories: fn(x,y,w,h) -> color|None
def S(c, n=.06, s=0): return lambda x, y, w, h: nz(c, x, y, n, s)
def layer(*fns):
    def f(x, y, w, h):
        for g in fns:
            r = g(x, y, w, h)
            if r: return r
    return f
def rows(y0, y1, fn):  # apply fn only for rows y0..y1 (negative = from bottom)
    def f(x, y, w, h):
        a = y0 if y0 >= 0 else h+y0; b = y1 if y1 >= 0 else h+y1
        return fn(x, y, w, h) if a <= y <= b else None
    return f
def cols(x0, x1, fn):
    def f(x, y, w, h):
        a = x0 if x0 >= 0 else w+x0; b = x1 if x1 >= 0 else w+x1
        return fn(x, y, w, h) if a <= x <= b else None
    return f
def vstripes(c1, c2, wd=2, off=0): return lambda x, y, w, h: nz(c1 if ((x+off)//wd) % 2 == 0 else c2, x, y, .04)
def dstripes(c1, c2, wd=2): return lambda x, y, w, h: c1 if ((x+y)//wd) % 2 == 0 else c2
def hstripes(c1, c2, wd=2): return lambda x, y, w, h: c1 if (y//wd) % 2 == 0 else c2
def spr(cols_, mod=23, s=7):
    def f(x, y, w, h):
        k = hsh(x, y, s)
        if k % mod == 0: return cols_[(k//7) % len(cols_)]
        k2 = hsh(x-1, y, s)
        if k2 % mod == 0 and x > 0: return cols_[(k2//7) % len(cols_)]
    return f
def drip(c, depth):
    def f(x, y, w, h):
        dd = depth[x % len(depth)]
        if y < dd: return nz(c, x, y, .03)
        if y == dd and depth[x % len(depth)] > 0: return sh(c, .86)
    return f
def edge(c, t=1):
    return lambda x, y, w, h: c if (x < t or y < t or x >= w-t or y >= h-t) else None
def sw(f1, f2, cond): return lambda x, y, w, h: (f1 if cond(x, y, w, h) else f2)(x, y, w, h)
