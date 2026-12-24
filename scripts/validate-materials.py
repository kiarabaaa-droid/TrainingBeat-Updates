#!/usr/bin/env python3
"""Validate the independently published, read-only workout catalog."""
import hashlib,json,pathlib,re,sys
root=pathlib.Path(__file__).resolve().parents[1]

def check(cond,msg):
 if not cond: raise ValueError(msg)

def verified(path,size,digest,pattern,max_size):
 check(isinstance(path,str) and re.fullmatch(pattern,path) and '..' not in path,'invalid path '+str(path))
 f=root/path
 check(f.is_file() and f.resolve().is_relative_to(root/'materials'),'missing or unsafe path '+path)
 b=f.read_bytes();check(type(size) is int and 0<size<=max_size and len(b)==size,'file length mismatch '+path)
 check(isinstance(digest,str) and hashlib.sha256(b).hexdigest()==digest,'SHA-256 mismatch '+path)
 return b

def bound(v,lo,hi):return type(v) is int and lo<=v<=hi

def string(v,limit):return isinstance(v,str) and 0<len(v.strip())<=limit

def main():
 catalog=json.loads((root/'materials/index.json').read_text());check(catalog['schemaVersion']==1,'catalog schema');check(isinstance(catalog['items'],list) and len(catalog['items'])<=200,'catalog item count');ids=set();total_photos=0
 for entry in catalog['items']:
  id=entry['id'];check(re.fullmatch(r'[a-z0-9][a-z0-9-]{0,63}',id) and id not in ids,'invalid or duplicate plan id');ids.add(id)
  check(string(entry['name'],120) and string(entry['description'],1000),'name/description');prefix='materials/'+id+'/'
  raw=verified(entry['path'],entry['size'],entry['sha256'],re.escape(prefix)+r'plan\.json',512*1024)
  p=json.loads(raw);check(p['schemaVersion']==1 and p['id']==id and p['name']==entry['name'],'plan identity mismatch');check(bound(p['rounds'],1,50),'rounds'); moves=p['moves'];check(isinstance(moves,list) and 0<len(moves)<=200 and len(moves)==entry['moveCount'],'move count');time=0;source_time=0;images={};move_ids=set()
  for m in moves:
   check(string(m['id'],120) and m['id'] not in move_ids,'move id');move_ids.add(m['id']);check(string(m['name'],100) and isinstance(m['note'],str) and len(m['note'])<=1000,'move text')
   check(bound(m['seconds'],1,3600) and bound(m['rest'],0,3600) and bound(m['bpm'],0,240),'move timing');check(type(m['photo']) is bool,'photo mode')
   # Source video timing is independent of customized training duration.
   if 'sourceStart' in m or 'sourceEnd' in m:
    check(bound(m.get('sourceStart'),0,86400) and bound(m.get('sourceEnd'),1,86400) and m['sourceStart']==source_time and m['sourceEnd']>source_time,'discontinuous source timeline')
    source_time=m['sourceEnd']
   time+=m['seconds']+m['rest'];path=m.get('image','')
   if path:
    info=(m['imageSize'],m['imageSha256']);check(path not in images or images[path]==info,'image hash collision');images[path]=info
    data=verified(path,*info,re.escape(prefix)+r'photos/[a-z0-9-]+\.jpg',2*1024*1024);check(data[:3]==b'\xff\xd8\xff' and data[-2:]==b'\xff\xd9','not a complete JPEG')
  total=time*p['rounds']-moves[-1]['rest'];check(total==p['seconds']==entry['seconds'],'total duration mismatch');check(sum(v[0] for v in images.values())<=24*1024*1024,'plan photo size limit');total_photos+=len(images)
  print(f'{id}: {len(moves)} moves, {len(images)} distinct photos, {total}s; verified')
 print(f'Validated {len(ids)} plans; {total_photos} distinct photos across plans')
if __name__=='__main__':
 try: main()
 except Exception as e: print('ERROR:',e,file=sys.stderr);sys.exit(1)
