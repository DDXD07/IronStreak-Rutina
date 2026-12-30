"""Anatomía de IronStreak: primitivas SDF (elipsoides y conos redondeados) fusionadas suavemente.
Ejes: x = izquierda de la figura, y = arriba, z = delante. Altura ~1.76."""
import numpy as np

MUSCLES = ["NECK","TRAPS","DELTS","CHEST","BICEPS","TRICEPS","FOREARMS","ABS","OBLIQUES","LATS",
           "UPPER_BACK","LOWER_BACK","GLUTES","ABDUCTORS","ADDUCTORS","QUADS","HAMSTRINGS","CALVES","TIBIALIS","PELVIC"]
SKIN = 255
MID = {m:i for i,m in enumerate(MUSCLES)}

def v(*a): return np.array(a, dtype=np.float64)
def nrm(a): a=np.asarray(a,float); return a/np.linalg.norm(a)
def lerp(a,b,t): return a+(b-a)*t

class Ell:
    def __init__(s, c, r, axis=(0,1,0), m=None, k=0.012, sub=False):
        s.c=np.asarray(c,float); s.r=np.asarray(r,float); s.m=m; s.k=k; s.sub=sub
        y=nrm(axis); x=np.cross(y,[0,0,1.0])
        if np.linalg.norm(x)<1e-3: x=np.array([1.0,0,0])
        x=nrm(x); z=nrm(np.cross(x,y))
        s.R=np.stack([x,y,z])  # filas = ejes locales
        rad=s.r.max()+k+0.01; s.lo=s.c-rad; s.hi=s.c+rad
    def sdf(s,P):
        q=(P-s.c)@s.R.T
        k0=np.linalg.norm(q/s.r,axis=-1); k1=np.linalg.norm(q/(s.r*s.r),axis=-1)
        return k0*(k0-1.0)/np.maximum(k1,1e-9)

class Cone:
    def __init__(s, a, b, r1, r2, m=None, k=0.012, sub=False):
        s.a=np.asarray(a,float); s.b=np.asarray(b,float); s.r1=r1; s.r2=r2; s.m=m; s.k=k; s.sub=sub
        rad=max(r1,r2)+k+0.01; s.lo=np.minimum(s.a,s.b)-rad; s.hi=np.maximum(s.a,s.b)+rad
    def sdf(s,P):
        # cono redondeado (iq)
        ba=s.b-s.a; l2=ba@ba; rr=s.r1-s.r2; a2=l2-rr*rr; il2=1.0/l2
        pa=P-s.a; y=pa@ba; z=y-l2
        xv=pa*l2-y[...,None]*ba; x2=(xv*xv).sum(-1); y2=y*y*l2; z2=z*z*l2
        k=np.sign(rr)*rr*rr*x2
        d=np.where(np.sign(z)*a2*z2>k, np.sqrt(x2+z2)*il2-s.r2,
          np.where(np.sign(y)*a2*y2<k, np.sqrt(x2+y2)*il2-s.r1,
                   (np.sqrt(x2*a2*il2)+y*rr)*il2-s.r1))
        return d

P=[]
def add(p, both=True):
    P.append(p)
    if both:
        if isinstance(p,Ell) and abs(p.c[0])>1e-6:
            q=Ell(p.c*[-1,1,1], p.r, (p.R[1]*[-1,1,1]), p.m, p.k, p.sub); P.append(q)
        if isinstance(p,Cone) and (abs(p.a[0])>1e-6 or abs(p.b[0])>1e-6):
            P.append(Cone(p.a*[-1,1,1], p.b*[-1,1,1], p.r1, p.r2, p.m, p.k, p.sub))

# ---------- articulaciones ----------
S=v(0.195,1.385,0); E=v(0.258,1.105,-0.012); W=v(0.292,0.862,0.02)
H=v(0.092,0.88,0); K=v(0.104,0.49,0.012); A=v(0.11,0.085,-0.012)
arm=E-S; fore=W-E; thigh=K-H; shin=A-K
armL=np.linalg.norm(arm); foreL=np.linalg.norm(fore); thL=np.linalg.norm(thigh); shL=np.linalg.norm(shin)

# ---------- cabeza y cara ----------
add(Ell(v(0,1.64,0.006), v(0.086,0.11,0.096), k=0.03))
add(Ell(v(0,1.668,-0.016), v(0.084,0.088,0.088), k=0.03))
add(Ell(v(0,1.578,0.03), v(0.062,0.048,0.068), k=0.022))
add(Ell(v(0,1.548,0.068), v(0.024,0.019,0.02), k=0.016))
add(Cone(v(0,1.658,0.094), v(0,1.618,0.111), 0.009, 0.013, k=0.008))
add(Ell(v(0,1.613,0.102), v(0.018,0.01,0.012), k=0.006))
add(Ell(v(0.031,1.661,0.091), v(0.019,0.012,0.013), k=0.012, sub=True))
add(Ell(v(0.031,1.659,0.083), v(0.011,0.011,0.011), k=0.004))
add(Ell(v(0.029,1.68,0.09), v(0.026,0.008,0.012), k=0.01))
add(Ell(v(0.052,1.636,0.07), v(0.02,0.014,0.016), k=0.016))
add(Ell(v(0,1.588,0.094), v(0.02,0.0055,0.008), k=0.005, ))
add(Ell(v(0,1.577,0.092), v(0.017,0.006,0.008), k=0.005))
add(Ell(v(0.089,1.645,-0.006), v(0.009,0.028,0.018), k=0.009))
# ---------- tronco (base) ----------
add(Cone(v(0,1.43,-0.006), v(0,1.585,0.0), 0.05, 0.045, k=0.025))
add(Ell(v(0,1.305,-0.012), v(0.163,0.142,0.09), k=0.04))
add(Cone(v(0.02,1.428,0.028), v(0.16,1.42,0.0), 0.022, 0.026, k=0.03))   # hombro/clavícula suave
add(Ell(v(0,1.16,-0.006), v(0.143,0.14,0.086), k=0.04))
add(Ell(v(0,1.02,0), v(0.123,0.13,0.078), k=0.04))
add(Ell(v(0,0.9,-0.006), v(0.135,0.1,0.086), k=0.035))
add(Ell(v(0,0.995,0.08), v(0.008,0.01,0.012), k=0.005, sub=True))            # ombligo
# ---------- brazos (base) ----------
add(Ell(S, v(0.05,0.05,0.05), k=0.03))
add(Cone(S, E, 0.034, 0.029, k=0.02))
add(Ell(E, v(0.033,0.036,0.033), k=0.02))
add(Cone(E, W, 0.03, 0.021, k=0.018))
fd=nrm(fore)
add(Ell(W+fd*0.045+v(0,0,0.002), v(0.013,0.046,0.031), axis=fd, k=0.014))     # palma
knuck=W+fd*0.088
for dz,L,r in [(0.019,0.064,0.0085),(0.0065,0.074,0.0088),(-0.006,0.071,0.0086),(-0.018,0.058,0.0078)]:
    a=knuck+v(0,0,dz); b=a+nrm(fd+v(-0.18,0,0.06))*L
    add(Cone(a,b,r,r*0.82,k=0.006))
add(Cone(W+fd*0.025+v(0.002,0,0.026), W+fd*0.06+v(-0.012,-0.02,0.058), 0.011, 0.0085, k=0.008))  # pulgar
# ---------- piernas (base) ----------
add(Cone(H, K, 0.06, 0.045, k=0.03))
add(Ell(K+v(0,0,0.012), v(0.045,0.05,0.045), k=0.02))
add(Ell(K+v(0,0.006,0.044), v(0.022,0.027,0.012), k=0.012))                   # rótula
add(Cone(K, A, 0.041, 0.028, k=0.02))
add(Ell(A, v(0.031,0.03,0.031), k=0.015))
add(Cone(A+v(0,-0.058,-0.03), A+v(0.006,-0.066,0.13), 0.033, 0.026, k=0.022)) # pie
add(Ell(A+v(0,-0.044,0.05), v(0.038,0.03,0.07), k=0.02))
add(Ell(A+v(0.002,-0.071,0.147), v(0.037,0.015,0.021), k=0.01))
add(Cone(lerp(K,A,0.8)+v(0,0,-0.03), A+v(0,0.01,-0.036), 0.012, 0.011, k=0.012))  # Aquiles

# ---------- músculos ----------
m=MID
add(Cone(v(0.058,1.6,-0.006), v(0.016,1.45,0.05), 0.016, 0.014, m=m["NECK"]))                     # ECM
add(Ell(v(0.08,1.445,-0.032), v(0.074,0.04,0.045), axis=(-0.6,1,0), m=m["TRAPS"], k=0.016))
add(Cone(v(0.03,1.53,-0.035), v(0.16,1.42,-0.02), 0.028, 0.018, m=m["TRAPS"], k=0.016))
add(Ell(v(0,1.34,-0.08), v(0.07,0.1,0.026), m=m["TRAPS"]), both=False)
add(Ell(v(0.042,1.22,-0.083), v(0.035,0.07,0.022), axis=(0.4,1,0), m=m["TRAPS"]))
ad=nrm(arm)+v(0,1.6,0)
add(Ell(S+v(0.002,-0.026,0.036), v(0.034,0.07,0.034), axis=ad, m=m["DELTS"]))
add(Ell(S+v(0.036,-0.03,0.0), v(0.035,0.076,0.04), axis=ad, m=m["DELTS"]))
add(Ell(S+v(0.006,-0.026,-0.036), v(0.034,0.07,0.034), axis=ad, m=m["DELTS"]))
add(Ell(v(0.074,1.337,0.068), v(0.085,0.034,0.03), axis=(0.25,1,0), m=m["CHEST"]))
add(Ell(v(0.08,1.287,0.066), v(0.09,0.06,0.038), axis=(0.35,1,0), m=m["CHEST"]))
for y in (1.225,1.19,1.155):
    add(Ell(v(0.134,y,0.046), v(0.024,0.011,0.018), axis=(1,0.45,0), m=m["CHEST"], k=0.008))     # serrato
for y,z in ((1.17,0.07),(1.105,0.066),(1.04,0.064),(0.975,0.064)):
    add(Ell(v(0.034,y,z), v(0.036,0.035,0.015), m=m["ABS"], k=0.007))
add(Ell(v(0,0.905,0.07), v(0.058,0.056,0.016), m=m["ABS"], k=0.012), both=False)
add(Ell(v(0.108,1.03,0.034), v(0.042,0.11,0.054), axis=(-0.25,1,0), m=m["OBLIQUES"], k=0.014))
add(Ell(v(0.12,1.16,-0.046), v(0.07,0.155,0.04), axis=(0.35,1,0), m=m["LATS"], k=0.014))
add(Ell(v(0.15,1.29,-0.052), v(0.034,0.024,0.03), axis=(1,0.3,0), m=m["LATS"]))                   # redondo mayor
add(Ell(v(0.06,1.28,-0.077), v(0.04,0.064,0.024), axis=(0.5,1,0), m=m["UPPER_BACK"]))
add(Ell(v(0.11,1.295,-0.074), v(0.05,0.05,0.024), m=m["UPPER_BACK"]))
add(Cone(v(0.03,0.9,-0.07), v(0.032,1.17,-0.076), 0.024, 0.018, m=m["LOWER_BACK"]))
add(Ell(v(0.074,0.852,-0.068), v(0.084,0.095,0.06), axis=(0.2,1,0), m=m["GLUTES"], k=0.016))
add(Ell(v(0.14,0.935,-0.024), v(0.044,0.06,0.05), m=m["ABDUCTORS"]))
td=thigh
add(Ell(v(0.143,0.875,0.03), v(0.024,0.05,0.024), axis=td, m=m["ABDUCTORS"]))                      # TFL
add(Cone(lerp(H,K,0.12)+v(0.005,0,0.046), lerp(H,K,0.86)+v(0,0,0.04), 0.034, 0.027, m=m["QUADS"]))
add(Ell(lerp(H,K,0.55)+v(0.035,0,0.014), v(0.04,thL*0.33,0.045), axis=td, m=m["QUADS"]))
add(Ell(lerp(H,K,0.8)+v(-0.027,0,0.03), v(0.032,0.06,0.033), axis=td, m=m["QUADS"]))
add(Ell(lerp(H,K,0.32)+v(-0.04,0,0.005), v(0.04,thL*0.32,0.045), axis=td+v(0.15,0,0), m=m["ADDUCTORS"]))
add(Ell(lerp(H,K,0.55)+v(0.02,0,-0.035), v(0.035,thL*0.38,0.035), axis=td, m=m["HAMSTRINGS"]))
add(Ell(lerp(H,K,0.55)+v(-0.02,0,-0.035), v(0.033,thL*0.37,0.033), axis=td, m=m["HAMSTRINGS"]))
sd=shin
add(Ell(lerp(K,A,0.28)+v(-0.015,0,-0.029), v(0.03,0.085,0.031), axis=sd, m=m["CALVES"]))
add(Ell(lerp(K,A,0.26)+v(0.018,0,-0.027), v(0.027,0.075,0.028), axis=sd, m=m["CALVES"]))
add(Ell(lerp(K,A,0.52)+v(0,0,-0.021), v(0.039,0.1,0.03), axis=sd, m=m["CALVES"]))
add(Ell(lerp(K,A,0.4)+v(0.012,0,0.028), v(0.018,0.11,0.018), axis=sd, m=m["TIBIALIS"]))
add(Ell(lerp(S,E,0.55)+v(0.004,0,0.03), v(0.03,armL*0.38,0.03), axis=arm, m=m["BICEPS"]))
add(Ell(lerp(S,E,0.75)+v(0.013,0,0.012), v(0.025,0.05,0.025), axis=arm, m=m["BICEPS"]))
add(Ell(lerp(S,E,0.45)+v(-0.004,0,-0.03), v(0.03,armL*0.4,0.03), axis=arm, m=m["TRICEPS"]))
add(Ell(lerp(S,E,0.4)+v(0.022,0,-0.02), v(0.026,armL*0.3,0.026), axis=arm, m=m["TRICEPS"]))
add(Ell(lerp(E,W,0.33)+v(-0.008,0,0.012), v(0.03,foreL*0.36,0.028), axis=fore, m=m["FOREARMS"]))
add(Ell(lerp(E,W,0.28)+v(0.014,0,0.006), v(0.03,foreL*0.38,0.03), axis=fore, m=m["FOREARMS"]))

def scene(Pts, prims=None):
    prims = prims or P
    d=np.full(Pts.shape[:-1], 1e3)
    for p in prims:
        mask=np.all((Pts>=p.lo)&(Pts<=p.hi),axis=-1)
        if not mask.any(): continue
        di=p.sdf(Pts[mask]); dd=d[mask]; k=p.k
        if p.sub:
            # resta suave
            h=np.clip(0.5-0.5*(dd+di)/k,0,1); dd=dd*(1-h)+(-di)*h+k*h*(1-h)
        else:
            h=np.maximum(k-np.abs(dd-di),0)/k; dd=np.minimum(dd,di)-h*h*k*0.25
        d[mask]=dd
    return d

def owner(Pts):
    """músculo (o piel) dueño de cada punto: la primitiva más 'dentro'."""
    best=np.full(Pts.shape[0],1e3); own=np.full(Pts.shape[0],SKIN,dtype=np.int32)
    for p in P:
        if p.sub: continue
        mask=np.all((Pts>=p.lo)&(Pts<=p.hi),axis=-1)
        if not mask.any(): continue
        di=p.sdf(Pts[mask]) - (0.005 if p.m is not None else 0.0)
        upd=di<best[mask]
        idx=np.where(mask)[0][upd]
        best[idx]=di[upd]; own[idx]=SKIN if p.m is None else p.m
    return own
