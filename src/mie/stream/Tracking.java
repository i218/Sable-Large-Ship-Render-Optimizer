package mie.stream;

import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.world.entity.player.Player;
import org.joml.Vector3dc;

/**
 * World-bounds distance and unload hysteresis for Sable sub-level tracking.
 * Prevents large ships from detaching while a player stands near the bow or stern
 * more than {@code sub_level_tracking_range} blocks away from the center of mass.
 */
public final class Tracking {
    public static final double DEFAULT_HYSTERESIS = 64.0;
    public static final double HYSTERESIS = readHysteresis();

    private Tracking() {}

    public static boolean disabled() {
        return Boolean.getBoolean("shipRenderer.disable")
                || Boolean.getBoolean("shipRenderer.tracking.disable");
    }

    public static boolean shouldTrack(Player player, SubLevel subLevel, Vector3dc fallbackPos,
            double range, boolean keep) {
        BoundingBox3dc box = subLevel != null ? subLevel.boundingBox() : null;
        double fx = fallbackPos != null ? fallbackPos.x() : Double.NaN;
        double fy = fallbackPos != null ? fallbackPos.y() : Double.NaN;
        double fz = fallbackPos != null ? fallbackPos.z() : Double.NaN;
        if (box == null) {
            return withinPoint(player.getX(), player.getY(), player.getZ(), fx, fy, fz, range, keep);
        }
        return withinBounds(
                player.getX(), player.getY(), player.getZ(),
                box.minX(), box.minY(), box.minZ(),
                box.maxX(), box.maxY(), box.maxZ(),
                fx, fy, fz, range, keep);
    }

    public static boolean withinBounds(
            double px, double py, double pz,
            double minX, double minY, double minZ,
            double maxX, double maxY, double maxZ,
            double fallbackX, double fallbackY, double fallbackZ,
            double range, boolean keep) {
        double limit = limit(range, keep);
        if (limit <= 0.0) return false;
        if (Double.isInfinite(limit)) return true;
        if (isValidBox(minX, minY, minZ, maxX, maxY, maxZ)) {
            return distanceSquaredToBox(px, py, pz, minX, minY, minZ, maxX, maxY, maxZ) < limit * limit;
        }
        return withinPoint(px, py, pz, fallbackX, fallbackY, fallbackZ, range, keep);
    }

    public static boolean withinPoint(
            double px, double py, double pz,
            double tx, double ty, double tz,
            double range, boolean keep) {
        double limit = limit(range, keep);
        if (limit <= 0.0) return false;
        if (Double.isInfinite(limit)) return true;
        double dx = tx - px;
        double dy = ty - py;
        double dz = tz - pz;
        return dx * dx + dy * dy + dz * dz < limit * limit;
    }

    public static double distanceSquaredToBox(
            double px, double py, double pz,
            double minX, double minY, double minZ,
            double maxX, double maxY, double maxZ) {
        double dx = px < minX ? minX - px : (px > maxX ? px - maxX : 0.0);
        double dy = py < minY ? minY - py : (py > maxY ? py - maxY : 0.0);
        double dz = pz < minZ ? minZ - pz : (pz > maxZ ? pz - maxZ : 0.0);
        return dx * dx + dy * dy + dz * dz;
    }

    private static boolean isValidBox(
            double minX, double minY, double minZ,
            double maxX, double maxY, double maxZ) {
        return Double.isFinite(minX) && Double.isFinite(minY) && Double.isFinite(minZ)
                && Double.isFinite(maxX) && Double.isFinite(maxY) && Double.isFinite(maxZ)
                && minX <= maxX && minY <= maxY && minZ <= maxZ
                && (maxX > minX || maxY > minY || maxZ > minZ);
    }

    private static double limit(double range, boolean keep) {
        if (Double.isNaN(range) || range <= 0.0) return 0.0;
        if (Double.isInfinite(range)) return Double.POSITIVE_INFINITY;
        return keep ? range + HYSTERESIS : range;
    }

    private static double readHysteresis() {
        String raw = System.getProperty("shipRenderer.trackingHysteresis");
        if (raw == null || raw.isBlank()) return DEFAULT_HYSTERESIS;
        try {
            double parsed = Double.parseDouble(raw.trim());
            return Double.isFinite(parsed) && parsed >= 0.0 ? parsed : DEFAULT_HYSTERESIS;
        } catch (NumberFormatException ignored) {
            return DEFAULT_HYSTERESIS;
        }
    }
}
