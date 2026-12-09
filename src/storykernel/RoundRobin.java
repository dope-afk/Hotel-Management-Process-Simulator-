package storykernel;

import storykernel.Kernel.Pcb;
import storykernel.Kernel.World;

public class RoundRobin extends Scheduler {
    int quantum;

    public RoundRobin(int quantum) { this.quantum = quantum; }

    @Override public String name() { return "Round Robin"; }

    @Override public int pick(World w) { return w.ready.get(0); }

    @Override public int quantum() { return quantum; }

    @Override public boolean shouldPreempt(World w, Pcb running) { return w.quantumLeft <= 0 && !w.ready.isEmpty(); }

    @Override public String[] explain(World w, Pcb p) {
        String o = others(w, p, false), s = others(w, p, true);
        if (o.isEmpty())
            return new String[]{
                "P" + p.pid + " was the only process in the ready queue, so Round Robin dispatches it immediately (quantum " + quantum + ").",
                w.sc.story("why_only", p, null)};
        return new String[]{
            "Round Robin takes the head of the FIFO ready queue and gives it a quantum of " + quantum + " unit(s). P" + p.pid + " was first. Next in line: " + o + ".",
            w.sc.story("why_rr", p, null, s, "" + quantum)};
    }
}

