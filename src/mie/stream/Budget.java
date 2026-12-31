package mie.stream;

import java.util.Queue;

/** Only called from the render thread. A single GL operation cannot be preempted. */
public final class Budget {
    private static int limit(String key,int d,int max) {
        return Math.clamp(Integer.getInteger("shipRenderer."+key,d),1,max);
    }
    public static final int MAX_BACKLOG=limit("backlog",48,192);
    private static final int BATCH=limit("batch",48,256);
    private static final long UPLOAD_NS=limit("uploadUs",750,8000)*1000L;
    private static final long ISSUE_NS=limit("issueUs",1150,8000)*1000L;
    private int left;
    private long available;
    public Budget(){reset();}
    public void reset(){left=BATCH;available=ISSUE_NS;}
    public boolean ready(int jobs, int uploads){
        return left>0 && available>0 && jobs+uploads < MAX_BACKLOG;
    }
    public void spent(long elapsed){left--;available-=Math.max(1L,elapsed);}
    public int drain(Queue<Runnable> uploads){
        reset();
        long start=System.nanoTime();
        int count=0;
        while(count<64) {
            Runnable r=uploads.poll();
            if(r==null)break;
            r.run();
            count++;
            if(System.nanoTime()-start>=UPLOAD_NS)break;
        }
        return count;
    }
}
