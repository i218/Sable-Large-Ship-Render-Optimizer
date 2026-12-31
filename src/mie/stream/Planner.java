package mie.stream;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/** The workers only ever receive immutable coordinates and scalar camera data. */
public final class Planner {
    public record Cell(int x, int y, int z) {}
    public record Eye(double x, double y, double z) {
        double distance(Cell c) {
            double dx = c.x()*16.0 + 8 - x, dy = c.y()*16.0 + 8 - y, dz = c.z()*16.0 + 8 - z;
            return dx*dx + dy*dy + dz*dz;
        }
        boolean moved(Eye b) {
            double dx=x-b.x, dy=y-b.y, dz=z-b.z;
            return dx*dx+dy*dy+dz*dz >= 48*48;
        }
    }
    private static final AtomicInteger ids = new AtomicInteger();
    private static final ThreadPoolExecutor pool = new ThreadPoolExecutor(
        2, 2, 10, TimeUnit.SECONDS, new ArrayBlockingQueue<>(8), job -> {
            Thread t = new Thread(job, "ShipRenderer-visibility-" + ids.incrementAndGet());
            t.setDaemon(true);
            t.setPriority(Thread.NORM_PRIORITY-1);
            return t;
        }, new ThreadPoolExecutor.AbortPolicy());
    static { pool.allowCoreThreadTimeOut(true); }

    private static Cell[] sort(Cell[] a, Eye eye) {
        Arrays.sort(a, Comparator.comparingDouble(eye::distance)
            .thenComparingInt(Cell::x).thenComparingInt(Cell::y).thenComparingInt(Cell::z));
        return a;
    }
    public static CompletableFuture<Cell[]> request(Collection<Cell> work, Eye eye) {
        Cell[] copy = work.toArray(Cell[]::new);
        try {
            return CompletableFuture.supplyAsync(() -> sort(copy, eye), pool);
        } catch (RejectedExecutionException full) {
            // Do not block the render thread or drop cells on overload.
            return CompletableFuture.completedFuture(copy);
        }
    }

    private final LinkedHashSet<Cell> pending = new LinkedHashSet<>();
    private final LinkedHashSet<Cell> edits = new LinkedHashSet<>();
    private CompletableFuture<Cell[]> plan;
    private Cell[] order = new Cell[0];
    private Eye lastEye;
    private int cursor, turn;
    private boolean haveOrder, reprioritized;
    public void reset(Collection<Cell> work) {
        clear();
        pending.addAll(work);
    }
    public void clear() {
        if (plan != null) plan.cancel(false);
        plan = null;
        lastEye = null;
        pending.clear();
        edits.clear();
        cursor = turn = 0;
        order = new Cell[0];
        haveOrder = reprioritized = false;
    }
    public void refresh(Eye eye) {
        if (plan != null && plan.isDone()) {
            order = plan.join();
            plan = null;
            cursor = 0;
            haveOrder = true;
        }
        if (plan == null && !pending.isEmpty() && (lastEye == null || eye.moved(lastEye))) {
            reprioritized |= lastEye != null;
            plan = request(pending, eye);
            lastEye = eye;
        }
    }
    public void edit(Cell c) { if (!pending.contains(c)) edits.add(c); }
    public boolean waiting(Cell c) { return pending.contains(c) || edits.contains(c); }
    public int remaining() { return pending.size()+edits.size(); }
    public Cell next() {
        int slot = turn++ & 15;
        if (!edits.isEmpty() && (slot%4 == 0 || pending.isEmpty() || !haveOrder))
            return edits.removeFirst();
        if (pending.isEmpty() || !haveOrder) return null;
        // Guarantee progress even when the camera keeps moving.
        if (reprioritized && slot == 15) return pending.removeFirst();
        while (cursor < order.length) {
            Cell c=order[cursor++];
            if (pending.remove(c)) return c;
        }
        return pending.removeFirst();
    }
}
