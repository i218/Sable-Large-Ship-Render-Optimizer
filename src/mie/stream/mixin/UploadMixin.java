package mie.stream.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ryanhcode.sable.sublevel.render.dispatcher.ReachAroundSubLevelRenderDispatcher;
import mie.stream.Grid;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=ReachAroundSubLevelRenderDispatcher.class, remap=false)
abstract class UploadMixin {
    @WrapOperation(method="preRenderChunks", at=@At(value="INVOKE",
        target="Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher;uploadAllPendingUploads()V"),require=1)
    private void shipRenderer$drain(SectionRenderDispatcher dispatcher, Operation<Void> original) {
        if (!Grid.upload(dispatcher)) original.call(dispatcher);
    }
}
