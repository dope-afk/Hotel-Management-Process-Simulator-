package storykernel;

import java.util.List;

import storykernel.Kernel.Pcb;
import storykernel.Kernel.ProcessState;

public abstract class Scenario {

    /** Short name of the setting, e.g. "The FLAM Hotel reservation desk". */
    public abstract String scenarioName();

    public abstract String windowTitle();

    public abstract String headerTitle();

    /** Names of the ready-made workloads (the "presets"). */
    public abstract String[] presetNames();

    /** Builds workload number 'which' (a list of fresh PCBs). */
    public abstract List<Pcb> preset(int which);

    /** Names of the worker threads (the tasks done for every process). */
    public abstract String[] taskNames();

    /** Story name of a priority level (e.g. VIP / Member / Regular). */
    public abstract String tierName(int priority);

    /** Story name of the shared resource type that goes with a priority level. */
    public abstract String resourceType(int priority);

    /** Story name of the shared resource of process number pid (e.g. "Rm 101"). */
    public abstract String resourceName(int pid);

    /** Story wording of a process state. */
    public abstract String stateName(ProcessState s);

    /** Rows of the Story <-> OS table: {OS term, Story term, meaning}. */
    public abstract String[][] termMap();

    /** A piece of story text for the GUI (title, label, tooltip...). Unknown keys return the key itself. */
    public abstract String label(String key);

    /**
     * Story wording of a kernel event. Events: create_process, create_thread, terminate, yield,
     * timer_interrupt, dispatch, context_switch, thread_done, join_thread, io_request, wait_children,
     * io_interrupt, why_only, why_fcfs, why_rr.  p = the process, q = a second process (context switch),
     * x = extra values (task list, minutes, ...).
     */
    public abstract String story(String event, Pcb p, Pcb q, String... x);

    /** Story label split on '|' (for column headers etc.). */
    public String[] labels(String key) { return label(key).split("\\|"); }

    /**
     * Creates a process. segs = alternating CPU, I/O, CPU, ... bursts (always an odd number of values).
     * nThreads = number of worker threads (at most one per task name and per CPU unit).
     */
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

