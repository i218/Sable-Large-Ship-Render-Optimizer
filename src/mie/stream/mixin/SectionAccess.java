package mie.stream.mixin;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
import java.util.Collection;

@Mixin(value=RenderSection.class,remap=false)
public interface SectionAccess {
    @Invoker("updateGlobalBlockEntities") void shipRenderer$entities(Collection<BlockEntity> values);
}
