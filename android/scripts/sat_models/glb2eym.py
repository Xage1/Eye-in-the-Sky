import sys,json,struct,subprocess,os,tempfile,numpy as np
DEC='/home/claude/dbuild/draco_decoder'
CT={5120:np.int8,5121:np.uint8,5122:np.int16,5123:np.uint16,5125:np.uint32,5126:np.float32}
NC={'SCALAR':1,'VEC2':2,'VEC3':3,'VEC4':4,'MAT4':16}
def load(path):
    b=open(path,'rb').read()
    n=struct.unpack('<I',b[12:16])[0]; j=json.loads(b[20:20+n]); off=20+n
    bin_=b''
    if off<len(b):
        m=struct.unpack('<I',b[off:off+4])[0]; bin_=b[off+8:off+8+m]
    return j,bin_
def bv_bytes(j,bin_,i):
    v=j['bufferViews'][i]; o=v.get('byteOffset',0); return bin_[o:o+v['byteLength']],v
def accessor(j,bin_,i):
    a=j['accessors'][i]; nc=NC[a['type']]; dt=CT[a['componentType']]
    if 'bufferView' not in a: return np.zeros((a['count'],nc),dt)
    raw,v=bv_bytes(j,bin_,a['bufferView']); o=a.get('byteOffset',0); st=v.get('byteStride',0)
    isz=np.dtype(dt).itemsize*nc
    if st and st!=isz:
        arr=np.frombuffer(raw,np.uint8)
        out=np.empty((a['count'],nc),dt)
        for k in range(a['count']): out[k]=np.frombuffer(raw[o+k*st:o+k*st+isz],dt)
    else:
        out=np.frombuffer(raw,dt,count=a['count']*nc,offset=o).reshape(-1,nc)
    out=out.astype(np.float64) if a.get('normalized') else out
    if a.get('normalized'):
        info={5120:127.,5121:255.,5122:32767.,5123:65535.}[a['componentType']]; out=np.maximum(out/info,-1) if dt in(np.int8,np.int16) else out/info
    return out
def draco(j,bin_,prim):
    ext=prim['extensions']['KHR_draco_mesh_compression']
    raw,_=bv_bytes(j,bin_,ext['bufferView'])
    with tempfile.TemporaryDirectory() as d:
        open(d+'/a.drc','wb').write(raw)
        subprocess.run([DEC,'-i',d+'/a.drc','-o',d+'/a.obj'],check=True,capture_output=True)
        V=[];N=[];F=[]
        for ln in open(d+'/a.obj'):
            if ln.startswith('v '): V.append(ln.split()[1:4])
            elif ln.startswith('vn '): N.append(ln.split()[1:4])
            elif ln.startswith('f '): F.append(ln.split()[1:4])
    V=np.array(V,float);N=np.array(N,float) if N else None
    corners=[];
    for f in F:
        for c in f:
            p=c.split('/'); corners.append((int(p[0])-1,int(p[2])-1 if len(p)>2 and p[2] else -1))
    cs=np.array(corners); u,inv=np.unique(cs,axis=0,return_inverse=True)
    pos=V[u[:,0]]; nrm=N[u[:,1]] if N is not None and (u[:,1]>=0).all() else None
    return pos,nrm,inv.reshape(-1,3).astype(np.int64)
def nodemat(n):
    if 'matrix' in n: return np.array(n['matrix'],float).reshape(4,4).T
    T=np.eye(4);S=np.eye(4);R=np.eye(4)
    t=n.get('translation',[0,0,0]);s=n.get('scale',[1,1,1]);q=n.get('rotation',[0,0,0,1])
    T[:3,3]=t;S[0,0],S[1,1],S[2,2]=s
    x,y,z,w=q;R[:3,:3]=[[1-2*(y*y+z*z),2*(x*y-z*w),2*(x*z+y*w)],[2*(x*y+z*w),1-2*(x*x+z*z),2*(y*z-x*w)],[2*(x*z-y*w),2*(y*z+x*w),1-2*(x*x+y*y)]]
    return T@R@S
def convert(path,maxtri=None):
    j,bin_=load(path)
    out=[]  # (pos,nrm,tris,rgb)
    scene=j['scenes'][j.get('scene',0)]
    def walk(ni,M):
        n=j['nodes'][ni];M=M@nodemat(n)
        if 'mesh' in n:
            for prim in j['meshes'][n['mesh']]['primitives']:
                if prim.get('mode',4)!=4: continue
                if 'extensions' in prim and 'KHR_draco_mesh_compression' in prim['extensions']:
                    pos,nrm,tri=draco(j,bin_,prim)
                else:
                    pos=accessor(j,bin_,prim['attributes']['POSITION']).astype(float)
                    nrm=accessor(j,bin_,prim['attributes']['NORMAL']).astype(float) if 'NORMAL' in prim['attributes'] else None
                    tri=accessor(j,bin_,prim['indices']).reshape(-1,3).astype(np.int64) if 'indices' in prim else np.arange(len(pos)).reshape(-1,3)
                mat=j.get('materials',[{}])[prim.get('material',0)] if j.get('materials') else {}
                pbr=mat.get('pbrMetallicRoughness',{});c=pbr.get('baseColorFactor',[.7,.7,.7,1])[:3]
                em=mat.get('emissiveFactor',[0,0,0])
                if 'baseColorTexture' in pbr:
                    try:
                        import io
                        from PIL import Image
                        tx=j['textures'][pbr['baseColorTexture']['index']]
                        src=tx.get('source',None)
                        if src is None: src=tx['extensions']['EXT_texture_webp']['source']
                        raw,_=bv_bytes(j,bin_,j['images'][src]['bufferView'])
                        im=Image.open(io.BytesIO(raw)).convert('RGB').resize((16,16))
                        avg=np.asarray(im,float).reshape(-1,3).mean(0)/255.0
                        c=list((avg**2.2)*np.array(pbr.get('baseColorFactor',[1,1,1,1])[:3]))
                    except Exception as e:
                        print('tex fail',e)
                P=(M[:3,:3]@pos.T).T+M[:3,3]
                if nrm is not None:
                    NM=np.linalg.inv(M[:3,:3]).T; nrm=(NM@nrm.T).T; nrm/=np.maximum(np.linalg.norm(nrm,axis=1,keepdims=True),1e-9)
                out.append((P,nrm,tri,np.array(c),mat.get('alphaMode','OPAQUE'),pbr.get('metallicFactor',0.5),'baseColorTexture' in pbr))
        for c in n.get('children',[]): walk(c,M)
    for r in scene['nodes']: walk(r,np.eye(4))
    return out
def pack(out,path,name,real_m):
    allp=np.concatenate([o[0] for o in out]);lo=allp.min(0);hi=allp.max(0);ctr=(lo+hi)/2;half=(hi-lo)/2;sc=half.max()
    print(name,'bbox',(hi-lo),'tris',sum(len(o[2]) for o in out))
    chunks=[];cv=[];ci=[];nv=0
    def flush():
        nonlocal cv,ci,nv
        if nv: chunks.append((np.concatenate(cv),np.concatenate(ci)));cv=[];ci=[];nv=0
    for P,N,T,c,am,metal,tex in out:
        if am=='BLEND' and c.mean()<0.0: continue
        if N is None:
            N=np.zeros_like(P);fn=np.cross(P[T[:,1]]-P[T[:,0]],P[T[:,2]]-P[T[:,0]])
            for k in range(3): np.add.at(N,T[:,k],fn)
            N/=np.maximum(np.linalg.norm(N,axis=1,keepdims=True),1e-9)
        q=np.clip(np.round((P-ctr)/sc*32767),-32767,32767).astype('<i2')
        nb=np.clip(np.round(N*127),-127,127).astype('i1')
        rgb=np.clip(np.round(np.power(np.clip(c,0,1),1/2.2)*255),0,255).astype('u1')  # glTF factors are linear -> store sRGB
        rgbs=np.tile(rgb,(len(P),1))
        V=np.empty(len(P),dtype=[('p','<i2',3),('n','i1',3),('c','u1',3)]);V['p']=q;V['n']=nb;V['c']=rgbs
        # split triangles in groups so chunk verts <= 65000
        if nv+len(P)>65000: flush()
        if len(P)>65000: raise SystemExit('primitive too large '+str(len(P)))
        cv.append(V);ci.append((T+nv).astype('<u2').reshape(-1));nv+=len(P)
    flush()
    with open(path,'wb') as f:
        f.write(b'EYM1');f.write(struct.pack('<3f',*(half/sc)));f.write(struct.pack('<f',real_m));f.write(struct.pack('<I',len(chunks)))
        for V,I in chunks:
            f.write(struct.pack('<II',len(V),len(I)));f.write(V.tobytes());f.write(I.tobytes())
    print('wrote',path,os.path.getsize(path)//1024,'KB chunks',len(chunks),'halfext',half/sc)
if __name__=='__main__':
    src,dst,name,real=sys.argv[1:5]
    pack(convert(src),dst,name,float(real))
