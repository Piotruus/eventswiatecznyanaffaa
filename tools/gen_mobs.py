from lib import *
skin=hx('f2c8a0'); hair=hx('8a4a24'); green=hx('2f8f3a'); dgreen=hx('1f6a2a'); red=hx('c8262c')
white=hx('f4f4f4'); gold=hx('e8b923'); brown=hx('5a3418'); coal=hx('1c1c20')
RIGS={}; ATLAS={}; MODELS={}

def finish(M, name, meta, height):
    ATLAS[name]=M.a.t
    for p in M.parts: MODELS[name+'_'+p]=M.model_json(p)
    RIGS[name]={'height':height,'parts':meta}

def elf():
    A=Atlas('elf',128,64); M=Model(A)
    for nm,x in (('leg_a',5),('leg_b',8)):
        M.box(nm,(x,0,6.5),(3,5,3),{'all':layer(rows(-2,-1,S(gold,.05)),S(dgreen))})
        M.box(nm,(x,0,9.5),(3,2,2),{'all':S(gold,.05)})
    hem=lambda x,y,w,h: gold if ((x+y)%4==0 or (x-y)%4==0) else sh(green,.9)
    base=S(green,.05)
    body_side=layer(rows(3,3,S(brown,.04)),rows(4,5,hem),rows(0,0,S(white,.03)),base)
    buckle=cols(2,3,rows(2,4,S(gold,.03)))
    M.box('body',(5,5,6),(6,6,4),{'all':body_side,'south':layer(buckle,body_side),'up':base,'down':base})
    for nm,x in (('arm_a',3),('arm_b',11)):
        M.box(nm,(x,6,7),(2,5,2),{'all':layer(rows(-1,-1,S(skin)),rows(-2,-2,S(white)),S(red,.05))})
    hairf=S(hair,.08)
    south=layer(rows(0,1,hairf),lambda x,y,w,h:hairf(x,y,w,h) if y==2 and x in(0,1,6,7) else None,S(skin,.03))
    side=layer(rows(0,2,hairf),S(skin,.03))
    R=M.box('head',(4,11,4),(8,8,8),{'south':south,'north':S(hair,.08),'east':side,'west':side,'up':hairf,'down':S(skin,.03)},key='head')
    A.t.ov(R['south'],["........","........","........",".wk..kw.",".wk..kw.",".c.nn.c.","..m..m..","...mm..."],
        {'w':white,'k':hx('3c281e'),'c':hx('ff9a8c'),'n':sh(skin,.86),'m':hx('a03232')})
    for x,ang,ox in ((1.5,-22.5,4),(12,22.5,12)):
        M.box('head',(x,14,7.5),(2.5,2,1),{'all':S(skin,.03)},rot=('z',ang,(ox,15,8)))
    M.box('head',(3.5,17,3.5),(9,2,9),{'all':S(white,.05)})
    gt=layer(spr([gold],31,3),S(green,.06))
    M.box('head',(4.5,19,4.5),(7,3,7),{'all':gt})
    M.box('head',(5.5,22,5.5),(5,3,5),{'all':gt})
    M.box('head',(6.5,25,6.5),(3,3,3),{'all':gt},rot=('x',-22.5,(8,25,8)))
    M.box('head',(5.9,27,5.4),(2.2,2.2,2.2),{'all':S(white,.04)})
    meta=[{'model':'elf_body','pivot':[8,0,8],'anim':'none'},{'model':'elf_head','pivot':[8,11,8],'anim':'none'},
      {'model':'elf_arm_a','pivot':[4,11,8],'anim':'armx','amp':35,'phase':1},{'model':'elf_arm_b','pivot':[12,11,8],'anim':'armx','amp':35,'phase':-1},
      {'model':'elf_leg_a','pivot':[6.5,5,8],'anim':'legx','amp':35,'phase':1},{'model':'elf_leg_b','pivot':[9.5,5,8],'anim':'legx','amp':35,'phase':-1}]
    finish(M,'elf',meta,28); return M

def reindeer():
    A=Atlas('reindeer',128,64); M=Model(A)
    br=hx('83512f'); lt=hx('cdb38a'); an=hx('d8c398'); rn=hx('d62828'); dk=hx('28201c')
    fur=lambda c: (lambda x,y,w,h: nz(c,x,y,.1,3))
    for nm,x,z in (('leg_bl',4,2),('leg_br',9,2),('leg_fl',4,11),('leg_fr',9,11)):
        M.box(nm,(x,0,z),(3,9,3),{'all':layer(rows(-2,-1,S(dk,.05)),rows(-4,-3,S(white,.04)),fur(sh(br,.9)))})
    M.box('body',(4,9,2),(8,8,12),{'all':layer(rows(-2,-1,S(lt,.06)),fur(br)),'down':S(lt,.06),'up':fur(br)})
    M.box('body',(6,14,11.5),(4,7,4),{'all':fur(br),'south':layer(cols(1,2,S(lt,.06)),fur(br))},rot=('x',22.5,(8,14,13.5)))
    R=M.box('body',(5,19.5,13.5),(6,6,6),{'all':fur(br),'down':S(lt,.06)},key='head')
    A.t.ov(R['south'],["......","......","rr..rr","rk..kr","......","......"],{'r':hx('e02020'),'k':hx('401010')})
    M.box('body',(6,19.5,19.5),(4,3,4),{'all':S(lt,.06),'up':fur(br)})
    M.box('body',(6.5,19.5,23.5),(3,3,2),{'all':layer(rows(0,0,S(hx('ff7070'),.03)),S(rn,.04))})
    for x,ang,ox in ((3.5,-22.5,5.5),(10.5,22.5,10.5)):
        M.box('body',(x,23,15.5),(2,3,1),{'all':fur(sh(br,.85)),'south':layer(cols(1,1,S(hx('d99a8a'))),fur(br))},rot=('z',ang,(ox,23,16)))
    for x in (5,10):
        M.box('body',(x,25.5,14.5),(1,6,1),{'all':S(an,.07)})
        M.box('body',(x,28,15.5),(1,1,3),{'all':S(an,.07)})
        M.box('body',(x,30,12.5),(1,1,3),{'all':S(an,.07)})
    M.box('body',(7,13,0.5),(2,3,1.5),{'all':S(white,.04)})
    gb=hx('2f8f3a'); gd=hx('e8b923')
    M.box('body',(3.5,14,4.5),(9,4,6),{'all':layer(rows(-1,-1,S(gd,.04)),S(gb,.06)),'up':layer(edge(gd),S(gb,.06))})
    M.box('body',(3.75,9.5,8.8),(8.5,8.6,1.4),{'all':S(hx('c8262c'),.05)})
    meta=[{'model':'reindeer_body','pivot':[8,0,8],'anim':'bob'}]
    for nm,x,z,ph in (('bl',4,2,1),('br',9,2,-1),('fl',4,11,-1),('fr',9,11,1)):
        meta.append({'model':'reindeer_leg_'+nm,'pivot':[x+1.5,9,z+1.5],'anim':'legx','amp':32,'phase':ph})
    finish(M,'reindeer',meta,32); return M

def snowman():
    A=Atlas('snowman',128,64); M=Model(A)
    sn=hx('eef3f8'); sf=lambda x,y,w,h: nz(sn,x,y,.05,5) if hsh(x,y,9)%11 else mix(sn,hx('b8d0e8'),.5)
    cl=hx('18181c'); rd=hx('c8262c')
    btn=lambda rowsl,cx: (lambda x,y,w,h: cl if (x in(cx,cx+1) and y in rowsl) else None)
    M.box('body',(3,0,3),(10,8,10),{'all':sf,'south':layer(btn((2,3,5,6),4),sf)})
    M.box('body',(4,8,4),(8,7,8),{'all':sf,'south':layer(btn((1,2,4,5),3),sf)})
    R=M.box('body',(4.5,15,4.5),(7,6,7),{'all':sf},key='head')
    A.t.ov(R['south'],[".......",".kk.kk.",".kk.kk.",".......","k.....k",".kkkkk."],{'k':cl})
    M.box('body',(7.5,17,11.5),(1,1,3),{'all':S(hx('f08a1e'),.04)})
    M.box('body',(3.75,14,3.75),(8.5,2,8.5),{'all':hstripes(rd,white,1)})
    M.box('body',(9,8.5,12.25),(2,6,1.2),{'all':hstripes(rd,white,2)})
    M.box('body',(3.5,21,3.5),(9,1,9),{'all':S(cl,.04)})
    M.box('body',(5.5,22,5.5),(5,5,5),{'all':S(cl,.04)})
    M.box('body',(5.2,22,5.2),(5.6,1.4,5.6),{'all':S(rd,.04)})
    M.box('body',(7.5,22.2,10.8),(2,1,1),{'all':S(hx('2f8f3a'),.05)})
    M.box('body',(9.6,22.6,10.8),(1,1,1),{'all':S(hx('d62828'),.03)})
    stick=S(hx('5e3a20'),.12,4)
    M.box('arm_a',(-1,11.5,7.5),(5,1,1),{'all':stick},rot=('z',-22.5,(4,12,8)))
    M.box('arm_a',(0.5,12.4,7.5),(1,2,1),{'all':stick},rot=('z',-22.5,(4,12,8)))
    M.box('arm_b',(12,11.5,7.5),(5,1,1),{'all':stick},rot=('z',22.5,(12,12,8)))
    M.box('arm_b',(14.5,12.4,7.5),(1,2,1),{'all':stick},rot=('z',22.5,(12,12,8)))
    meta=[{'model':'snowman_body','pivot':[8,0,8],'anim':'wobble','amp':5},
      {'model':'snowman_arm_a','pivot':[4,12,8],'anim':'armz','amp':25,'phase':1},{'model':'snowman_arm_b','pivot':[12,12,8],'anim':'armz','amp':25,'phase':-1}]
    finish(M,'snowman',meta,27); return M

MOBM={}
def build():
    MOBM['elf']=elf(); MOBM['reindeer']=reindeer(); MOBM['snowman']=snowman()
