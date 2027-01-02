package mie.stream;

import mie.stream.Planner.*;
import java.util.*;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicInteger;

public final class Check {
    static final Eye player=new Eye(1024.56660079,302.98714576,747.12809267);
    static void check(boolean b){if(!b)throw new AssertionError();}
    static void replay(List<Cell> input,boolean move)throws Exception{
        Planner plan=new Planner();
        plan.reset(input);
        check(plan.remaining()==17156);
        Set<Cell> seen=new HashSet<>();
        double prior=-1;
        int frames=0, near=0;
        Budget budget=new Budget();
        while(plan.remaining()>0){
            check(++frames<20000);
            Eye eye=move && frames>21 ? new Eye(1024,230,1550):player;
            plan.refresh(eye);
            budget.reset();
            int n=0;
            while(budget.ready(0,0)){
                Cell c=plan.next();
                if(c==null)break;
                check(seen.add(c));
                double d=player.distance(c);
                if(!move)check(d>=prior);
                prior=d;
                if(d<=96*96)near++;
                n++;
                budget.spent(18000);
            }
            check(n<=48);
            if(n==0)Thread.sleep(1);
        }
        check(near==input.stream().filter(c->player.distance(c)<=96*96).count() && seen.equals(new HashSet<>(input)));
        System.out.println("Replay move="+move+" unique="+seen.size()+" near="+near);
        Cell a=input.getFirst();
        for(int i=0;i<1000;i++)plan.edit(a);
        check(plan.remaining()==1 && plan.next().equals(a) && plan.next()==null);
        plan.reset(input);plan.refresh(player);plan.clear();
        check(plan.remaining()==0 && plan.next()==null);
    }
    public static void main(String[] args)throws Exception{
        List<Cell> cells=new ArrayList<>();
        if(args.length==0){
            for(int i=0;i<17156;i++){
                int index=(i*7919)%185600;
                cells.add(new Cell(35+index%58,(index/58)%25,index/(58*25)));
            }
        }else for(String line:Files.readAllLines(Path.of(args[0]))){
            String[] xyz=line.split(" ");
            cells.add(new Cell(Integer.parseInt(xyz[0]),Integer.parseInt(xyz[1]),Integer.parseInt(xyz[2])));
        }
        if(args.length>0)check(cells.stream().filter(c->player.distance(c)<=96*96).count()==517);
        Collections.shuffle(cells,new Random(218));
        replay(cells,false);replay(cells,true);
        var b=new Budget();
        check(!b.ready(48,0) && !b.ready(0,48) && !b.ready(23,25));
        check(b.ready(22,25));
        b.spent(1150000);check(!b.ready(0,0));
        var q=new ArrayDeque<Runnable>();AtomicInteger done=new AtomicInteger();
        for(int i=0;i<300;i++){int seq=i;q.add(()->check(done.getAndIncrement()==seq));}
        while(!q.isEmpty()){int n=b.drain(q);check(n>0 && n<=64);}
        check(done.get()==300);
        // Large ship world AABB: [-500..500, 0..100, -100..100], center of mass at (0, 50, 0), range=320, hysteresis=64.
        check(Tracking.distanceSquaredToBox(450, 50, 0, -500, 0, -100, 500, 100, 100) == 0.0);
        check(Tracking.withinBounds(450, 50, 0, -500, 0, -100, 500, 100, 100, 0, 50, 0, 320, false));
        check(Tracking.withinBounds(450, 50, 0, -500, 0, -100, 500, 100, 100, 0, 50, 0, 320, true));
        // Outside edge by 319 blocks: start & keep both true; by 321 blocks: start false, keep true (hysteresis).
        check(Tracking.withinBounds(819, 50, 0, -500, 0, -100, 500, 100, 100, 0, 50, 0, 320, false));
        check(!Tracking.withinBounds(821, 50, 0, -500, 0, -100, 500, 100, 100, 0, 50, 0, 320, false));
        check(Tracking.withinBounds(821, 50, 0, -500, 0, -100, 500, 100, 100, 0, 50, 0, 320, true));
        check(Tracking.withinBounds(883, 50, 0, -500, 0, -100, 500, 100, 100, 0, 50, 0, 320, true));
        check(!Tracking.withinBounds(885, 50, 0, -500, 0, -100, 500, 100, 100, 0, 50, 0, 320, true));
        // Invalid/empty/inverted bounds fall back to center point with hysteresis.
        check(Tracking.withinBounds(100, 50, 0, Double.POSITIVE_INFINITY, 0, 0, Double.NEGATIVE_INFINITY, 0, 0, 0, 50, 0, 320, false));
        check(!Tracking.withinBounds(350, 50, 0, 0, 0, 0, 0, 0, 0, 0, 50, 0, 320, false));
        check(Tracking.withinBounds(350, 50, 0, 0, 0, 0, 0, 0, 0, 0, 50, 0, 320, true));
        check(!Tracking.withinBounds(0, 50, 0, -500, 0, -100, 500, 100, 100, 0, 50, 0, 0, true));
        System.out.println("PASS expiry, backlog, dedup, cancellation, ordered drain, 300 tasks, AABB tracking + hysteresis");
    }
}
