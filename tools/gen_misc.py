from lib import *
from PIL import ImageDraw
gold=hx('e8b923'); dgold=hx('b8860b'); white=hx('f7f7f7'); red=hx('c8262c')
CH_MODELS={}; CH_ATLAS={}
GUI_DISPLAY={'gui':{'rotation':[30,225,0],'translation':[0,-1,0],'scale':[0.62,0.62,0.62]},
 'ground':{'rotation':[0,0,0],'translation':[0,3,0],'scale':[0.4,0.4,0.4]},
 'fixed':{'rotation':[0,180,0],'translation':[0,0,0],'scale':[0.55,0.55,0.55]},
 'thirdperson_righthand':{'rotation':[0,0,0],'translation':[0,3,1],'scale':[0.4,0.4,0.4]},
 'firstperson_righthand':{'rotation':[0,-30,0],'translation':[0,2,0],'scale':[0.45,0.45,0.45]},
 'head':{'rotation':[0,0,0],'translation':[0,-4,0],'scale':[0.9,0.9,0.9]}}

def candy():
    A=Atlas('chest_candy',128,128); M=Model(A)
    mag=hx('b3166f'); pk=hx('e0409a'); sp=[hx('3fa9f5'),hx('ffd23f'),hx('5cd65c'),hx('ff7b3a'),hx('9b5de5'),hx('ffffff')]
    icing=white
    dr=[1,2,1,0,2,3,1,0,1,2,1,0,2,1,1,2]
    body=lambda: layer(drip(icing,dr), spr(sp,29,5), vstripes(mag,pk,2))
    for x,z in ((0,2),(13,2),(0,11),(13,11)):
        M.box('body',(x,0,z),(3,2,3),{'all':S(gold,.04)})
    M.box('body',(0,2,2),(16,1,12),{'all':S(gold,.04)})
    R=M.box('body',(0.5,3,2.5),(15,7,11),{'all':body(),'up':S(mag),'down':S(mag)})
    cane=[".rr.",".wr.","..rw",".rw.","rw..","rr..","wr.."]
    A.t.ov(R['south'],["....rr..",".....wr.",".....rw.","....rw..","...rw...","..rw....","..rr...."],{'r':hx('e5262d'),'w':white},ox=1,oy=1)
    A.t.ov(R['south'],["....rr..",".....wr.",".....rw.","....rw..","...rw...","..rw....","..rr...."],{'r':hx('e5262d'),'w':white},ox=11,oy=1)
    star=["..y..",".yyy.","yyyyy",".yyy.",".y.y."]
    A.t.ov(R['south'],star,{'y':gold},ox=3,oy=4); A.t.ov(R['south'],star,{'y':gold},ox=8,oy=4)
    M.box('body',(0,10,2),(16,1,12),{'all':S(gold,.04)})
    # lid
    L=M.box('lid',(0,11,2),(16,2,12),{'all':layer(drip(icing,[1,1,0,1,1,1,0,1,1,0,1,1,1,0,1,1]),spr(sp,29,6),vstripes(mag,pk,2)),'up':layer(spr(sp,13,2),S(icing,.03))})
    M.box('lid',(1,13,3),(14,1,10),{'all':layer(spr(sp,13,8),S(icing,.03))})
    M.box('lid',(2,14,4),(12,1,8),{'all':layer(spr(sp,11,4),S(icing,.03)),'up':layer(spr(sp,9,4),S(icing,.03))})
    P=M.box('lid',(6,8.5,13.6),(4,5,1),{'all':S(gold,.03),'south':layer(edge(dgold),S(gold,.03))})
    sw_=["..ppp..",".pwpwp.","pwpwwwp","pwwpwwp","pwpwwwp",".pwpwp.","..ppp.."]
    M.box('lid',(6.5,9.5,14.4),(3,3,0.5),{'all':S(hx('ff4fa3'),.03),'south':layer(lambda x,y,w,h: white if ((x+y)%3==0) else hx('ff4fa3'))})
    M.box('lid',(10.5,14,5),(1,5,1),{'all':S(hx('d9b27c'),.05)})
    M.box('lid',(9.5,18,4.5),(3,3,2),{'all':layer(lambda x,y,w,h: white if ((x+y)%3==0) else hx('ff3d9a'))})
    CH_ATLAS['chest_candy']=A.t
    CH_MODELS['chest_candy_body']=M.model_json('body')
    CH_MODELS['chest_candy_lid']=M.model_json('lid')
    full=dict(M.model_json('body')); full['elements']=M.parts['body']+M.parts['lid']; full['display']=GUI_DISPLAY
    CH_MODELS['chest_candy_full']=full

def santa():
    A=Atlas('chest_santa',128,128); M=Model(A)
    rd=hx('c4191f'); drd=hx('9a1218'); sn=white
    rf=lambda x,y,w,h: nz(rd,x,y,.07,2)
    for x,z in ((0,2),(13,2),(0,11),(13,11)):
        M.box('body',(x,0,z),(3,2,3),{'all':S(gold,.04)})
    M.box('body',(0.5,2,2.5),(15,8,11),{'all':rf,'up':rf,'down':rf})
    for x,z in ((0,2),(14,2),(0,12),(14,12)):
        M.box('body',(x,2,z),(2,8,2),{'all':S(sn,.04)})
    M.box('body',(2,2,13.6),(12,1.5,0.6),{'all':S(sn,.04)})
    R=M.box('body',(1,2.5,13.7),(14,6,0.6),{'all':lambda x,y,w,h: sh(rd,1.12) if 1<=x<w-1 and 1<=y<h-1 else sh(rd,.85)})
    M.box('body',(-1,4.5,5),(1,3,4),{'all':S(gold,.04)}); M.box('body',(16,4.5,5),(1,3,4),{'all':S(gold,.04)})
    M.box('body',(0,10,2),(16,1.5,12),{'all':layer(drip(sn,[1,2,1,1,2,1,2,1,1,2,1,1,2,1,1,1]),S(sn,.03))})
    M.box('lid',(0,11.5,2),(16,2,12),{'all':rf,'up':rf})
    for x in (3,11):
        M.box('lid',(x,11.5,1.8),(2,2.2,12.4),{'all':S(gold,.04)})
    M.box('lid',(0.5,13.5,3),(15,1.5,10),{'all':rf,'up':rf})
    for x in (3,11):
        M.box('lid',(x,13.5,2.8),(2,1.7,10.4),{'all':S(gold,.04)})
    M.box('lid',(1,15,4),(14,1,8),{'all':rf,'up':layer(spr([sn],7,3),rf)})
    M.box('lid',(0,11.5,13.9),(16,2,0.5),{'all':S(sn,.03),'south':layer(drip(sn,[1,0,1,1,0,1,0,1,1,0,1,1,0,1,1,1]),rf)})
    P=M.box('lid',(6,6.5,14.1),(4,6,0.9),{'all':S(gold,.03),'south':layer(edge(dgold),S(gold,.03))})
    hat=["..rrr.","rrrrrr","wwwwww","wwwwww"]
    A.t.ov(P['south'],["..rr.","rrrrr","rrrrr","wwwww","wwwww"],{'r':red,'w':white},ox=0,oy=0)
    A.t.px(int(P['south'][0])+3,int(P['south'][1])+1,white)
    CH_ATLAS['chest_santa']=A.t
    CH_MODELS['chest_santa_body']=M.model_json('body')
    CH_MODELS['chest_santa_lid']=M.model_json('lid')
    full=dict(M.model_json('body')); full['elements']=M.parts['body']+M.parts['lid']; full['display']=GUI_DISPLAY
    CH_MODELS['chest_santa_full']=full

# ---------- 16x16 icons ----------
ICONS={}
def mk(): return Tex(16,16)
def outline(t, oc=(50,20,8,255)):
    src=[[t.p[x,y] for x in range(16)] for y in range(16)]
    for y in range(16):
        for x in range(16):
            if src[y][x][3]==0:
                for dx,dy in ((1,0),(-1,0),(0,1),(0,-1)):
                    nx,ny=x+dx,y+dy
                    if 0<=nx<16 and 0<=ny<16 and src[ny][nx][3]>0: t.p[x,y]=oc; break
def pierniczek():
    t=mk(); mask=Image.new('L',(16,16),0); d=ImageDraw.Draw(mask)
    d.ellipse((4,1,11,7),fill=255); d.rectangle((5,7,10,11),fill=255)
    d.rectangle((1,7,5,9),fill=255); d.rectangle((10,7,14,9),fill=255)
    d.rectangle((4,11,7,14),fill=255); d.rectangle((8,11,11,14),fill=255)
    m=mask.load(); B=hx('c46e26'); L=hx('e08e3c'); D=hx('96501c'); Wt=hx('f1ece6')
    for y in range(16):
        for x in range(16):
            if m[x,y]:
                up=(y==0 or not m[x,y-1]); lf=(x==0 or not m[x-1,y]); dn=(y==15 or not m[x,y+1]); rt=(x==15 or not m[x+1,y])
                t.p[x,y]=L if (up or lf) else (D if (dn or rt) else nz(B,x,y,.05))
    for x,y in ((1,7),(1,8),(2,7),(14,7),(14,8),(13,7),(4,14),(5,14),(4,13),(10,14),(11,14),(11,13)): t.px(x,y,Wt)
    for x,y in ((6,3),(9,3)): t.px(x,y,hx('3c1a08'))
    for x,y in ((6,5),(7,6),(8,6),(9,5)): t.px(x,y,hx('3c1a08'))
    for x,y in ((6,8),(7,8),(8,8),(9,8)): t.px(x,y,hx('c8202a'))
    t.px(7,8,hx('e8483e')); t.px(8,8,hx('e8483e'))
    for y in (10,12): t.px(7,y,hx('2e8b2e')); t.px(8,y,hx('2e8b2e'))
    outline(t); return t
def boot_icon():
    t=mk(); br=hx('8a5a2b'); w=hx('f4f4f4'); g=gold
    t.rect(5,2,5,9,br); t.rect(5,10,9,4,br); t.rect(4,1,7,2,w); t.rect(5,9,4,1,g); t.rect(5,13,9,1,hx('3a2410'))
    for y in range(3,10): t.px(5,y,sh(br,1.2))
    # wings
    for i,(x,y) in enumerate(((2,4),(1,5),(2,6),(3,7),(1,7),(2,8))): t.px(x,y,w)
    for x,y in ((11,3),(12,2),(13,3),(12,4),(13,5),(14,4)): t.px(x,y,hx('9fd8ff'))
    outline(t); return t
def drop_icon():
    t=pierniczek(); 
    for x,y in ((13,1),(12,2),(13,2),(14,2),(13,3),(13,4),(13,5)): t.px(x,y,hx('3fd13f'))
    t.px(13,0,hx('1e8a1e')); outline(t,(30,70,30,255)); return t
def gift():
    t=mk(); t.rect(2,6,12,8,hx('2f8f3a')); t.rect(1,4,14,3,hx('3fa84a')); t.rect(7,4,2,10,red); t.rect(1,5,14,1,red)
    t.rect(5,2,3,2,red); t.rect(8,2,3,2,red); t.px(7,3,hx('8a1018')); t.px(8,3,hx('8a1018')); outline(t); return t
def eye():
    t=mk(); d=ImageDraw.Draw(t.im); d.ellipse((1,4,14,11),fill=white,outline=(40,40,60,255)); d.ellipse((5,5,10,10),fill=hx('3fa9f5')); d.ellipse((6,6,9,9),fill=(20,20,30,255)); t.px(6,6,white); return t
def xicon(): 
    t=mk(); 
    for i in range(2,14): 
        for k in (0,1): t.px(i,i+k-(1 if i>12 else 0),red); t.px(15-i,i+k-(1 if i>12 else 0),red)
    outline(t,(70,10,10,255)); return t
def arrow(left):
    t=mk(); g=hx('3fd13f')
    for i in range(7):
        for j in range(-i,i+1): t.px((3+i) if left else (12-i), 8+j, g) if False else None
    pts=[(x,y) for x in range(16) for y in range(16)]
    for k in range(8):
        for y in range(8-k-1 if False else 0,0): pass
    d=ImageDraw.Draw(t.im); d.polygon([(3,8),(9,2),(9,6),(14,6),(14,9),(9,9),(9,13)] if left else [(12,8),(6,2),(6,6),(1,6),(1,9),(6,9),(6,13)],fill=g)
    outline(t,(20,70,20,255)); return t
def plus(c=hx('3fd13f'),minus=False):
    t=mk(); t.rect(3,7,10,2,c)
    if not minus: t.rect(7,3,2,10,c)
    outline(t,(20,40,20,255) if not minus else (70,10,10,255)); return t
def play(): t=mk(); d=ImageDraw.Draw(t.im); d.polygon([(4,2),(13,8),(4,14)],fill=hx('3fd13f')); outline(t,(20,70,20,255)); return t
def stop(): t=mk(); t.rect(3,3,10,10,red); outline(t,(70,10,10,255)); return t
def gear():
    t=mk(); d=ImageDraw.Draw(t.im); g=hx('b8b8c8')
    for a in range(0,360,45):
        x=8+int(6*math.cos(math.radians(a))); y=8+int(6*math.sin(math.radians(a))); d.rectangle((x-1,y-1,x+1,y+1),fill=g)
    d.ellipse((3,3,12,12),fill=g); d.ellipse((6,6,9,9),fill=(0,0,0,0)); outline(t,(40,40,60,255)); return t
def pin(): t=mk(); d=ImageDraw.Draw(t.im); d.ellipse((4,1,11,8),fill=red); d.polygon([(5,7),(10,7),(7,14)],fill=red); d.ellipse((6,3,9,6),fill=white); outline(t,(70,10,10,255)); return t
def reload_ic(): t=mk(); d=ImageDraw.Draw(t.im); d.arc((2,2,13,13),30,320,fill=hx('3fa9f5'),width=2); d.polygon([(10,0),(15,5),(9,6)],fill=hx('3fa9f5')); outline(t,(20,40,80,255)); return t
def coins(): t=mk(); d=ImageDraw.Draw(t.im); d.ellipse((2,6,13,14),fill=gold,outline=dgold); d.ellipse((3,3,12,10),fill=hx('ffd84a'),outline=dgold); t.px(7,6,dgold); t.px(8,7,dgold); outline(t,(90,60,0,255)); return t
def person(): t=mk(); d=ImageDraw.Draw(t.im); d.ellipse((5,1,10,6),fill=hx('f2c8a0')); d.rectangle((3,8,12,14),fill=hx('3a7bd5')); outline(t,(20,30,60,255)); return t
def snowflake():
    t=mk(); c=hx('bfe9ff')
    for i in range(2,14): t.px(i,8,c); t.px(7,i,c); t.px(i,i,c); t.px(15-i,i,c)
    outline(t,(40,90,140,255)); return t
def portrait(atlas, rect, scale_to=16):
    x,y,w,h=[int(v) for v in rect]; im=atlas.im.crop((x,y,x+w,y+h)).resize((14,14),0)
    t=mk(); t.im.paste(im,(1,1)); d=ImageDraw.Draw(t.im); d.rectangle((0,0,15,15),outline=gold); t.p=t.im.load(); return t
def build_icons(mobs):
    ICONS.update({'pierniczek':pierniczek(),'ico_speed':boot_icon(),'ico_drop':drop_icon(),'ico_gift':gift(),'ico_preview':eye(),'ico_close':xicon(),
      'ico_back':arrow(True),'ico_next':arrow(False),'ico_plus':plus(),'ico_minus':plus(hx('ff5a5a'),True),'ico_start':play(),'ico_stop':stop(),
      'ico_settings':gear(),'ico_spawn':pin(),'ico_reload':reload_ic(),'ico_coins':coins(),'ico_player':person(),'ico_snow':snowflake(),
      'ico_open':gift(),'empty':mk()})
    for n,m in mobs.items(): ICONS['ico_mob_'+n]=portrait(m.a.t,m.rect['head']['south'])
