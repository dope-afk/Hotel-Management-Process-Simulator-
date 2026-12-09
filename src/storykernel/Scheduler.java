package storykernel;

import storykernel.Kernel.Pcb;
import storykernel.Kernel.World;

/** A CPU scheduling policy. Concrete policies: Fcfs and RoundRobin. */
public abstract class Scheduler {

    public abstract String name();

    /** Chooses the pid of the next process to run. The ready queue is never empty when this is called. */
    public abstract int pick(World w);

    /** {OS wording, Story wording} of the reason for choosing p. Called before p leaves the ready queue. */
    public abstract String[] explain(World w, Pcb p);

    /** Length of a time slice; a huge number means "no time slicing". */
    public int quantum() { return 1_000_000; }

    /** True if the running process must leave the CPU now (time slice used up). */
    public boolean shouldPreempt(World w, Pcb running) { return false; }

    /** Names of the other ready processes, as text for the explanations. */
    protected static String others(World w, Pcb chosen, boolean story) {
        StringBuilder sb = new StringBuilder();
        for (int id : w.ready) {
            if (id == chosen.pid) continue;
            Pcb q = w.get(id);
            if (sb.length() > 0) sb.append(", ");
            sb.append(story ? q.guest : "P" + q.pid);
        }
        return sb.toString();
    }
}
