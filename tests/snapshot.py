import gzip,io,struct,itertools,math
def decode(raw):
 f=io.BytesIO(raw)
 def val(k):
  if 1<=k<=6:return struct.unpack('>'+'bhiqfd'[k-1],f.read([0,1,2,4,8,4,8][k]))[0]
  if k==8:return f.read(struct.unpack('>H',f.read(2))[0]).decode('utf8','replace')
  if k in (7,11,12):return f.read(val(3)*{7:1,11:4,12:8}[k])
  if k==9:
   tag=val(1);return [val(tag) for _ in range(val(3))]
  if k==10:
   out={}
   while (tag:=val(1)):
    key=val(8);out[key]=val(tag)
   return out
  raise ValueError(k)
 assert val(1)==10
 val(8);return val(10)
from pathlib import Path
import sys
lab=Path(sys.argv[1])
d=decode(gzip.decompress(next((lab/'before').rglob('*.slvl')).read_bytes()))
c=d['plot']['chunks']
coords={(int(k)&0xffffffff,int(j)-4,int(k)>>32) for k,h in c.items() for j,t in h['sections'].items() if any(s['Name']!='minecraft:air' for s in t['block_states']['palette'])}
lo=list(map(min,zip(*coords)));hi=list(map(max,zip(*coords)))
n=math.prod(b-a+1 for a,b in zip(lo,hi))
assert n==185600 and len(coords)==17156 and len(c)==2776
Path(sys.argv[2]).write_text(''.join('%d %d %d\n'%cell for cell in sorted(coords)),encoding='ascii')
print('Verified snapshot:',n,'positions,',len(coords),'occupied,',len(c),'chunks')
