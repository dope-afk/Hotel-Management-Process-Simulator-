package storykernel;

import java.util.List;

import storykernel.Kernel.Pcb;
import storykernel.Kernel.ProcessState;

public abstract class Scenario {

  
    public abstract String scenarioName();
    public abstract String windowTitle();
    public abstract String headerTitle();
    public abstract String[] presetNames();
    public abstract List<Pcb> preset(int which);
    public abstract String[] taskNames();
    public abstract String tierName(int priority);
    public abstract String resourceType(int priority);
    public abstract String resourceName(int pid);
    public abstract String stateName(ProcessState s);
    public abstract String[][] termMap();
    public abstract String label(String key);
    public abstract String story(String event, Pcb p, Pcb q, String... x);
    public String[] labels(String key) { return label(key).split("\\|"); }

    public Pcb process(int pid, String guest, int prio, int arrival, int parent, int nThreads, int... segs) {
        Pcb p = new Pcb();
        p.pid = pid; p.guest = guest; p.priority = prio; p.arrival = arrival; p.parent = parent; p.segs = segs;
        int cpu = 0;
        for (int i = 0; i < segs.length; i += 2) cpu += segs[i];
        p.burst = cpu; p.remaining = cpu; p.seg = 0; p.segLeft = segs[0];
        p.roomType = resourceType(prio);
        p.room = resourceName(pid);
        String[] tasks = taskNames();
        int n = Math.max(1, Math.min(nThreads, Math.min(cpu, tasks.length)));
        for (int i = 1; i <= n; i++) {
            Kernel.Tcb t = new Kernel.Tcb(); t.tid = i; t.name = tasks[i - 1];
            t.work = cpu / n + (i <= cpu % n ? 1 : 0);
            p.threads.add(t);
        }
        return p;
    }
}

