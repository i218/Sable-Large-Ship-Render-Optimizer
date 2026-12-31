package mie.stream.mixin;

import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.render.dispatcher.*;
import dev.ryanhcode.sable.sublevel.render.vanilla.VanillaChunkedSubLevelRenderData;
import it.unimi.dsi.fastutil.objects.ObjectList;
import mie.stream.Grid;
import mie.stream.Planner.Cell;
import net.minecraft.client.Camera;
import net.minecraft.client.PrioritizeChunkUpdates;
import net.minecraft.client.renderer.chunk.RenderRegionCache;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.core.SectionPos;
import org.joml.Vector3d;
import org.joml.Vector3i;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=VanillaChunkedSubLevelRenderData.class,remap=false)
abstract class GridMixin {
    @Shadow @Final private ClientSubLevel subLevel;
    @Shadow @Final private SectionRenderDispatcher sectionRenderDispatcher;
    @Shadow @Final private ObjectList<RenderSection> allRenderSections;
    @Shadow @Final private Vector3i chunkOrigin;
    @Shadow @Final private Vector3i size;
    @Shadow @Final private Vector3d origin;
    @Unique private Grid shipRenderer$grid;
    @Unique private boolean shipRenderer$stock;

    @Inject(method="resize",at=@At("HEAD"),cancellable=true)
    private void shipRenderer$resize(CallbackInfo ci){
        if(shipRenderer$stock)return;
        var b=subLevel.getPlot().getBoundingBox();
        if(b==null || b.volume()<=0){
            if(shipRenderer$grid!=null){
                shipRenderer$grid.resize(0,0,0,-1,-1,-1);
                ci.cancel();
            }
            return;
        }
        int x=b.minX()>>4,y=b.minY()>>4,z=b.minZ()>>4;
        int a=b.maxX()>>4,h=b.maxY()>>4,d=b.maxZ()>>4;
        if(shipRenderer$grid==null){
            if(!(SubLevelRenderDispatcher.get() instanceof ReachAroundSubLevelRenderDispatcher) || Boolean.getBoolean("shipRenderer.disable") || (long)(a-x+1)*(h-y+1)*(d-z+1)<4096L){
                shipRenderer$stock=true;
                return;
            }
            shipRenderer$grid=new Grid(subLevel,sectionRenderDispatcher,allRenderSections);
        }
        chunkOrigin.set(x,y,z);
        size.set(a-x+1,h-y+1,d-z+1);
        origin.set(x<<4,y<<4,z<<4);
        shipRenderer$grid.resize(x,y,z,a,h,d);
        ci.cancel();
    }
    @Inject(method="compileSections",at=@At("HEAD"),cancellable=true)
    private void shipRenderer$compile(PrioritizeChunkUpdates policy, RenderRegionCache cache, Camera camera,CallbackInfo ci){
        if(shipRenderer$grid!=null){shipRenderer$grid.compile(cache,camera);ci.cancel();}
    }
    @Inject(method="setDirty",at=@At("HEAD"),cancellable=true)
    private void shipRenderer$dirty(int x,int y,int z,boolean player,CallbackInfo ci){
        if(shipRenderer$grid!=null){shipRenderer$grid.dirty(new Cell(x,y,z),player);ci.cancel();}
    }
    @Inject(method="isSectionCompiled",at=@At("HEAD"),cancellable=true)
    private void shipRenderer$ready(int x,int y,int z,CallbackInfoReturnable<Boolean> ci){
        if(shipRenderer$grid!=null)ci.setReturnValue(shipRenderer$grid.ready(new Cell(x,y,z)));
    }
    @Inject(method="getRenderSection",at=@At("HEAD"),cancellable=true)
    private void shipRenderer$get(SectionPos pos,CallbackInfoReturnable<RenderSection> ci){
        if(shipRenderer$grid!=null)ci.setReturnValue(shipRenderer$grid.get(new Cell(pos.x(),pos.y(),pos.z())));
    }
    @Inject(method="close",at=@At("HEAD"))
    private void shipRenderer$close(CallbackInfo ci){
        if(shipRenderer$grid!=null)shipRenderer$grid.detach();
    }
}
