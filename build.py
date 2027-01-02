"""Offline build for Sable Large Ship Render Optimizer. Never starts Minecraft or installs mods."""
from pathlib import Path
import os,sys,subprocess,zipfile,hashlib,tempfile,json
root=Path(__file__).resolve().parent
local=root/'build.local.json'
settings=json.loads(local.read_text('utf8')) if local.exists() else {}
def directory(env,key):
 value=os.environ.get(env,settings.get(key))
 if not value:
  raise SystemExit(f'Set {env} or define {key} in build.local.json')
 result=Path(value).expanduser().resolve()
 if not result.is_dir():
  raise SystemExit(f'{env} directory missing: {result}')
 return result
mc=directory('MINECRAFT_HOME','minecraft')
jdk=directory('JAVA_HOME','java_home')/'bin'
probe=os.environ.get('SHIP_RENDERER_PROBE',settings.get('probe'))
if not __debug__:
 raise SystemExit('Do not disable build assertions with python -O')
lib=mc/'libraries'
nf=lib/'net/neoforged/neoforge/21.1.269'
sable=mc/'mods/sable-neoforge-1.21.1-2.0.7.jar'
digest=lambda f:hashlib.sha256(f.read_bytes()).hexdigest()
assert digest(sable)=='ab8727c58c190263d93c7b2b1f0e2fb0a541a1905ad3b3e999a5c254ee2b7716'
import re
version=re.search(r'(?m)^version="([0-9]+\.[0-9]+\.[0-9]+)"$',(root/'resources/META-INF/neoforge.mods.toml').read_text()).group(1)
jar=root/f'sable-large-ship-render-optimizer-{version}.jar'
client_jar=root/f'sable-large-ship-render-optimizer-{version}-client.jar'
def run(*args):
 p=subprocess.run(list(map(str,args)),cwd=tmp,capture_output=True,creationflags=getattr(subprocess,'CREATE_NO_WINDOW',0))
 if p.returncode:
  print((p.stdout+p.stderr).decode(errors='replace')[:3200])
  sys.exit(p.returncode)
 return p.stdout.decode(errors='replace')
with tempfile.TemporaryDirectory(prefix='large-ship-renderer-') as t:
 tmp=Path(t)
 cls=tmp/'classes'
 cls.mkdir()
 with zipfile.ZipFile(sable) as f:
  for key in ['sable-companion','veil-neoforge']:
   (tmp/(key+'.jar')).write_bytes(f.read(next(n for n in f.namelist() if key in n and n.endswith('.jar'))))
 classpath_file=os.environ.get('OPTIMIZER_CLASSPATH_FILE')
 if classpath_file:
  deps=[sable,*tmp.glob('*.jar'),*Path(classpath_file).read_text().strip().split(os.pathsep)]
 else:
  with zipfile.ZipFile(nf/'neoforge-21.1.269-universal.jar') as f:
   (tmp/'extras.jar').write_bytes(f.read('META-INF/jarjar/mixinextras-neoforge-0.5.5.jar'))
  vanilla=next((lib/'net/minecraft/client').rglob('client-1.21.1-*-srg.jar'))
  deps=[lib/'org/lwjgl/lwjgl/3.3.3/lwjgl-3.3.3.jar',lib/'net/neoforged/mergetool/2.0.0/mergetool-2.0.0-api.jar',sable,*tmp.glob('*.jar'),nf/'neoforge-21.1.269-client.jar',nf/'neoforge-21.1.269-universal.jar',vanilla]
  for key in ['net/fabricmc/sponge-mixin','org/joml/joml','it/unimi/dsi/fastutil','org/slf4j/slf4j-api','com/mojang/brigadier','com/mojang/datafixerupper','com/google/guava/guava','com/mojang/logging']:
   deps.append(next((lib/key).rglob('*.jar')))
 cp=os.pathsep.join(map(str,deps))
 run(jdk/'javac','-J-Xmx192m','-J-XX:ActiveProcessorCount=2','-proc:none','--release','21','-encoding','UTF-8','-d',cls,'-cp',cp,*root.glob('src/**/*.java'))
 print('Compiled Java 21',flush=True)
 config=json.loads((root/'resources/large-ship-renderer.mixins.json').read_bytes())
 license_text=(root/'LICENSE').read_bytes().replace(b'\r\n',b'\n')
 common_only_prefixes=('mie/stream/Tracking.class','mie/stream/Tracking$','mie/stream/mixin/TrackingMixin.class','mie/stream/mixin/TrackingMixin$')
 def pack(dest,client_only):
  with zipfile.ZipFile(dest,'w',zipfile.ZIP_DEFLATED) as f:
   f.writestr(zipfile.ZipInfo('LICENSE_large_ship_renderer',(2026,1,1,0,0,0)),license_text)
   for folder in [root/'resources',cls]:
    for file in sorted(folder.rglob('*')):
     if not file.is_file():
      continue
     rel=file.relative_to(folder).as_posix()
     if client_only and rel.startswith(common_only_prefixes):
      continue
     info=zipfile.ZipInfo(rel,(2026,1,1,0,0,0))
     data=file.read_bytes()
     if folder==root/'resources' and rel=='large-ship-renderer.mixins.json' and client_only:
      client_cfg={k:v for k,v in config.items() if k!='mixins'}
      data=(json.dumps(client_cfg,indent=2)).encode('utf8')
     elif folder==root/'resources' and rel=='META-INF/neoforge.mods.toml' and client_only:
      text=data.decode('utf8').replace('side="BOTH"','side="CLIENT"')
      text=re.sub(r'(?m)^description=".*"$','description="Client-side rendering optimization for large Sable ships. Prioritizes nearby non-empty sections on the Sodium rendering path."',text)
      data=text.encode('utf8')
     if folder==root/'resources' and file.suffix in ('.toml','.json'):
      data=data.replace(b'\r\n',b'\n').replace(b'\n',b'\r\n')
     f.writestr(info,data,compress_type=zipfile.ZIP_DEFLATED)
 pack(tmp/'out.jar',False)
 pack(tmp/'out-client.jar',True)
 with zipfile.ZipFile(tmp/'out.jar') as f:
  assert f.testzip()==None
  assert f.read('LICENSE_large_ship_renderer')==license_text
  mods_toml=f.read('META-INF/neoforge.mods.toml')
  assert b'license="BSD-3-Clause"' in mods_toml and b'side="BOTH"' in mods_toml
  for m in [*config.get('mixins',[]),*config['client']]:assert 'mie/stream/mixin/'+m+'.class' in f.namelist()
  for srv_cls in ['mie/stream/Tracking.class','mie/stream/mixin/TrackingMixin.class']:
   assert b'net/minecraft/client/' not in f.read(srv_cls),f'Client reference leaked into {srv_cls}'
 with zipfile.ZipFile(tmp/'out-client.jar') as f:
  assert f.testzip()==None
  assert f.read('LICENSE_large_ship_renderer')==license_text
  mods_toml=f.read('META-INF/neoforge.mods.toml')
  assert b'license="BSD-3-Clause"' in mods_toml and b'side="CLIENT"' in mods_toml and b'side="BOTH"' not in mods_toml
  client_mixins=json.loads(f.read('large-ship-renderer.mixins.json'))
  assert 'mixins' not in client_mixins
  for m in config['client']:assert 'mie/stream/mixin/'+m+'.class' in f.namelist()
  for excluded in ['mie/stream/Tracking.class','mie/stream/mixin/TrackingMixin.class']:assert excluded not in f.namelist()
 def inspect(name):
  return run(jdk/'javap','-J-Xmx96m','-p','-c','-s','-classpath',cp,name)
 data=inspect('dev.ryanhcode.sable.sublevel.render.vanilla.VanillaChunkedSubLevelRenderData')
 for method in ['resize()','setDirty(int, int, int, boolean)','close()','isSectionCompiled(int, int, int)','getRenderSection(net.minecraft.core.SectionPos)','compileSections(net.minecraft.client.PrioritizeChunkUpdates, net.minecraft.client.renderer.chunk.RenderRegionCache, net.minecraft.client.Camera)']:
  assert ' '+method+';' in data,method
 for fld in ['ClientSubLevel subLevel','SectionRenderDispatcher sectionRenderDispatcher','> allRenderSections','Vector3i chunkOrigin','Vector3i size','Vector3d origin']:
  assert fld+';' in data,fld
 assert 'Method resize:()V' in data
 upload=inspect('dev.ryanhcode.sable.sublevel.render.dispatcher.ReachAroundSubLevelRenderDispatcher')
 assert 'preRenderChunks(net.minecraft.client.Camera)' in upload
 assert upload.count('SectionRenderDispatcher.uploadAllPendingUploads:()V')==1
 sd=inspect('net.minecraft.client.renderer.chunk.SectionRenderDispatcher')
 assert 'java.util.Queue<java.lang.Runnable> toUpload;' in sd
 rs=inspect('net.minecraft.client.renderer.chunk.SectionRenderDispatcher$RenderSection')
 assert 'updateGlobalBlockEntities(java.util.Collection<' in rs
 tracking=inspect('dev.ryanhcode.sable.sublevel.system.SubLevelTrackingSystem')
 assert 'net.minecraft.server.level.ServerLevel level;' in tracking
 tick_body=tracking.split('public void tick(dev.ryanhcode.sable.api.sublevel.SubLevelContainer);',1)[1].split('private void sendBoundsUpdates(',1)[0]
 assert tick_body.count('Method dev/ryanhcode/sable/sublevel/SubLevel.logicalPose:()Ldev/ryanhcode/sable/companion/math/Pose3d;')==2
 assert tick_body.count('Method collectPlayers:(Lorg/joml/Vector3d;Ljava/util/Collection;)V')==1
 assert tick_body.count('Method shouldLoad:(Lnet/minecraft/world/entity/player/Player;Lorg/joml/Vector3dc;)Z')==2
 sublevel=inspect('dev.ryanhcode.sable.sublevel.SubLevel')
 assert 'public dev.ryanhcode.sable.companion.math.BoundingBox3dc boundingBox();' in sublevel
 sable_cfg=inspect('dev.ryanhcode.sable.SableConfig')
 assert 'SUB_LEVEL_TRACKING_RANGE;' in sable_cfg
 print('PASS target methods, fields, upload call, invoker, tracking targets')
 if probe:
  lab=Path(probe).expanduser().resolve()
  if len(list((lab/'before').rglob('*.slvl')))!=1:
   raise SystemExit('Expected a single reference ship under SHIP_RENDERER_PROBE/before')
  print(run(sys.executable,'-I','-B',root/'tests/snapshot.py',lab,tmp/'coords.txt').strip())
 else:
  print('Synthetic grid replay (no private snapshot supplied)')
 test=tmp/'tests'
 test.mkdir()
 run(jdk/'javac','-proc:none','--release','21','-cp',cp+os.pathsep+str(cls),'-d',test,root/'tests/Check.java')
 print(run(jdk/'java','-ea','-Xmx96m','-cp',str(test)+os.pathsep+str(cls)+os.pathsep+cp,'mie.stream.Check',*([tmp/'coords.txt'] if probe else [])).strip())
 print(run(sys.executable,'-B','-I',root/'tests/grid.py',tmp,jdk).strip())
 jar.write_bytes((tmp/'out.jar').read_bytes())
 client_jar.write_bytes((tmp/'out-client.jar').read_bytes())
 print(jar.name,digest(jar))
 print(client_jar.name,digest(client_jar))
