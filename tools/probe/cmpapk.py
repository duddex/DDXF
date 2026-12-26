import sys,zipfile,hashlib
a,b=(zipfile.ZipFile(x) for x in sys.argv[1:3]); A=a.infolist(); B=b.infolist()
print(len(A),len(B),'same order:',[i.filename for i in A]==[i.filename for i in B])
B={i.filename:i for i in B}
for i in A:
    j=B.get(i.filename)
    if j is None: print('only first',i.filename); continue
    if i.CRC!=j.CRC: print('CONTENT',i.filename,i.file_size,j.file_size)
    elif (i.compress_size,i.header_offset,i.extra,i.date_time,i.external_attr,i.create_system)!=(j.compress_size,j.header_offset,j.extra,j.date_time,j.external_attr,j.create_system): print('zip',i.filename,(i.compress_size,i.header_offset,len(i.extra),i.date_time,i.external_attr,i.create_system),(j.compress_size,j.header_offset,len(j.extra),j.date_time,j.external_attr,j.create_system)); break
