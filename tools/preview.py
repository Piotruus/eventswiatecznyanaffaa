import math, numpy as np
from PIL import Image
def rotp(p, axis, ang, o):
    a = math.radians(ang); c, s = math.cos(a), math.sin(a)
    x, y, z = [p[i]-o[i] for i in range(3)]
    if axis == 'x': y, z = y*c - z*s, y*s + z*c
    elif axis == 'y': x, z = x*c + z*s, -x*s + z*c
    else: x, y = x*c - y*s, x*s + y*c
    return (x+o[0], y+o[1], z+o[2])
def faces3d(el):
    (x1, y1, z1), (x2, y2, z2) = el['from'], el['to']
    F = {'south': ((x1,y2,z2),(x2,y2,z2),(x1,y1,z2)), 'north': ((x2,y2,z1),(x1,y2,z1),(x2,y1,z1)),
         'east': ((x2,y2,z2),(x2,y2,z1),(x2,y1,z2)), 'west': ((x1,y2,z1),(x1,y2,z2),(x1,y1,z1)),
         'up': ((x1,y2,z1),(x2,y2,z1),(x1,y2,z2)), 'down': ((x1,y1,z2),(x2,y1,z2),(x1,y1,z1))}
    r = el.get('rotation')
    for k, v in F.items():
        if r: v = tuple(rotp(p, r['axis'], r['angle'], r['origin']) for p in v)
        yield k, v
def render(parts, tex, size=420, yaw=35, pitch=25, scale=9, center=(8, 12, 8), extra=None):
    a, p = math.radians(yaw), math.radians(pitch)
    cam = np.array([math.sin(a)*math.cos(p), math.sin(p), math.cos(a)*math.cos(p)])
    f = -cam; r = np.cross(f, [0, 1, 0]); r /= np.linalg.norm(r); u = np.cross(r, f)
    img = np.zeros((size, size, 4), np.uint8); img[:] = (70, 80, 100, 255); zb = np.full((size, size), -1e9)
    T = np.array(tex); W = tex.size[0]
    for el in parts:
        for name, (tl, tr, bl) in faces3d(el):
            if name == 'down': continue
            uv = el['faces'][name]['uv']
            tl, tr, bl = [np.array(q, float) - center for q in (tl, tr, bl)]
            if extra is not None: tl, tr, bl = [extra(q) for q in (tl, tr, bl)]
            n = np.cross(bl-tl, tr-tl)
            if np.dot(n, cam) <= 0: continue
            P = lambda q: np.array([np.dot(q, r)*scale + size/2, -np.dot(q, u)*scale + size*0.55])
            ptl, ptr, pbl = P(tl), P(tr), P(bl)
            A = ptr-ptl; B = pbl-ptl; M = np.array([A, B]).T
            if abs(np.linalg.det(M)) < 1e-6: continue
            Mi = np.linalg.inv(M)
            ptbr = ptr + (pbl-ptl)
            xs = [ptl[0], ptr[0], pbl[0], ptbr[0]]; ys = [ptl[1], ptr[1], pbl[1], ptbr[1]]
            for y in range(max(0, int(min(ys))), min(size, int(max(ys))+2)):
                for x in range(max(0, int(min(xs))), min(size, int(max(xs))+2)):
                    s, t = Mi @ (np.array([x+.5, y+.5]) - ptl)
                    if 0 <= s < 1 and 0 <= t < 1:
                        d = np.dot(tl + (tr-tl)*s + (bl-tl)*t, cam)
                        if d > zb[y, x]:
                            tx = int(uv[0] + (uv[2]-uv[0])*s); ty = int(uv[1] + (uv[3]-uv[1])*t)
                            c = T[min(ty, T.shape[0]-1), min(tx, W-1)]
                            if c[3] > 0:
                                sh = {'up': 1.0, 'south': .88, 'east': .78, 'north': .7, 'west': .65, 'down': .5}[name]
                                img[y, x] = (int(c[0]*sh), int(c[1]*sh), int(c[2]*sh), 255); zb[y, x] = d
    return Image.fromarray(img)
