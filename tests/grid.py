"""Run production Grid against fake block/renderer types, in a separate temporary classpath."""
from pathlib import Path
import sys,subprocess
root=Path(__file__).resolve().parents[1]
tmp=Path(sys.argv[1])/'sim'
tmp.mkdir()
jdk=Path(sys.argv[2])
def java(fqcn,body):
 pkg,n=fqcn.rsplit('.',1)
 f=tmp/(n+'.java')
 f.write_text('package '+pkg+';\n'+body,encoding='utf8')
java('org.slf4j.LoggerFactory','public class LoggerFactory {public static LoggerFactory getLogger(String s){return new LoggerFactory();}public void info(String s,Object... a){}}')
java('com.mojang.blaze3d.systems.RenderSystem','public class RenderSystem {public static boolean isOnRenderThread(){return true;} public static void assertOnRenderThread(){}}')
java('org.joml.Vector3d','public class Vector3d {public double x,y,z; public Vector3d(double a,double b,double c){x=a;y=b;z=c;}}')
java('net.minecraft.client.Minecraft','public class Minecraft { public static Minecraft getInstance(){return new Minecraft();} public void execute(Runnable r){r.run();}}')
java('net.minecraft.client.Camera','public class Camera {public org.joml.Vector3d getPosition(){return new org.joml.Vector3d(0,0,0);}}')
java('it.unimi.dsi.fastutil.objects.ObjectList','public class ObjectList<T> extends java.util.ArrayList<T>{}')
java('net.minecraft.world.level.chunk.status.ChunkStatus','public enum ChunkStatus { FULL }')
java('net.minecraft.world.level.chunk.LevelChunk',"""
public class LevelChunk {
 public int x,z;
 public boolean air;
 public LevelChunk[] getSections(){return new LevelChunk[]{this};}
 public boolean hasOnlyAir(){return air;}
 public LevelChunk getSection(int i){return this;}
 public int getSectionIndexFromSectionY(int y){return y;}
 public int getSectionYFromSectionIndex(int i){return i;}
 public LevelChunk getPos(){return this;}
 public LevelChunk getChunk(){return this;}
}
""")
java('dev.ryanhcode.sable.sublevel.ClientSubLevel',"""
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
public class ClientSubLevel {
 public boolean finalized;
 public LevelChunk section=new LevelChunk();
 public ClientSubLevel getPlot(){return this;}
 public ClientSubLevel getLevel(){return this;}
 public ClientSubLevel getChunkSource(){return this;}
 public ClientSubLevel logicalPose(){return this;}
 public org.joml.Vector3d transformPositionInverse(org.joml.Vector3d v){return v;}
 public boolean isFinalized(){return finalized;}
 public LevelChunk getChunk(int x,int z,ChunkStatus s,boolean force){if(force)throw new AssertionError();return x==0 && z==0 ? section:null;}
 public java.util.List<LevelChunk> getLoadedChunks(){return java.util.List.of(section);}
}
""")
java('net.minecraft.client.renderer.chunk.RenderRegionCache','public class RenderRegionCache {}')
java('mie.stream.mixin.UploadAccess','public interface UploadAccess {java.util.Queue<Runnable> shipRenderer$uploads();}')
java('mie.stream.mixin.SectionAccess','public interface SectionAccess {void shipRenderer$entities(java.util.Collection<?> e);}')
java('dev.ryanhcode.sable.mixinterface.sublevel_render.vanilla.RenderSectionExtension',"""
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
public interface RenderSectionExtension {
 void sable$addDirtyListener(java.util.function.Consumer<RenderSection> cb);
 void sable$setListening(boolean b);
}
""")
java('net.minecraft.client.renderer.chunk.SectionRenderDispatcher',"""
import mie.stream.mixin.*;
import dev.ryanhcode.sable.mixinterface.sublevel_render.vanilla.RenderSectionExtension;
import java.util.*;
public class SectionRenderDispatcher implements UploadAccess{
 public int made,built,released;
 public Queue<Runnable> shipRenderer$uploads(){return new ArrayDeque<>();}
 public int getToBatchCount(){return 0;}
 public int getToUpload(){return 0;}
 public enum CompiledSection {EMPTY,UNCOMPILED,READY}
 public class RenderSection implements SectionAccess,RenderSectionExtension {
  public java.util.concurrent.atomic.AtomicReference<CompiledSection> compiled=new java.util.concurrent.atomic.AtomicReference<>(CompiledSection.UNCOMPILED);
  private java.util.function.Consumer<RenderSection> cb;
  private boolean dirty=true;
  public RenderSection(int index,int x,int y,int z){made++;}
  public boolean isDirty(){return dirty;}
  public void setDirty(boolean flag){dirty=true;cb.accept(this);}
  public void setNotDirty(){dirty=false;}
  public CompiledSection getCompiled(){return compiled.get();}
  public void rebuildSectionAsync(SectionRenderDispatcher d,RenderRegionCache c){built++;compiled.set(CompiledSection.READY);}
  public void releaseBuffers(){released++;}
  public void sable$addDirtyListener(java.util.function.Consumer<RenderSection> c){cb=c;}
  public void sable$setListening(boolean b){}
  public void shipRenderer$entities(Collection<?> c){}
 }
}
""")
java('mie.stream.GridTest',"""
import net.minecraft.client.renderer.chunk.*;
import net.minecraft.client.Camera;
import it.unimi.dsi.fastutil.objects.ObjectList;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
public class GridTest {
 public static void main(String[] args)throws Exception{
  var body=new ClientSubLevel();
  var d=new SectionRenderDispatcher();
  var visible=new ObjectList<SectionRenderDispatcher.RenderSection>();
  var cell=new Planner.Cell(0,0,0);
  var start=new Grid(body,d,visible);
  start.resize(0,0,0,57,24,127);
  start.compile(null,new Camera());
  assert d.made==0 && !start.ready(cell);
  start.detach();
  assert !Grid.upload(d);
  body.finalized=true;
  var g=new Grid(body,d,visible);
  g.resize(0,0,0,57,24,127);
  assert d.made==0;
  for(int j=0;j<1000 && !g.ready(cell);j++){Grid.upload(d);g.compile(null,new Camera());Thread.sleep(1);}
  assert d.made==1 && d.built==1 && g.ready(cell) && visible.size()==1;
  var old=g.get(cell);
  g.resize(-1,0,0,57,24,127);
  assert old==g.get(cell);
  body.section.air=true;
  g.dirty(cell,true);
  Grid.upload(d);g.compile(null,new Camera());
  assert d.released==1 && g.get(cell)==null && g.ready(cell) && visible.isEmpty();
  body.section.air=false;
  g.dirty(cell,true);
  Grid.upload(d);g.compile(null,new Camera());
  assert d.made==2 && d.built==2 && visible.size()==1 && g.ready(cell);
  old.setDirty(true);Grid.upload(d);g.compile(null,new Camera());
  assert d.built==2;
  g.detach();g.detach();
  assert !Grid.upload(d);
  System.out.println("PASS simulated Grid: deferred, finalize, resize/reuse, empty, reinsert, stale callback, detach");
 }
}
""")
sources=[root/'src/mie/stream'/n for n in ['Planner.java','Grid.java','Budget.java']]
subprocess.run([jdk/'javac.exe','--release','21','-proc:none','-d',tmp,*sources,*tmp.glob('*.java')],check=True)
subprocess.run([jdk/'java.exe','-Xmx64m','-ea','-cp',tmp,'mie.stream.GridTest'],check=True)
