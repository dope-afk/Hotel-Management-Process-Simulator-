package storykernel;

import storykernel.Kernel.Pcb;
import storykernel.Kernel.World;

public abstract class Scheduler {

    public abstract String name();

    public abstract int pick(World w);

    public abstract String[] explain(World w, Pcb p);

    public int quantum() { return 1_000_000; }

    public boolean shouldPreempt(World w, Pcb running) { return false; }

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
