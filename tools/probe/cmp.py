import sys,os,array,math
g,a=sys.argv[1:]; res=[]; miss=set(os.listdir(g))^set(os.listdir(a)); exact=0
for n in sorted(set(os.listdir(g))&set(os.listdir(a))):
    b=[]
    for d in (g,a):
        x=array.array('f'); x.frombytes(open(os.path.join(d,n),'rb').read()); b.append(x)
    x,y=b
    if x==y: exact+=1; continue
    if len(x)!=len(y): print("len",n); continue
    pr=max(max(x),-min(x)); e=[p-q for p,q in zip(x,y)]; pe=max(max(e),-min(e))
    rr=math.sqrt(math.fsum(p*p for p in x)); re=math.sqrt(math.fsum(p*p for p in e))
    ra=math.sqrt(math.fsum(p*p for p in y))
    db=lambda n,d:20*math.log10(max(n,1e-30)/max(d,1e-30))
    res.append((db(pe,pr),db(re,rr),db(ra,rr),n))
res.sort(); print("compared",len(res)+exact,"exact",exact,"unmatched files",len(miss))
if res:
    print("median peak err dB",res[len(res)//2][0],"above -70:",sum(r[0]>-70 for r in res),"above -40:",sum(r[0]>-40 for r in res))
    for r in res[-15:]: print("peak %.1f rms %.1f level diff %.3f dB %s"%r)
