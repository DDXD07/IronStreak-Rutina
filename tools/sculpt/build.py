import numpy as np, time, struct, sys
sys.path.insert(0,'/home/claude/sculpt')
from anatomy import *
from skimage import measure
import fast_simplification

VOX=float(sys.argv[1]) if len(sys.argv)>1 else 0.0032
TARGET=int(sys.argv[2]) if len(sys.argv)>2 else 200000
lo=np.array([-0.40,-0.01,-0.15]); hi=np.array([0.40,1.79,0.20])
nx,ny,nz=[int(np.ceil((hi[i]-lo[i])/VOX))+1 for i in range(3)]
print('grid',nx,ny,nz, nx*ny*nz/1e6,'M', 'prims',len(P)); t0=time.time()
xs=lo[0]+np.arange(nx)*VOX; ys=lo[1]+np.arange(ny)*VOX; zs=lo[2]+np.arange(nz)*VOX
vol=np.empty((nx,ny,nz),np.float32)
X,Z=np.meshgrid(xs,zs,indexing='ij')
CH=24
for j0 in range(0,ny,CH):
    j1=min(ny,j0+CH); Y=ys[j0:j1]
    pts=np.stack(np.broadcast_arrays(X[:,None,:],Y[None,:,None],Z[:,None,:]),-1)
    vol[:,j0:j1,:]=scene(pts)
print('sdf',round(time.time()-t0,1),'s')
verts,faces,_,_=measure.marching_cubes(vol,0.0,spacing=(VOX,VOX,VOX))
verts=verts+lo
print('mc',len(verts),'v',len(faces),'f',round(time.time()-t0,1),'s')
red=1-TARGET/len(faces)
if red>0:
    verts,faces=fast_simplification.simplify(verts.astype(np.float32),faces.astype(np.int32),target_reduction=red)
print('simplified',len(verts),len(faces))
verts=verts.astype(np.float64)
# normales suaves por gradiente del SDF
e=0.0008
g=np.stack([scene(verts+np.eye(3)[i]*e)-scene(verts-np.eye(3)[i]*e) for i in range(3)],-1)
n=g/np.maximum(np.linalg.norm(g,axis=-1,keepdims=True),1e-9)
# orientar triángulos hacia fuera
tri_n=np.cross(verts[faces[:,1]]-verts[faces[:,0]],verts[faces[:,2]]-verts[faces[:,0]])
flip=(tri_n*n[faces].mean(1)).sum(-1)<0
faces[flip]=faces[flip][:,[0,2,1]]
# dueño (músculo) y oclusión ambiental
own=owner(verts)
occ=np.zeros(len(verts))
for i in range(1,6):
    h=0.009*i
    occ+= (h-scene(verts+n*h))/(2**(i-1))
ao=np.clip(1-2.2*occ,0,1)
print('ao/owner',round(time.time()-t0,1),'s', 'owned', np.bincount(np.where(own==255,20,own),minlength=21))
# suelo pélvico: elipsoide aparte (se dibuja a través del cuerpo)
def ellmesh(c,r,st=14,sl=20):
    V=[];N=[];F=[]
    for i in range(st+1):
        th=np.pi*i/st
        for j in range(sl+1):
            ph=2*np.pi*j/sl; u=np.array([np.sin(th)*np.cos(ph),np.cos(th),np.sin(th)*np.sin(ph)])
            V.append(c+u*r); nn=u/r; N.append(nn/np.linalg.norm(nn))
    row=sl+1
    for i in range(st):
        for j in range(sl):
            a=i*row+j; b=a+row
            F.append([a,a+1,b]); F.append([a+1,b+1,b])
    return np.array(V),np.array(N),np.array(F)
pv,pn,pf=ellmesh(np.array([0,0.81,0.0]),np.array([0.052,0.016,0.046]))
base=len(verts); pelvic_start=len(faces)
verts=np.vstack([verts,pv]); n=np.vstack([n,pn]); faces=np.vstack([faces,pf+base])
own=np.concatenate([own,np.full(len(pv),MID["PELVIC"])]); ao=np.concatenate([ao,np.ones(len(pv))])
# exportar
bmin=verts.min(0); bmax=verts.max(0)
q=np.round((verts-bmin)/(bmax-bmin)*65535-32768).astype(np.int16)
nq=np.round(n*127).astype(np.int8)
out=open(sys.argv[3] if len(sys.argv)>3 else '/home/claude/sculpt/body.bin','wb')
out.write(b'IRB1'); out.write(struct.pack('<iii',len(verts),len(faces),pelvic_start))
out.write(struct.pack('<6f',*bmin,*bmax))
rec=np.zeros(len(verts),dtype=[('p','<i2',3),('n','i1',3),('id','u1'),('ao','u1'),('pad','u1')])
rec['p']=q; rec['n']=nq; rec['id']=own.astype(np.uint8); rec['ao']=np.round(ao*255).astype(np.uint8)
out.write(rec.tobytes()); out.write(faces.astype('<u4').tobytes()); out.close()
print('done', len(verts),'verts', len(faces),'tris', round(time.time()-t0,1),'s')
