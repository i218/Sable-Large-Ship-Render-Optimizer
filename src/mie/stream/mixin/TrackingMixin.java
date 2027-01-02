package mie.stream.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.ryanhcode.sable.SableConfig;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelTrackingSystem;
import java.util.Collection;
import java.util.UUID;
import mie.stream.Tracking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SubLevelTrackingSystem.class, remap = false)
abstract class TrackingMixin {
    @Shadow @Final private ServerLevel level;

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
        target = "Ldev/ryanhcode/sable/sublevel/SubLevel;logicalPose()Ldev/ryanhcode/sable/companion/math/Pose3d;"),
        require = 2)
    private Pose3d shipRenderer$captureSubLevel(SubLevel subLevel, Operation<Pose3d> original,
            @Share("subLevel") LocalRef<SubLevel> current) {
        current.set(subLevel);
        return original.call(subLevel);
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
        target = "Ldev/ryanhcode/sable/sublevel/system/SubLevelTrackingSystem;collectPlayers(Lorg/joml/Vector3d;Ljava/util/Collection;)V"),
        require = 1)
    private void shipRenderer$collectPlayers(SubLevelTrackingSystem self, Vector3d pos, Collection<UUID> out,
            Operation<Void> original, @Share("subLevel") LocalRef<SubLevel> current) {
        SubLevel subLevel = current.get();
        if (subLevel == null || Tracking.disabled()) {
            original.call(self, pos, out);
            return;
        }
        double range = SableConfig.SUB_LEVEL_TRACKING_RANGE.getAsDouble();
        for (ServerPlayer player : level.players()) {
            if (Tracking.shouldTrack(player, subLevel, pos, range, false)) {
                out.add(player.getUUID());
            }
        }
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
        target = "Ldev/ryanhcode/sable/sublevel/system/SubLevelTrackingSystem;shouldLoad(Lnet/minecraft/world/entity/player/Player;Lorg/joml/Vector3dc;)Z",
        ordinal = 0), require = 1)
    private boolean shipRenderer$keepTracking(SubLevelTrackingSystem self, Player player, Vector3dc pos,
            Operation<Boolean> original, @Share("subLevel") LocalRef<SubLevel> current) {
        SubLevel subLevel = current.get();
        if (subLevel == null || Tracking.disabled()) {
            return original.call(self, player, pos);
        }
        return Tracking.shouldTrack(player, subLevel, pos, SableConfig.SUB_LEVEL_TRACKING_RANGE.getAsDouble(), true);
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
        target = "Ldev/ryanhcode/sable/sublevel/system/SubLevelTrackingSystem;shouldLoad(Lnet/minecraft/world/entity/player/Player;Lorg/joml/Vector3dc;)Z",
        ordinal = 1), require = 1)
    private boolean shipRenderer$startTracking(SubLevelTrackingSystem self, Player player, Vector3dc pos,
            Operation<Boolean> original, @Share("subLevel") LocalRef<SubLevel> current) {
        SubLevel subLevel = current.get();
        if (subLevel == null || Tracking.disabled()) {
            return original.call(self, player, pos);
        }
        return Tracking.shouldTrack(player, subLevel, pos, SableConfig.SUB_LEVEL_TRACKING_RANGE.getAsDouble(), false);
    }
}
