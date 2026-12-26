import struct,zipfile,sys,re
def secs(d):
    o=struct.unpack_from('<Q',d,40)[0]; es,n,si=struct.unpack_from('<HHH',d,58)
    S=[struct.unpack_from('<IIQQQQIIQQ',d,o+i*es) for i in range(n)]; st=S[si]; r={}
    for s in S:
        p=st[4]+s[0]; r[d[p:d.index(b'\0',p)].decode()]=b'' if s[1]==8 else d[s[4]:s[4]+s[5]]
    return r
n='lib/arm64-v8a/libddxf.so'; a,b=(zipfile.ZipFile(x).read(n) for x in sys.argv[1:3]); A,B=secs(a),secs(b)
for k in dict.fromkeys(list(A)+list(B)):
    x,y=A.get(k),B.get(k)
    if x!=y: print(k,None if x is None else len(x),None if y is None else len(y))
for k in('.comment','.rodata'):
    if A.get(k)!=B.get(k): 
        f=lambda z:set(re.findall(rb'[ -~]{6,}',z.get(k,b'')))
        print(k,'only first',list(f(A)-f(B))[:10],'only second',list(f(B)-f(A))[:10])
