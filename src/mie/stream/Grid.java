package mie.stream;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.ryanhcode.sable.mixinterface.sublevel_render.vanilla.RenderSectionExtension;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import it.unimi.dsi.fastutil.objects.ObjectList;
import mie.stream.Planner.Cell;
import mie.stream.Planner.Eye;
import mie.stream.mixin.SectionAccess;
import mie.stream.mixin.UploadAccess;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.chunk.RenderRegionCache;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.CompiledSection;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.joml.Vector3d;
import org.slf4j.LoggerFactory;
import java.util.*;

/** A render-only index. Physics, network, light and chunk ownership remain with Sable. */
public final class Grid {
    private static final class Lane {
        final Budget budget = new Budget();
        int clients;
        long uploaded;
    }
    private static final Map<SectionRenderDispatcher,Lane> lanes = new WeakHashMap<>();
    public static boolean upload(SectionRenderDispatcher dispatcher) {
        Lane lane=lanes.get(dispatcher);
        if (lane==null || lane.clients==0) return false;
        RenderSystem.assertOnRenderThread();
        lane.uploaded+=lane.budget.drain(((UploadAccess)(Object)dispatcher).shipRenderer$uploads());
        return true;
    }
    private final ClientSubLevel body;
    private final SectionRenderDispatcher dispatcher;
    private final ObjectList<RenderSection> visible;
    private final Map<Cell,RenderSection> live=new HashMap<>();
    private final Planner work=new Planner();
    private final Lane lane;
    private boolean closed, indexed, started, drained;
    private int x0,y0,z0,x1,y1,z1,created,issued,retired;
    private long epoch,issueNanos;

    public Grid(ClientSubLevel body,SectionRenderDispatcher dispatcher,ObjectList<RenderSection> visible){
        this.body=body;
        this.dispatcher=dispatcher;
        this.visible=visible;
        lane=lanes.computeIfAbsent(dispatcher,d->new Lane());
        lane.clients++;
    }
    private boolean inside(Cell c){
        return c.x()>=x0 && c.x()<=x1 && c.y()>=y0 && c.y()<=y1 && c.z()>=z0 && c.z()<=z1;
    }
    private static boolean filled(LevelChunk chunk,int y){
        if(chunk==null)return false;
        int i=chunk.getSectionIndexFromSectionY(y);
        return i>=0 && i<chunk.getSections().length && !chunk.getSection(i).hasOnlyAir();
    }
    private boolean occupied(Cell c){
        if(!inside(c))return false;
        LevelChunk chunk=body.getLevel().getChunkSource().getChunk(c.x(),c.z(),ChunkStatus.FULL,false);
        return filled(chunk,c.y());
    }
    public void resize(int a,int b,int c,int d,int e,int f){
        x0=a;y0=b;z0=c;x1=d;y1=e;z1=f;
        // During StartTracking there are no chunks yet. Only keep the bounds.
        if(!body.isFinalized()){
            LoggerFactory.getLogger("LargeShipRenderer").info("[LargeShipRenderer] deferred until Finalize");
            return;
        }
        index();
    }
    private void index(){
        long before=System.nanoTime();
        Set<Cell> cells=new LinkedHashSet<>();
        for(var holder:body.getPlot().getLoadedChunks()){
            LevelChunk chunk=holder.getChunk();
            var pos=chunk.getPos();
            var sections=chunk.getSections();
            for(int i=0;i<sections.length;i++){
                if(sections[i].hasOnlyAir())continue;
                Cell cell=new Cell(pos.x,chunk.getSectionYFromSectionIndex(i),pos.z);
                if(inside(cell)) cells.add(cell);
            }
        }
        // Reuse live buffers across a resize. Departed cells are retired within the same budget.
        for(var entry:live.entrySet()){
            if(!entry.getValue().isDirty() && cells.remove(entry.getKey()))continue;
            cells.add(entry.getKey());
        }
        work.reset(cells);
        epoch=System.nanoTime();
        indexed=true;
        drained=false;
        log("indexed",epoch-before);
    }
    public RenderSection get(Cell c){return live.get(c);}
    public boolean ready(Cell c) {
        if(!inside(c))return true;
        if(!indexed)return false;
        RenderSection rs=live.get(c);
        if(rs==null)return !work.waiting(c) && !occupied(c);
        return rs.getCompiled()!=CompiledSection.UNCOMPILED;
    }
    public void dirty(Cell c,boolean player){
        if(!RenderSystem.isOnRenderThread()){
            net.minecraft.client.Minecraft.getInstance().execute(()->dirty(c,player));
            return;
        }
        if(closed || !indexed || !inside(c))return;
        RenderSection rs=live.get(c);
        if(rs!=null)rs.setDirty(player);
        if(rs!=null || occupied(c))work.edit(c);
    }
    private RenderSection create(Cell cell){
        RenderSection rs=dispatcher.new RenderSection(-1,cell.x()<<4,cell.y()<<4,cell.z()<<4);
        ((RenderSectionExtension)(Object)rs).sable$addDirtyListener(changed->{
            if(!closed && live.get(cell)==changed)work.edit(cell);
        });
        live.put(cell,rs);
        visible.add(rs);
        created++;
        return rs;
    }
    private void retire(Cell cell,RenderSection rs){
        live.remove(cell);
        visible.remove(rs);
        ((RenderSectionExtension)(Object)rs).sable$setListening(false);
        rs.releaseBuffers();
        ((SectionAccess)(Object)rs).shipRenderer$entities(Set.of());
        rs.compiled.set(CompiledSection.EMPTY);
        retired++;
    }
    public void compile(RenderRegionCache cache, Camera camera) {
        if(closed || !body.isFinalized())return;
        RenderSystem.assertOnRenderThread();
        if(!indexed)index();
        if(work.remaining()==0)return;
        var p=camera.getPosition();
        var local=body.logicalPose().transformPositionInverse(new Vector3d(p.x,p.y,p.z));
        work.refresh(new Eye(local.x,local.y,local.z));
        Budget budget=lane.budget;
        while(budget.ready(dispatcher.getToBatchCount(),dispatcher.getToUpload())){
            long begin=System.nanoTime();
            Cell cell=work.next();
            if(cell==null)break;
            RenderSection rs=live.get(cell);
            if(!occupied(cell)){
                if(rs!=null)retire(cell,rs);
            }else{
                if(rs==null)rs=create(cell);
                RenderSectionExtension ext=(RenderSectionExtension)(Object)rs;
                ext.sable$setListening(false);
                try {
                    // Region snapshots are created here. Vanilla workers perform the mesh builds.
                    rs.rebuildSectionAsync(dispatcher,cache);
                    rs.setNotDirty();
                    issued++;
                }finally{ext.sable$setListening(true);}
                if(!started){started=true;log("first_submit",System.nanoTime()-epoch);}
            }
            long elapsed=System.nanoTime()-begin;
            issueNanos+=elapsed;
            budget.spent(elapsed);
        }
        if(!drained && work.remaining()==0){
            drained=true;
            log("submitted",System.nanoTime()-epoch);
        }
    }
    private void log(String name,long ns){
        LoggerFactory.getLogger("LargeShipRenderer").info(
            "[LargeShipRenderer] {} ms={} live={} pending={} creates={} submits={} retired={} issueMs={} dispatcherUploads={}",
            name, ns/1000000, live.size(),work.remaining(),created,issued,retired,issueNanos/1000000,lane.uploaded);
    }
    public void detach(){
        if(closed)return;
        closed=true;
        if(indexed)log("detach",System.nanoTime()-epoch);
        work.clear();
        live.clear();
        if(--lane.clients==0)lanes.remove(dispatcher);
        // Original close() owns release of every remaining entry in allRenderSections.
    }
}
