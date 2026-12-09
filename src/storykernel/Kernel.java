package storykernel;

import java.util.ArrayList;
import java.util.List;

public final class Kernel {
    private Kernel() { }


    public enum ProcessState { NEW, READY, RUNNING, WAITING, TERMINATED }

    /** Thread Control Block: one per worker thread of a process. */
    public static class Tcb {
        int tid, work, pc;
        String name;
        boolean done;

        Tcb copy() {
            Tcb t = new Tcb();
            t.tid = tid; t.work = work; t.pc = pc; t.name = name; t.done = done;
            return t;
        }
    }

    /** Process Control Block: everything the kernel knows about one process. */
    public static class Pcb {
        int pid, parent = -1, priority, arrival, burst, remaining;
        String guest, room, roomType;
        ProcessState state = ProcessState.NEW;
        int[] regs = new int[4];          // PC, ACC, SP, FLAGS
        int[] segs;                        // alternating CPU, I/O, CPU, ... (always odd length)
        int seg, segLeft;                  // current segment and time left in it
        boolean waitChildren;
        int firstRun = -1, finish = -1, waited = 0, ioTotal = 0;
        List<Tcb> threads = new ArrayList<>();

        Pcb copy() {
            Pcb p = new Pcb();
            p.pid = pid; p.parent = parent; p.priority = priority; p.arrival = arrival; p.burst = burst;
            p.remaining = remaining; p.guest = guest; p.room = room; p.roomType = roomType; p.state = state;
            p.regs = regs.clone(); p.segs = segs; p.seg = seg; p.segLeft = segLeft; p.waitChildren = waitChildren;
            p.firstRun = firstRun; p.finish = finish; p.waited = waited; p.ioTotal = ioTotal;
            for (Tcb t : threads) p.threads.add(t.copy());
            return p;
        }
    }

    /** One kernel-log line, stored in OS wording and Story wording (for Dual View). */
    public static class LogEntry {
        final int t;
        final boolean kernel;
        final String os, story;

        LogEntry(int t, boolean kernel, String os, String story) {
            this.t = t; this.kernel = kernel; this.os = os; this.story = story;
        }
    }

    /** One scheduling decision with its plain-language reasons (the "Why?" explainer). */
    public static class Decision {
        final int t, pid;
        final String algo, os, story;

        Decision(int t, int pid, String algo, String os, String story) {
            this.t = t; this.pid = pid; this.algo = algo; this.os = os; this.story = story;
        }
    }

    /** The whole simulation state at one instant. Deep-copied every time unit = the Time Machine. */
    public static class World {
        Scenario sc;
        int time, running = -1, lastRun = -1, quantumLeft, ctx;
        boolean kernelMode;
        String lastCall = "";
        List<Pcb> procs = new ArrayList<>();
        List<Integer> ready = new ArrayList<>();       // the ready queue (pids, in order)
        List<Integer> gantt = new ArrayList<>();       // pid per time unit, -1 = idle
        List<Integer> switches = new ArrayList<>();    // times where a context switch happened
        List<LogEntry> log = new ArrayList<>();
        List<Decision> decisions = new ArrayList<>();

        Pcb get(int pid) { return procs.get(pid - 1); }

        boolean done() {
            for (Pcb p : procs) if (p.state != ProcessState.TERMINATED) return false;
            return true;
        }

        World copy() {
            World w = new World();
            w.sc = sc;
            w.time = time; w.running = running; w.lastRun = lastRun; w.quantumLeft = quantumLeft; w.ctx = ctx;
            w.kernelMode = kernelMode; w.lastCall = lastCall;
            for (Pcb p : procs) w.procs.add(p.copy());
            w.ready.addAll(ready); w.gantt.addAll(gantt); w.switches.addAll(switches);
            w.log.addAll(log); w.decisions.addAll(decisions);
            return w;
        }
    }

    static World newWorld(Scenario sc, List<Pcb> workload) {
        World w = new World();
        w.sc = sc;
        for (Pcb p : workload) w.procs.add(p.copy());
        return w;
    }

    static Tcb activeThread(Pcb p) {
        for (Tcb t : p.threads) if (!t.done) return t;
        return null;
    }

    static boolean hasLiveChildren(World w, Pcb p) {
        for (Pcb q : w.procs) if (q.parent == p.pid && q.state != ProcessState.TERMINATED) return true;
        return false;
    }

    static void sys(World w, String call, String os, String event, Pcb p, Pcb q, String... x) {
        w.kernelMode = true; w.lastCall = call;
        w.log.add(new LogEntry(w.time, true, "[KERNEL] " + call + "(): " + os,
                               w.sc.label("tag.kernel") + " " + w.sc.story(event, p, q, x)));
    }

    /** A user-mode event (no mode switch). */
    static void user(World w, String os, String event, Pcb p, String... x) {
        w.log.add(new LogEntry(w.time, false, "[USER] " + os, w.sc.label("tag.user") + " " + w.sc.story(event, p, null, x)));
    }

    /** create_process + create_thread: admit a NEW process into the ready queue. */
    static void createProcess(World w, Pcb p) {
        p.state = ProcessState.READY; w.ready.add(p.pid);
        String par = p.parent > 0 ? " as child of P" + p.parent : "";
        sys(w, "create_process", "P" + p.pid + " [" + p.guest + "]" + par + ": PCB allocated, NEW -> READY", "create_process", p, null);
        StringBuilder tn = new StringBuilder();
        for (Tcb th : p.threads) tn.append(tn.length() > 0 ? ", " : "").append("T").append(th.tid).append(" ").append(th.name);
        sys(w, "create_thread", p.threads.size() + " thread(s) in P" + p.pid + ": " + tn, "create_thread", p, null, tn.toString());
    }

    /** terminate_process (killed = true when the user ends it early). */
    static void terminate(World w, Pcb p, int at, boolean killed) {
        p.state = ProcessState.TERMINATED; p.finish = at; p.remaining = 0; p.waitChildren = false;
        for (Tcb t : p.threads) t.done = true;
        if (w.running == p.pid) w.running = -1;
        w.ready.remove(Integer.valueOf(p.pid));
        int save = w.time; w.time = at;
        sys(w, "terminate_process", "P" + p.pid + (killed ? " killed" : " finished") + ", PCB released, resources freed",
            "terminate", p, null, killed ? "killed" : "");
        w.time = save;
    }

    /** yield: the running process voluntarily goes to the back of the ready queue. */
    static void yield(World w) {
        if (w.running == -1) return;
        Pcb p = w.get(w.running);
        p.state = ProcessState.READY; w.ready.add(p.pid); w.running = -1;
        sys(w, "yield", "P" + p.pid + " gives up the CPU voluntarily -> back of ready queue", "yield", p, null);
    }

    /** io_request: the running process blocks for its I/O burst. */
    static void ioRequest(World w, Pcb p) {
        p.seg++; p.segLeft = p.segs[p.seg]; p.ioTotal += p.segLeft; p.state = ProcessState.WAITING;
        sys(w, "io_request", "P" + p.pid + " blocks for " + p.segLeft + " unit(s): RUNNING -> WAITING", "io_request", p, null, "" + p.segLeft);
    }

    /** I/O completion interrupt. */
    static void ioInterrupt(World w, Pcb p) {
        p.seg++; p.segLeft = p.segs[p.seg]; p.state = ProcessState.READY; w.ready.add(p.pid);
        sys(w, "io_interrupt", "I/O finished for P" + p.pid + ": WAITING -> READY", "io_interrupt", p, null);
    }

    static void waitChildren(World w, Pcb p) {
        p.state = ProcessState.WAITING; p.waitChildren = true;
        sys(w, "wait_children", "P" + p.pid + " waits for its child processes", "wait_children", p, null);
    }

    static void contextSwitch(World w, Pcb from, Pcb to) {
        w.ctx++; w.switches.add(w.time);
        sys(w, "context_switch", "save registers of P" + from.pid + " (PC=" + from.regs[0] + "), load PCB of P" + to.pid,
            "context_switch", from, to);
    }

    static void step(World w, Scheduler s) {
        int t = w.time;
        w.kernelMode = false; w.lastCall = "";

        // 1) arrivals -> create_process / create_thread
        for (Pcb p : w.procs)
            if (p.state == ProcessState.NEW && p.arrival <= t) createProcess(w, p);

        // processes that are in I/O at the start of this unit
        List<Pcb> ioNow = new ArrayList<>();
        for (Pcb p : w.procs) if (p.state == ProcessState.WAITING && !p.waitChildren) ioNow.add(p);

        // 2) preemption (Round Robin: quantum expired)
        if (w.running != -1) {
            Pcb r = w.get(w.running);
            if (s.shouldPreempt(w, r)) {
                r.state = ProcessState.READY; w.ready.add(r.pid); w.running = -1;
                sys(w, "timer_interrupt", "quantum expired for P" + r.pid + " -> RUNNING -> READY (tail of queue)", "timer_interrupt", r, null);
            } else if (w.quantumLeft <= 0) {
                w.quantumLeft = s.quantum();   // nobody else is waiting: renew the slice
            }
        }

        // 3) dispatch
        if (w.running == -1 && !w.ready.isEmpty()) {
            int pid = s.pick(w);
            Pcb p = w.get(pid);
            String[] why = s.explain(w, p);
            w.ready.remove(Integer.valueOf(pid));
            if (w.lastRun != -1 && w.lastRun != pid) contextSwitch(w, w.get(w.lastRun), p);
            p.state = ProcessState.RUNNING; w.running = pid; w.quantumLeft = s.quantum();
            if (p.firstRun < 0) p.firstRun = t;
            sys(w, "dispatch", "P" + pid + " READY -> RUNNING (" + s.name() + ")", "dispatch", p, null);
            w.decisions.add(new Decision(t, pid, s.name(), why[0], why[1]));
        }

        // 4) execute one unit of CPU
        Pcb run = null;
        if (w.running != -1) {
            run = w.get(w.running);
            run.remaining--; run.segLeft--;
            run.regs[0]++;                                              // PC
            run.regs[1] = (run.regs[1] * 5 + run.pid * 3 + 7) % 251;    // ACC
            run.regs[2] = 4096 - run.regs[0] * 8;                       // SP
            run.regs[3] = run.segLeft == 0 ? 1 : 0;                     // FLAGS
            w.quantumLeft--; w.lastRun = run.pid;
            Tcb act = activeThread(run);
            if (act != null) {
                act.pc++;
                if (act.pc >= act.work) {
                    act.done = true;
                    user(w, "thread T" + act.tid + " '" + act.name + "' of P" + run.pid + " finished its work", "thread_done", run, act.name);
                    if (activeThread(run) == null)
                        sys(w, "join_thread", "main thread of P" + run.pid + " joined all worker threads", "join_thread", run, null);
                }
            }
            w.gantt.add(run.pid);
        } else {
            w.gantt.add(-1);
        }
        for (int id : w.ready) w.get(id).waited++;
        w.time = t + 1;

        // 5) end of a CPU burst: I/O request, wait for children, or terminate
        if (run != null && run.segLeft == 0) {
            w.running = -1;
            if (run.seg + 1 < run.segs.length) ioRequest(w, run);
            else if (hasLiveChildren(w, run)) waitChildren(w, run);
            else terminate(w, run, w.time, false);
        }

        // 6) I/O completion interrupts
        for (Pcb p : ioNow) {
            p.segLeft--;
            if (p.segLeft == 0) ioInterrupt(w, p);
        }

        // 7) parents waiting on children
        for (Pcb p : w.procs)
            if (p.waitChildren && !hasLiveChildren(w, p)) terminate(w, p, w.time, false);
    }

  
    static double[] stats(World w) {
        double wt = 0, tat = 0, rt = 0; int n = 0, busy = 0;
        for (Pcb p : w.procs) {
            if (p.state == ProcessState.TERMINATED && p.finish >= 0) {
                tat += p.finish - p.arrival; wt += p.waited;
                rt += p.firstRun < 0 ? 0 : p.firstRun - p.arrival; n++;
            }
        }
        for (int g : w.gantt) if (g != -1) busy++;
        return new double[]{n == 0 ? 0 : wt / n, n == 0 ? 0 : tat / n, n == 0 ? 0 : rt / n,
                            w.time == 0 ? 0 : 100.0 * busy / w.time, n};
    }

    /** Runs the same workload under FCFS and Round Robin; one table row per scheduler. */
    static List<String[]> compare(Scenario sc, List<Pcb> workload, int quantum) {
        List<String[]> rows = new ArrayList<>();
        for (Scheduler s : new Scheduler[]{new Fcfs(), new RoundRobin(quantum)}) {
            World w = newWorld(sc, workload); int guard = 0;
            while (!w.done() && guard++ < 3000) step(w, s);
            double[] st = stats(w);
            rows.add(new String[]{s.name(), String.format("%.2f", st[0]), String.format("%.2f", st[1]),
                                  String.format("%.2f", st[2]), "" + w.ctx, String.format("%.0f%%", st[3]), "" + w.time});
        }
        return rows;
    }
}

