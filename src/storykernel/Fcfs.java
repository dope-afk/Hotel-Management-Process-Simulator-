package storykernel;

import storykernel.Kernel.Pcb;
import storykernel.Kernel.World;

/** First Come First Served: the head of the ready queue runs until it blocks or finishes (non-preemptive). */
public class Fcfs extends Scheduler {

    @Override public String name() { return "FCFS"; }

    @Override public int pick(World w) { return w.ready.get(0); }

    @Override public String[] explain(World w, Pcb p) {
        String o = others(w, p, false), s = others(w, p, true);
        if (o.isEmpty())
            return new String[]{
                "P" + p.pid + " was the only process in the ready queue, so FCFS dispatches it immediately.",
                w.sc.story("why_only", p, null)};
        return new String[]{
            "FCFS serves the process that entered the ready queue first. P" + p.pid + " was at the head. Still waiting: " + o + ".",
            w.sc.story("why_fcfs", p, null, s)};
    }
}
