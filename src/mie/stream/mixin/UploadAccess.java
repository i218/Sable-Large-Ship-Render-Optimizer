package mie.stream.mixin;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import java.util.Queue;

@Mixin(value=SectionRenderDispatcher.class,remap=false)
public interface UploadAccess {
    @Accessor("toUpload") Queue<Runnable> shipRenderer$uploads();
}
