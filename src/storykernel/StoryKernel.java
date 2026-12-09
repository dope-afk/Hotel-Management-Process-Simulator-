package storykernel;


import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;

public class StoryKernel {

    
    static final Color CRIMSON = new Color(0x8E1B26), DEEP = new Color(0x4A0E14);
    static final Color GOLD = new Color(0xC9A24B), GOLD_L = new Color(0xF3E3B3);
    static final Color CREAM = new Color(0xFFF8EC), INK = new Color(0x2B1215);
    static final Color MUTED = new Color(0x8A6F62), LINE = new Color(0xE7D6B5);
    static final Color GREEN = new Color(0x2E7D5B);
    static final Color[] PALETTE = {
        new Color(0xB08A2E), new Color(0xB5303A), new Color(0x2E7D7A), new Color(0x7B4B94),
        new Color(0x4F7A3A), new Color(0x2F5D8A), new Color(0xD9822B), new Color(0xA85A6E),
        new Color(0x5C6B73), new Color(0x8B5E34)
    };
    static Color pc(int pid) { return PALETTE[(pid - 1) % PALETTE.length]; }
    static Font F(int style, int size) { return new Font("SansSerif", style, size); }
    static Font SERIF(int style, int size) { return new Font("Serif", style, size); }

    
    enum St { NEW, READY, RUNNING, WAITING, TERMINATED }

    static final String[] TASKS = {"Verify ID", "Assign Room", "Take Payment", "Issue Key Card"};

    static class Thr {
        int tid, work, pc;
        String name;
        boolean done;
        Thr copy() { Thr t = new Thr(); t.tid = tid; t.work = work; t.pc = pc; t.name = name; t.done = done; return t; }
    }

    static class PCB {
        int pid, parent = -1, priority, arrival, burst, remaining;
        String guest, room, roomType;
        St state = St.NEW;
        int[] regs = new int[4];          
        int[] segs;                        
        int seg, segLeft;                 
        boolean waitChildren;
        int firstRun = -1, finish = -1, waited = 0, ioTotal = 0;
        List<Thr> threads = new ArrayList<>();
        PCB copy() {
            PCB p = new PCB();
            p.pid = pid; p.parent = parent; p.priority = priority; p.arrival = arrival; p.burst = burst;
            p.remaining = remaining; p.guest = guest; p.room = room; p.roomType = roomType; p.state = state;
            p.regs = regs.clone(); p.segs = segs; p.seg = seg; p.segLeft = segLeft; p.waitChildren = waitChildren;
            p.firstRun = firstRun; p.finish = finish; p.waited = waited; p.ioTotal = ioTotal;
            for (Thr t : threads) p.threads.add(t.copy());
            return p;
        }
    }

    static class Entry {   
        final int t; final boolean kernel; final String os, story;
        Entry(int t, boolean k, String os, String story) { this.t = t; this.kernel = k; this.os = os; this.story = story; }
    }

    static class Decision {  
        final int t, pid; final String algo, os, story;
        Decision(int t, int pid, String algo, String os, String story) { this.t = t; this.pid = pid; this.algo = algo; this.os = os; this.story = story; }
    }

    
    static class World {
        int time, running = -1, lastRun = -1, quantumLeft, ctx;
        boolean kernelMode;
        String lastCall = "";
        List<PCB> procs = new ArrayList<>();
        List<Integer> ready = new ArrayList<>();
        List<Integer> gantt = new ArrayList<>();      
        List<Integer> switches = new ArrayList<>();   
        List<Entry> log = new ArrayList<>();
        List<Decision> decisions = new ArrayList<>();
        PCB get(int pid) { return procs.get(pid - 1); }
        boolean done() { for (PCB p : procs) if (p.state != St.TERMINATED) return false; return true; }
        World copy() {
            World w = new World();
            w.time = time; w.running = running; w.lastRun = lastRun; w.quantumLeft = quantumLeft; w.ctx = ctx;
            w.kernelMode = kernelMode; w.lastCall = lastCall;
            for (PCB p : procs) w.procs.add(p.copy());
            w.ready.addAll(ready); w.gantt.addAll(gantt); w.switches.addAll(switches);
            w.log.addAll(log); w.decisions.addAll(decisions);
            return w;
        }
    }

    static class Cfg { String algo = "Round Robin"; int quantum = 3; boolean preempt = false; }

    static String tierName(int p) { return p == 1 ? "VIP" : p == 2 ? "Member" : "Regular"; }

    static PCB mk(int pid, String guest, int prio, int arrival, int parent, int nThreads, int... segs) {
        PCB p = new PCB();
        p.pid = pid; p.guest = guest; p.priority = prio; p.arrival = arrival; p.parent = parent; p.segs = segs;
        int cpu = 0;
        for (int i = 0; i < segs.length; i += 2) cpu += segs[i];
        p.burst = cpu; p.remaining = cpu; p.seg = 0; p.segLeft = segs[0];
        p.roomType = prio == 1 ? "Suite" : prio == 2 ? "Family" : "Standard";
        p.room = "Rm " + (100 + pid);
        int n = Math.max(1, Math.min(nThreads, Math.min(cpu, TASKS.length)));
        for (int i = 1; i <= n; i++) {
            Thr t = new Thr(); t.tid = i; t.name = TASKS[i - 1];
            t.work = cpu / n + (i <= cpu % n ? 1 : 0);
            p.threads.add(t);
        }
        return p;
    }

    static World newWorld(List<PCB> workload) {
        World w = new World();
        for (PCB p : workload) w.procs.add(p.copy());
        return w;
    }

    static Thr activeThread(PCB p) { for (Thr t : p.threads) if (!t.done) return t; return null; }

    static boolean hasLiveChildren(World w, PCB p) {
        for (PCB q : w.procs) if (q.parent == p.pid && q.state != St.TERMINATED) return true;
        return false;
    }

    // ---- system calls (every one switches to KERNEL mode and writes the kernel log) ----
    static void sys(World w, String call, String os, String story) {
        w.kernelMode = true; w.lastCall = call;
        w.log.add(new Entry(w.time, true, "[KERNEL] " + call + "(): " + os, "[MANAGER] " + story));
    }
    static void user(World w, String os, String story) {
        w.log.add(new Entry(w.time, false, "[USER] " + os, "[LOBBY] " + story));
    }

    static void sysTerminate(World w, PCB p, int at, boolean killed) {
        p.state = St.TERMINATED; p.finish = at; p.remaining = 0; p.waitChildren = false;
        for (Thr t : p.threads) t.done = true;
        if (w.running == p.pid) w.running = -1;
        w.ready.remove(Integer.valueOf(p.pid));
        int save = w.time; w.time = at;
        sys(w, "terminate_process", "P" + p.pid + (killed ? " killed" : " finished") + ", PCB released, resources freed",
            "Reservation #" + p.pid + " (" + p.guest + ") " + (killed ? "cancelled" : "checks out") + ". " + p.room + " is released.");
        w.time = save;
    }

    static void sysYield(World w) {
        if (w.running == -1) return;
        PCB p = w.get(w.running);
        p.state = St.READY; w.ready.add(p.pid); w.running = -1;
        sys(w, "yield", "P" + p.pid + " gives up the CPU voluntarily -> back of ready queue",
            p.guest + " steps aside and lets the next guest go first.");
    }

    // ---- schedulers ----
    static boolean better(PCB a, PCB b, Cfg c) {
        switch (c.algo) {
            case "SJF":      return a.remaining < b.remaining;
            case "Priority": return a.priority < b.priority;
            default:         return false;   // FCFS / RR: queue order decides
        }
    }

    static int pick(World w, Cfg c) {
        int best = w.ready.get(0);
        for (int id : w.ready) if (better(w.get(id), w.get(best), c)) best = id;
        return best;
    }

    static String[] explain(World w, Cfg c, PCB p) {
        List<String> o = new ArrayList<>(), s = new ArrayList<>();
        for (int id : w.ready) {
            if (id == p.pid) continue;
            PCB q = w.get(id);
            switch (c.algo) {
                case "SJF":      o.add("P" + q.pid + "(" + q.remaining + ")"); s.add(q.guest + "(" + q.remaining + " min)"); break;
                case "Priority": o.add("P" + q.pid + "(prio " + q.priority + ")"); s.add(q.guest + "(" + tierName(q.priority) + ")"); break;
                default:         o.add("P" + q.pid); s.add(q.guest);
            }
        }
        String os, st;
        if (o.isEmpty()) {
            os = "P" + p.pid + " was the only process in the ready queue, so " + c.algo + " dispatches it immediately.";
            st = p.guest + " was the only guest waiting, so the front desk serves them right away.";
        } else {
            switch (c.algo) {
                case "FCFS":
                    os = "FCFS serves the process that entered the ready queue first. P" + p.pid + " was at the head. Still waiting: " + String.join(", ", o) + ".";
                    st = p.guest + " has been in the check-in line the longest, so they are called first. Still waiting: " + String.join(", ", s) + ".";
                    break;
                case "SJF":
                    os = "SJF picks the shortest remaining CPU time. P" + p.pid + " needs only " + p.remaining + " unit(s). Others (remaining): " + String.join(", ", o) + ".";
                    st = p.guest + " needs just " + p.remaining + " more minute(s) at the desk - the quickest request goes first. Others: " + String.join(", ", s) + ".";
                    break;
                case "Priority":
                    os = "Priority scheduling picks the lowest priority number. P" + p.pid + " has priority " + p.priority + ". Others: " + String.join(", ", o) + ".";
                    st = p.guest + " is a " + tierName(p.priority) + " guest (priority " + p.priority + "), so they are served before: " + String.join(", ", s) + ".";
                    break;
                default:
                    os = "Round Robin takes the head of the FIFO ready queue and gives it a quantum of " + c.quantum + " unit(s). P" + p.pid + " was first. Next in line: " + String.join(", ", o) + ".";
                    st = "Everyone gets a fair turn of " + c.quantum + " minute(s). " + p.guest + " was at the front of the line. Next: " + String.join(", ", s) + ".";
            }
        }
        return new String[]{os, st};
    }

    // ---- one clock tick = one time unit ----
    static void step(World w, Cfg c) {
        int t = w.time;
        w.kernelMode = false; w.lastCall = "";

        // 1) arrivals -> create_process / create_thread
        for (PCB p : w.procs) {
            if (p.state == St.NEW && p.arrival <= t) {
                p.state = St.READY; w.ready.add(p.pid);
                String par = p.parent > 0 ? " as child of P" + p.parent : "";
                String spar = p.parent > 0 ? " (part of group booking #" + p.parent + ")" : "";
                sys(w, "create_process", "P" + p.pid + " [" + p.guest + "]" + par + ": PCB allocated, NEW -> READY, priority " + p.priority,
                    "New booking accepted: Reservation #" + p.pid + " for " + p.guest + " (" + tierName(p.priority) + ")" + spar + ". Guest joins the check-in line.");
                StringBuilder tn = new StringBuilder();
                for (Thr th : p.threads) tn.append(tn.length() > 0 ? ", " : "").append("T").append(th.tid).append(" ").append(th.name);
                sys(w, "create_thread", p.threads.size() + " thread(s) in P" + p.pid + ": " + tn,
                    "Front-desk tasks assigned for #" + p.pid + ": " + tn + ".");
            }
        }

        // processes that are in I/O at the start of this unit
        List<PCB> ioNow = new ArrayList<>();
        for (PCB p : w.procs) if (p.state == St.WAITING && !p.waitChildren) ioNow.add(p);

        // 2) preemption checks
        if (w.running != -1) {
            PCB r = w.get(w.running);
            boolean rr = c.algo.equals("Round Robin");
            boolean slice = rr && w.quantumLeft <= 0 && !w.ready.isEmpty();
            boolean beaten = false;
            if (c.preempt && (c.algo.equals("SJF") || c.algo.equals("Priority")) && !w.ready.isEmpty())
                beaten = better(w.get(pick(w, c)), r, c);
            if (slice || beaten) {
                r.state = St.READY; w.ready.add(r.pid); w.running = -1;
                if (slice) sys(w, "timer_interrupt", "quantum expired for P" + r.pid + " -> RUNNING -> READY (tail of queue)",
                               "Time is up for " + r.guest + "; they go to the back of the line.");
                else sys(w, "preempt", "P" + r.pid + " preempted by a better candidate (" + c.algo + ")",
                         r.guest + " is interrupted because a more urgent request arrived.");
            } else if (rr && w.quantumLeft <= 0) {
                w.quantumLeft = c.quantum;   // nobody else is waiting: renew the slice
            }
        }

        // 3) dispatch
        if (w.running == -1 && !w.ready.isEmpty()) {
            int pid = pick(w, c);
            PCB p = w.get(pid);
            String[] why = explain(w, c, p);
            w.ready.remove(Integer.valueOf(pid));
            if (w.lastRun != -1 && w.lastRun != pid) {
                PCB old = w.get(w.lastRun);
                w.ctx++; w.switches.add(t);
                sys(w, "context_switch", "save registers of P" + old.pid + " (PC=" + old.regs[0] + "), load PCB of P" + pid,
                    "Receptionist closes " + old.guest + "'s folder and opens " + p.guest + "'s folder.");
            }
            p.state = St.RUNNING; w.running = pid; w.quantumLeft = c.quantum;
            if (p.firstRun < 0) p.firstRun = t;
            sys(w, "dispatch", "P" + pid + " READY -> RUNNING (" + c.algo + ")", "Front desk now serves " + p.guest + " (#" + pid + ").");
            w.decisions.add(new Decision(t, pid, c.algo, why[0], why[1]));
        }

        // 4) execute one unit of CPU
        PCB run = null;
        if (w.running != -1) {
            run = w.get(w.running);
            run.remaining--; run.segLeft--;
            run.regs[0]++;                                         // PC
            run.regs[1] = (run.regs[1] * 5 + run.pid * 3 + 7) % 251;   // ACC
            run.regs[2] = 4096 - run.regs[0] * 8;                  // SP
            run.regs[3] = run.segLeft == 0 ? 1 : 0;                // FLAGS
            w.quantumLeft--; w.lastRun = run.pid;
            Thr act = activeThread(run);
            if (act != null) {
                act.pc++;
                if (act.pc >= act.work) {
                    act.done = true;
                    user(w, "thread T" + act.tid + " '" + act.name + "' of P" + run.pid + " finished its work",
                         "Task '" + act.name + "' for " + run.guest + " is done.");
                    if (activeThread(run) == null)
                        sys(w, "join_thread", "main thread of P" + run.pid + " joined all worker threads",
                            "All tasks for " + run.guest + " are complete; the main desk clerk collects the results.");
                }
            }
            w.gantt.add(run.pid);
        } else {
            w.gantt.add(-1);
        }
        for (int id : w.ready) w.get(id).waited++;
        w.time = t + 1;

        // 5) end of a CPU burst: I/O request or termination
        if (run != null && run.segLeft == 0) {
            w.running = -1;
            if (run.seg + 1 < run.segs.length) {
                run.seg++; run.segLeft = run.segs[run.seg]; run.ioTotal += run.segLeft; run.state = St.WAITING;
                sys(w, "io_request", "P" + run.pid + " blocks for " + run.segLeft + " unit(s): RUNNING -> WAITING",
                    run.guest + " is sent to the cashier / housekeeping for " + run.segLeft + " min.");
            } else if (hasLiveChildren(w, run)) {
                run.state = St.WAITING; run.waitChildren = true;
                sys(w, "wait_children", "P" + run.pid + " waits for its child processes",
                    "Group booking #" + run.pid + " waits until every room in the group is checked out.");
            } else {
                sysTerminate(w, run, w.time, false);
            }
        }

        // 6) I/O completion (interrupt)
        for (PCB p : ioNow) {
            p.segLeft--;
            if (p.segLeft == 0) {
                p.seg++; p.segLeft = p.segs[p.seg]; p.state = St.READY; w.ready.add(p.pid);
                sys(w, "io_interrupt", "I/O finished for P" + p.pid + ": WAITING -> READY",
                    p.guest + " is back from the cashier / housekeeping and rejoins the check-in line.");
            }
        }

        // 7) parents waiting on children
        for (PCB p : w.procs) {
            if (p.waitChildren && !hasLiveChildren(w, p)) sysTerminate(w, p, w.time, false);
        }
    }

    static double[] stats(World w) {
        double wt = 0, tat = 0, rt = 0; int n = 0, busy = 0;
        for (PCB p : w.procs) {
            if (p.state == St.TERMINATED && p.finish >= 0) {
                tat += p.finish - p.arrival; wt += p.waited; rt += p.firstRun < 0 ? 0 : p.firstRun - p.arrival; n++;
            }
        }
        for (int g : w.gantt) if (g != -1) busy++;
        return new double[]{n == 0 ? 0 : wt / n, n == 0 ? 0 : tat / n, n == 0 ? 0 : rt / n,
                            w.time == 0 ? 0 : 100.0 * busy / w.time, n};
    }

    static List<String[]> compare(List<PCB> wl, Cfg base) {
        List<String[]> rows = new ArrayList<>();
        for (String a : new String[]{"FCFS", "SJF", "Priority", "Round Robin"}) {
            Cfg c = new Cfg(); c.algo = a; c.quantum = base.quantum; c.preempt = base.preempt;
            World w = newWorld(wl); int guard = 0;
            while (!w.done() && guard++ < 3000) step(w, c);
            double[] s = stats(w);
            rows.add(new String[]{a, String.format("%.2f", s[0]), String.format("%.2f", s[1]),
                                  String.format("%.2f", s[2]), "" + w.ctx, String.format("%.0f%%", s[3]), "" + w.time});
        }
        return rows;
    }

    // workload presets (hotel scenarios) 
    static final String[] PRESETS = {"Morning Check-in", "Afternoon Check-in", "Evening Check-in"};

    static List<PCB> preset(int which) {
        List<PCB> l = new ArrayList<>();
        switch (which) {
            case 1:
                l.add(mk(1, "Deticio's Group Tour", 2, 0, -1, 3, 4, 2, 2));
                l.add(mk(2, "Deticio - Room A", 3, 1, 1, 2, 3));
                l.add(mk(3, "Deticio - Room B", 3, 2, 1, 2, 3, 1, 1));
                l.add(mk(4, "Tomas", 1, 3, -1, 2, 3));
                l.add(mk(5, "Rojas", 3, 4, -1, 1, 2));
                break;
            case 2:
                l.add(mk(1, "Bilugan", 3, 0, -1, 2, 6));
                l.add(mk(2, "Bote", 1, 1, -1, 2, 2, 2, 2));
                l.add(mk(3, "Lomahan", 2, 2, -1, 1, 3));
                l.add(mk(4, "Cantero", 1, 3, -1, 3, 4));
                l.add(mk(5, "Bongat", 3, 5, -1, 1, 2, 1, 1));
                l.add(mk(6, "Trimothca", 2, 7, -1, 2, 3));
                break;
            default:
                l.add(mk(1, "Sevilla", 3, 0, -1, 2, 5, 2, 2));
                l.add(mk(2, "Dellomas", 2, 1, -1, 2, 3));
                l.add(mk(3, "Rojas", 1, 2, -1, 3, 4, 3, 1));
                l.add(mk(4, "Lagarto", 3, 3, -1, 1, 2));
                l.add(mk(5, "Pasco", 2, 4, -1, 2, 3, 2, 2));
                l.add(mk(6, "Sir Java", 1, 6, -1, 2, 2));
        }
        return l;
    }


    //  headless self-test of the engine
    static void selfTest() {
        for (int i = 0; i < PRESETS.length; i++) {
            Cfg c = new Cfg();
            for (String a : new String[]{"FCFS", "SJF", "Priority", "Round Robin"}) {
                for (boolean pre : new boolean[]{false, true}) {
                    c.algo = a; c.preempt = pre;
                    World w = newWorld(preset(i)); int g = 0;
                    while (!w.done() && g++ < 3000) step(w, c);
                    if (!w.done()) throw new IllegalStateException("did not finish: " + PRESETS[i] + " " + a);
                    double[] s = stats(w);
                    System.out.printf("%-24s %-12s pre=%-5b wt=%.2f tat=%.2f rt=%.2f ctx=%d t=%d%n", PRESETS[i], a, pre, s[0], s[1], s[2], w.ctx, w.time);
                }
            }
        }
        System.out.println("SELFTEST OK");
    }


    //  UI helpers
    static class Card extends JPanel {
        Card(LayoutManager lm) { super(lm); setOpaque(false); setBorder(new EmptyBorder(10, 12, 10, 12)); }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(Color.WHITE); g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 18, 18);
            g.setColor(LINE); g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 18, 18);
            g.dispose();
            super.paintComponent(g0);
        }
    }

    static class RoundBtn extends JButton {
        Color bg, fg;
        RoundBtn(String text, Color bg, Color fg) {
            super(text); this.bg = bg; this.fg = fg;
            setContentAreaFilled(false); setFocusPainted(false); setBorderPainted(false); setOpaque(false);
            setFont(F(Font.BOLD, 12)); setForeground(fg); setBorder(new EmptyBorder(7, 14, 7, 14));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color c = !isEnabled() ? new Color(0xD8CFC0) : getModel().isPressed() ? bg.darker() : getModel().isRollover() ? bg.brighter() : bg;
            g.setColor(c); g.fillRoundRect(0, 0, getWidth(), getHeight(), 16, 16);
            g.dispose();
            super.paintComponent(g0);
        }
    }

    static RoundBtn btn(String t, Color bg, Color fg) { RoundBtn b = new RoundBtn(t, bg, fg); b.setRolloverEnabled(true); return b; }

    static final String[][] MAP = {
        {"Kernel", "Hotel Management Office (the Manager)", "Controls everything: accepts requests and decides who is served."},
        {"User mode / Kernel mode", "Lobby (guest area) / Staff-only office", "Normal work happens in the lobby; privileged actions go through the office."},
        {"System call", "Request to the Manager", "A program asks the kernel to do something privileged."},
        {"Kernel log", "Manager's logbook", "Every request the kernel handled, in order."},
        {"Process", "Reservation (a guest request)", "A program in execution = a guest being served."},
        {"PCB", "Reservation card", "ID, state, tier, times and saved registers of one reservation."},
        {"PID", "Reservation No.", "Unique number of the process."},
        {"Priority", "Guest tier (VIP / Member / Regular)", "Lower number = served first (Priority scheduling)."},
        {"Arrival time", "Arrival at the lobby", "When the guest shows up."},
        {"CPU burst", "Minutes at the front desk", "Time actually served by the receptionist."},
        {"I/O burst", "Minutes at cashier / housekeeping", "Time waiting on something other than the CPU."},
        {"Registers (PC, ACC, SP, FLAGS)", "Folder: step, notes, page, flag", "Saved and restored on every context switch."},
        {"CPU", "Front-desk receptionist", "Serves only one guest at a time."},
        {"Ready queue", "Check-in line", "Guests waiting for the receptionist."},
        {"Context switch", "Swap guest folders", "Save one PCB, load another."},
        {"Time quantum", "Max minutes per turn", "Round Robin's time slice."},
        {"Parent / child process", "Group booking / room booking", "A parent cannot finish until all children finish."},
        {"Thread / TCB", "Staff task / task card", "Verify ID, Assign Room, Take Payment, Issue Key Card."},
        {"Shared vs private", "Shared: room, bill. Private: own checklist", "Threads share the process's resources but keep their own PC/stack."},
        {"create_process", "New booking", "Admits a guest into the system."},
        {"terminate_process", "Check-out", "Frees the room and the PCB."},
        {"create_thread / join_thread", "Assign task / collect results", "Spawn workers, then wait for them."},
        {"io_request", "Send to cashier / housekeeping", "Process leaves the CPU and WAITS."},
        {"yield", "Let the next guest go first", "Voluntarily give up the CPU."},
        {"Gantt chart", "Front-desk timeline", "Who used the CPU at each time unit."},
        {"Time Machine", "Rewind the day", "Go back to any earlier time unit and replay or branch."},
    };


    //  MAIN WINDOW
    static class App extends JFrame {
        final Cfg cfg = new Cfg();
        List<PCB> workload = preset(0);
        World cur;
        List<World> hist = new ArrayList<>();
        int cursor = 0, selectedPid = 1, presetIdx = 0;
        boolean storyView = false, updating = false;
        Decision selDec = null;
        final List<Runnable> skinHooks = new ArrayList<>();

        javax.swing.Timer timer;
        GanttPanel gantt; BoardPanel board;
        JLabel chip, statsLabel, tmLabel, statusLabel, sharedLabel, whyHead;
        JSlider slider, speed;
        JTable pcbTable, thrTable, statTable;
        AbstractTableModel pcbModel, thrModel, statModel;
        JList<Entry> logList; DefaultListModel<Entry> logModel = new DefaultListModel<>();
        JList<Decision> decList; DefaultListModel<Decision> decModel = new DefaultListModel<>();
        JTextArea whyText;
        JTabbedPane tabs;
        JComboBox<String> algoBox, presetBox;
        JSpinner quantum; JCheckBox preemptBox;
        RoundBtn viewBtn;

        String T(String os, String story) { return storyView ? story : os; }

        String stateName(St s) {
            if (!storyView) return s.name();
            switch (s) {
                case NEW: return "Booked";
                case READY: return "In line";
                case RUNNING: return "At desk";
                case WAITING: return "Cashier/HK";
                default: return "Checked out";
            }
        }

        App() {
            super("Hotel Reservation Management- Welcome to the FLAM Hotel!");
            setDefaultCloseOperation(EXIT_ON_CLOSE);
            setSize(1400, 880);
            setLocationRelativeTo(null);
            getContentPane().setBackground(CREAM);
            setLayout(new BorderLayout(0, 8));

            resetWorld();

            add(buildTop(), BorderLayout.NORTH);
            add(buildCenter(), BorderLayout.CENTER);
            add(buildBottom(), BorderLayout.SOUTH);

            timer = new javax.swing.Timer(700, e -> {
                if (cur.done() && cursor == hist.size() - 1) { timer.stop(); status("Simulation complete. Drag the Time Machine slider to rewind."); }
                else stepForward();
            });
            speed.addChangeListener(e -> timer.setDelay(1250 - speed.getValue() * 110));
            timer.setDelay(1250 - speed.getValue() * 110);

            applySkin();
            refresh();
        }

        // world control
        void resetWorld() {
            if (timer != null) timer.stop();
            cur = newWorld(workload);
            hist.clear(); hist.add(cur.copy()); cursor = 0; selDec = null;
            if (selectedPid > cur.procs.size()) selectedPid = 1;
        }

        void truncate() { while (hist.size() > cursor + 1) hist.remove(hist.size() - 1); }

        void stepForward() {
            if (cursor < hist.size() - 1) { cursor++; cur = hist.get(cursor).copy(); }
            else if (!cur.done()) { step(cur, cfg); hist.add(cur.copy()); cursor++; }
            refresh();
        }

        void stepBack() { if (cursor > 0) { cursor--; cur = hist.get(cursor).copy(); refresh(); } }

        void rewind(int t) { if (t >= 0 && t < hist.size()) { cursor = t; cur = hist.get(t).copy(); refresh(); } }

        void commit() { truncate(); hist.set(cursor, cur.copy()); }   // after a manual syscall at the current time

        void status(String s) { statusLabel.setText(s); }

        // ------------------------------------------------------------ build UI
        JComponent buildTop() {
            JPanel top = new JPanel(new BorderLayout(0, 6)); top.setOpaque(false);

            JPanel header = new JPanel(new BorderLayout()) {
                @Override protected void paintComponent(Graphics g0) {
                    Graphics2D g = (Graphics2D) g0;
                    g.setPaint(new GradientPaint(0, 0, DEEP, getWidth(), 0, CRIMSON));
                    g.fillRect(0, 0, getWidth(), getHeight());
                    g.setColor(GOLD); g.fillRect(0, getHeight() - 3, getWidth(), 3);
                }
            };
            header.setBorder(new EmptyBorder(10, 18, 12, 18));
            JPanel titles = new JPanel(new GridLayout(2, 1)); titles.setOpaque(false);
            JLabel title = new JLabel("HOTEL MANAGEMENT SYSTEM"); title.setFont(SERIF(Font.BOLD, 26)); title.setForeground(GOLD_L);
            JLabel sub = new JLabel(); sub.setFont(F(Font.PLAIN, 12)); sub.setForeground(CREAM);
            skinHooks.add(() -> sub.setText(T("Scenario-Driven Mini-OS Simulator  |  OS View  |  scenario: The FLAM Hotel reservation desk",
                                              "The FLAM Hotel Reservation Desk  |  Story View  |  every guest is a process")));
            titles.add(title); titles.add(sub);
            header.add(titles, BorderLayout.WEST);

            JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 6)); right.setOpaque(false);
            chip = new JLabel(" USER MODE "); chip.setOpaque(true); chip.setFont(F(Font.BOLD, 13));
            chip.setBorder(new EmptyBorder(7, 14, 7, 14));
            viewBtn = btn("Switch to Story View", GOLD, DEEP);
            viewBtn.addActionListener(e -> { storyView = !storyView; applySkin(); refresh(); });
            right.add(chip); right.add(viewBtn);
            header.add(right, BorderLayout.EAST);
            top.add(header, BorderLayout.NORTH);

            // controls
            JPanel ctl = new JPanel(); ctl.setOpaque(false); ctl.setLayout(new BoxLayout(ctl, BoxLayout.Y_AXIS));
            ctl.setBorder(new EmptyBorder(0, 14, 0, 14));
            JPanel r1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2)); r1.setOpaque(false);
            JPanel r2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2)); r2.setOpaque(false);

            presetBox = new JComboBox<>(PRESETS);
            presetBox.addActionListener(e -> {
                if (updating) return;
                presetIdx = presetBox.getSelectedIndex(); workload = preset(presetIdx); selectedPid = 1;
                resetWorld(); refresh(); status("Loaded preset: " + PRESETS[presetIdx]);
            });
            algoBox = new JComboBox<>(new String[]{"FCFS", "SJF", "Priority", "Round Robin"});
            algoBox.setSelectedItem("Round Robin");
            algoBox.addActionListener(e -> {
                if (updating) return;
                cfg.algo = (String) algoBox.getSelectedItem(); truncate(); enableCfg(); refresh();
                status("Algorithm changed to " + cfg.algo + " from t=" + cursor + " (history after this point was branched away).");
            });
            quantum = new JSpinner(new SpinnerNumberModel(3, 1, 10, 1));
            quantum.addChangeListener(e -> { if (!updating) { cfg.quantum = (Integer) quantum.getValue(); truncate(); refresh(); } });
            preemptBox = new JCheckBox(); preemptBox.setOpaque(false); preemptBox.setFont(F(Font.PLAIN, 12));
            preemptBox.addActionListener(e -> { cfg.preempt = preemptBox.isSelected(); truncate(); refresh(); });

            JLabel l1 = lbl(), l2 = lbl(), l3 = lbl();
            skinHooks.add(() -> { l1.setText(T("Workload:", "Today's guests:")); l2.setText(T("Algorithm:", "Serving rule:")); l3.setText(T("Quantum:", "Max minutes per turn:")); preemptBox.setText(T("Preemptive (SJF/Priority)", "Allow interrupting (SJF/Priority)")); });
            r1.add(l1); r1.add(presetBox); r1.add(l2); r1.add(algoBox); r1.add(l3); r1.add(quantum); r1.add(preemptBox);

            RoundBtn start = btn("Start", CRIMSON, Color.WHITE), pause = btn("Pause", DEEP, Color.WHITE),
                     step = btn("Step", GOLD, DEEP), back = btn("Back", GOLD, DEEP), reset = btn("Reset", MUTED, Color.WHITE);
            start.addActionListener(e -> { if (!(cur.done() && cursor == hist.size() - 1)) timer.start(); });
            pause.addActionListener(e -> timer.stop());
            step.addActionListener(e -> { timer.stop(); stepForward(); });
            back.addActionListener(e -> { timer.stop(); stepBack(); });
            reset.addActionListener(e -> { resetWorld(); refresh(); status("Simulation reset."); });
            speed = new JSlider(1, 10, 5); speed.setOpaque(false); speed.setPreferredSize(new Dimension(90, 24));
            RoundBtn addBtn = btn("Add Guest", GREEN, Color.WHITE), yieldBtn = btn("Yield", GOLD, DEEP),
                     kill = btn("Terminate", CRIMSON, Color.WHITE), cmp = btn("Compare All", DEEP, GOLD_L);
            skinHooks.add(() -> { addBtn.setText(T("Add Process", "Add Guest")); kill.setText(T("Terminate", "Check-out now")); yieldBtn.setText(T("Yield", "Let next go")); });
            addBtn.addActionListener(e -> addGuest());
            yieldBtn.addActionListener(e -> {
                if (cur.running == -1) { status("Nothing is running, so nothing can yield."); return; }
                sysYield(cur); commit(); refresh();
            });
            kill.addActionListener(e -> {
                PCB p = cur.get(selectedPid);
                if (p.state == St.TERMINATED) { status("That one is already finished."); return; }
                if (p.state == St.NEW) { status("It has not been admitted yet - step the clock first."); return; }
                sysTerminate(cur, p, cur.time, true); commit(); refresh();
            });
            cmp.addActionListener(e -> showCompare());
            JLabel sp = lbl(); skinHooks.add(() -> sp.setText(T("Speed:", "Pace:")));
            r2.add(start); r2.add(pause); r2.add(step); r2.add(back); r2.add(reset); r2.add(sp); r2.add(speed);
            r2.add(Box.createHorizontalStrut(10)); r2.add(addBtn); r2.add(yieldBtn); r2.add(kill); r2.add(cmp);
            ctl.add(r1); ctl.add(r2);

            JPanel bar = new JPanel(new BorderLayout()); bar.setBackground(GOLD_L); bar.setBorder(new EmptyBorder(5, 18, 5, 18));
            statsLabel = new JLabel(" "); statsLabel.setFont(F(Font.BOLD, 12)); statsLabel.setForeground(DEEP);
            bar.add(statsLabel, BorderLayout.CENTER);
            JPanel wrap = new JPanel(new BorderLayout()); wrap.setOpaque(false);
            wrap.add(ctl, BorderLayout.NORTH); wrap.add(bar, BorderLayout.SOUTH);
            top.add(wrap, BorderLayout.CENTER);
            enableCfg();
            return top;
        }

        JLabel lbl() { JLabel l = new JLabel(); l.setFont(F(Font.BOLD, 12)); l.setForeground(DEEP); return l; }

        void enableCfg() {
            quantum.setEnabled(cfg.algo.equals("Round Robin"));
            preemptBox.setEnabled(cfg.algo.equals("SJF") || cfg.algo.equals("Priority"));
        }

        JPanel titled(String os, String story, JComponent body, JComponent rightSide) {
            Card c = new Card(new BorderLayout(0, 6));
            JPanel head = new JPanel(new BorderLayout()); head.setOpaque(false);
            JLabel l = new JLabel(); l.setFont(SERIF(Font.BOLD, 15)); l.setForeground(CRIMSON);
            skinHooks.add(() -> l.setText(T(os, story)));
            head.add(l, BorderLayout.WEST);
            if (rightSide != null) head.add(rightSide, BorderLayout.EAST);
            c.add(head, BorderLayout.NORTH); c.add(body, BorderLayout.CENTER);
            return c;
        }

        JComponent buildCenter() {
            gantt = new GanttPanel();
            JScrollPane gs = new JScrollPane(gantt, ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
            gs.setBorder(null); gs.getViewport().setBackground(Color.WHITE); gs.setPreferredSize(new Dimension(300, 140));
            JLabel legend = new JLabel(); legend.setFont(F(Font.PLAIN, 11)); legend.setForeground(MUTED);
            skinHooks.add(() -> legend.setText(T("red marker = context switch, gold line = now, click a block for 'Why?'", "red marker = guest swap, gold line = now, click a block for 'Why?'")));
            JPanel ganttCard = titled("Gantt Chart (CPU timeline)", "Front-Desk Timeline", gs, legend);

            board = new BoardPanel();
            JScrollPane bs = new JScrollPane(board, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
            bs.setBorder(null); bs.getViewport().setBackground(Color.WHITE);
            JLabel lg2 = new JLabel(); lg2.setFont(F(Font.PLAIN, 11)); lg2.setForeground(MUTED);
            skinHooks.add(() -> lg2.setText(T("5-state life cycle - click a card to inspect its PCB/TCBs", "Guest journey - click a card to inspect that reservation")));
            JPanel boardCard = titled("Process States & Ready Queue", "Where Every Guest Is Right Now", bs, lg2);

            JPanel left = new JPanel(new BorderLayout(0, 8)); left.setOpaque(false);
            left.add(ganttCard, BorderLayout.NORTH); left.add(boardCard, BorderLayout.CENTER);

            // right: tabs
            tabs = new JTabbedPane(); tabs.setFont(F(Font.BOLD, 12));
            pcbModel = new PcbModel();
            pcbTable = styledTable(pcbModel);
            pcbTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
            pcbTable.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
                @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int r, int c) {
                    Component comp = super.getTableCellRendererComponent(t, v, sel, foc, r, c);
                    setHorizontalAlignment(CENTER);
                    comp.setForeground(INK);
                    if (sel) comp.setBackground(GOLD_L);
                    else if (r < cur.procs.size()) comp.setBackground(tint(cur.procs.get(r).state));
                    else comp.setBackground(Color.WHITE);
                    return comp;
                }
            });
            pcbTable.getSelectionModel().addListSelectionListener(e -> {
                if (updating || e.getValueIsAdjusting()) return;
                int r = pcbTable.getSelectedRow();
                if (r >= 0) { selectedPid = r + 1; updateThreads(); board.repaint(); }
            });
            tabs.addTab("PCB", new JScrollPane(pcbTable));

            thrModel = new ThrModel();
            thrTable = styledTable(thrModel);
            sharedLabel = new JLabel(); sharedLabel.setFont(F(Font.PLAIN, 12)); sharedLabel.setVerticalAlignment(SwingConstants.TOP);
            sharedLabel.setBorder(new EmptyBorder(8, 10, 8, 10)); sharedLabel.setOpaque(true); sharedLabel.setBackground(CREAM);
            JPanel thrPanel = new JPanel(new BorderLayout(0, 6));
            thrPanel.add(sharedLabel, BorderLayout.NORTH); thrPanel.add(new JScrollPane(thrTable), BorderLayout.CENTER);
            tabs.addTab("Threads", thrPanel);

            statModel = new StatModel();
            statTable = styledTable(statModel);
            tabs.addTab("Stats", new JScrollPane(statTable));

            decList = new JList<>(decModel);
            decList.setFont(F(Font.PLAIN, 12));
            decList.setCellRenderer(new DefaultListCellRenderer() {
                @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean sel, boolean foc) {
                    Decision d = (Decision) v;
                    PCB p = cur.get(d.pid);
                    String s = storyView ? "t=" + d.t + "  serve " + p.guest : "t=" + d.t + "  dispatch P" + d.pid;
                    super.getListCellRendererComponent(l, s, i, sel, foc);
                    setBorder(new EmptyBorder(3, 8, 3, 8));
                    setForeground(sel ? DEEP : pc(d.pid).darker());
                    if (sel) setBackground(GOLD_L);
                    return this;
                }
            });
            decList.addListSelectionListener(e -> {
                if (updating || e.getValueIsAdjusting()) return;
                Decision d = decList.getSelectedValue();
                if (d != null) { selDec = d; showWhy(); }
            });
            whyText = new JTextArea(); whyText.setEditable(false); whyText.setLineWrap(true); whyText.setWrapStyleWord(true);
            whyText.setFont(F(Font.PLAIN, 14)); whyText.setBorder(new EmptyBorder(10, 12, 10, 12)); whyText.setBackground(CREAM);
            whyHead = new JLabel(" "); whyHead.setFont(SERIF(Font.BOLD, 15)); whyHead.setForeground(CRIMSON); whyHead.setBorder(new EmptyBorder(8, 12, 0, 12));
            JPanel whyRight = new JPanel(new BorderLayout()); whyRight.setBackground(CREAM);
            whyRight.add(whyHead, BorderLayout.NORTH); whyRight.add(whyText, BorderLayout.CENTER);
            JSplitPane whySplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, new JScrollPane(decList), whyRight);
            whySplit.setDividerLocation(150); whySplit.setBorder(null);
            tabs.addTab("Why?", whySplit);

            String[] mh = {"OS term", "Story term", "Meaning"};
            JTable mapTable = styledTable(new DefaultTableModel(MAP, mh) { @Override public boolean isCellEditable(int r, int c) { return false; } });
            mapTable.getColumnModel().getColumn(0).setPreferredWidth(150); mapTable.getColumnModel().getColumn(1).setPreferredWidth(190); mapTable.getColumnModel().getColumn(2).setPreferredWidth(280);
            tabs.addTab("Story <-> OS Map", new JScrollPane(mapTable));

            JPanel rightCard = titled("Inspector", "Hotel Inspector", tabs, null);

            JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, rightCard);
            split.setResizeWeight(0.55); split.setDividerLocation(740); split.setBorder(null); split.setOpaque(false);
            split.setBorder(new EmptyBorder(0, 12, 0, 12));
            return split;
        }

        JComponent buildBottom() {
            // time machine
            JPanel tm = new JPanel(new BorderLayout(10, 0)); tm.setOpaque(false);
            JLabel tl = new JLabel(); tl.setFont(SERIF(Font.BOLD, 15)); tl.setForeground(CRIMSON);
            skinHooks.add(() -> tl.setText(T("Time Machine", "Rewind the Day")));
            slider = new JSlider(0, 0, 0); slider.setOpaque(false); slider.setPaintTicks(true);
            slider.addChangeListener(e -> { if (updating) return; timer.stop(); rewind(slider.getValue()); });
            tmLabel = new JLabel(" "); tmLabel.setFont(F(Font.BOLD, 12)); tmLabel.setForeground(DEEP);
            tm.add(tl, BorderLayout.WEST); tm.add(slider, BorderLayout.CENTER); tm.add(tmLabel, BorderLayout.EAST);

            logList = new JList<>(logModel);
            logList.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
            logList.setCellRenderer(new DefaultListCellRenderer() {
                @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean sel, boolean foc) {
                    Entry e = (Entry) v;
                    super.getListCellRendererComponent(l, String.format("t=%02d  %s", e.t, storyView ? e.story : e.os), i, sel, foc);
                    setForeground(e.kernel ? CRIMSON : MUTED);
                    setBackground(sel ? GOLD_L : Color.WHITE);
                    return this;
                }
            });
            logList.addListSelectionListener(e -> {
                if (updating || e.getValueIsAdjusting()) return;
                Entry en = logList.getSelectedValue();
                if (en == null) return;
                for (Decision d : cur.decisions) if (d.t == en.t && en.os.contains("dispatch")) { selDec = d; showWhy(); tabs.setSelectedIndex(3); break; }
            });
            JScrollPane ls = new JScrollPane(logList); ls.setBorder(null); ls.setPreferredSize(new Dimension(300, 140));

            statusLabel = new JLabel("Ready. Press Start or Step."); statusLabel.setFont(F(Font.ITALIC, 12)); statusLabel.setForeground(MUTED);
            JLabel legend = new JLabel(); legend.setFont(F(Font.PLAIN, 11)); legend.setForeground(MUTED);
            skinHooks.add(() -> legend.setText(T("click a dispatch line for its 'Why?'", "click a dispatch line to hear why")));
            JPanel lr = new JPanel(new BorderLayout()); lr.setOpaque(false);
            lr.add(statusLabel, BorderLayout.WEST); lr.add(legend, BorderLayout.EAST);
            JPanel logBody = new JPanel(new BorderLayout(0, 4)); logBody.setOpaque(false);
            logBody.add(ls, BorderLayout.CENTER); logBody.add(lr, BorderLayout.SOUTH);
            JPanel logCard = titled("Kernel Log", "Manager's Logbook", logBody, null);

            JPanel bottom = new JPanel(new BorderLayout(0, 6)); bottom.setOpaque(false);
            bottom.setBorder(new EmptyBorder(0, 12, 12, 12));
            JPanel tmCard = new Card(new BorderLayout()); tmCard.setBorder(new EmptyBorder(6, 12, 6, 12)); tmCard.add(tm, BorderLayout.CENTER);
            bottom.add(tmCard, BorderLayout.NORTH); bottom.add(logCard, BorderLayout.CENTER);
            return bottom;
        }

        JTable styledTable(TableModel m) {
            JTable t = new JTable(m);
            t.setRowHeight(24); t.setFont(F(Font.PLAIN, 12)); t.setShowGrid(false); t.setIntercellSpacing(new Dimension(0, 1));
            t.setSelectionBackground(GOLD_L); t.setSelectionForeground(INK); t.setFillsViewportHeight(true);
            JTableHeader h = t.getTableHeader(); h.setFont(F(Font.BOLD, 12)); h.setBackground(CRIMSON); h.setForeground(Color.WHITE);
            h.setReorderingAllowed(false);
            return t;
        }

        Color tint(St s) {
            switch (s) {
                case NEW: return new Color(0xF3EFE6);
                case READY: return new Color(0xFFF3CF);
                case RUNNING: return new Color(0xD9F0DE);
                case WAITING: return new Color(0xFFE0D6);
                default: return new Color(0xE6E6E6);
            }
        }

        // actions
        void applySkin() {
            viewBtn.setText(storyView ? "Switch to OS View" : "Switch to Story View");
            for (Runnable r : skinHooks) r.run();
            pcbModel.fireTableStructureChanged(); thrModel.fireTableStructureChanged(); statModel.fireTableStructureChanged();
            setPcbWidths();
            showWhy();
        }

        void setPcbWidths() {
            int[] w = {50, 120, 80, 50, 60, 55, 70, 40, 40, 55, 50, 55};
            for (int i = 0; i < w.length && i < pcbTable.getColumnCount(); i++) pcbTable.getColumnModel().getColumn(i).setPreferredWidth(w[i]);
        }

        void addGuest() {
            JTextField name = new JTextField("Walk-in Guest");
            JComboBox<String> tier = new JComboBox<>(new String[]{"VIP (priority 1)", "Member (priority 2)", "Regular (priority 3)"}); tier.setSelectedIndex(2);
            JSpinner cpu = new JSpinner(new SpinnerNumberModel(4, 1, 15, 1)), io = new JSpinner(new SpinnerNumberModel(0, 0, 8, 1)), thr = new JSpinner(new SpinnerNumberModel(2, 1, 4, 1));
            JPanel p = new JPanel(new GridLayout(0, 2, 8, 8));
            p.add(new JLabel(T("Name", "Guest name"))); p.add(name);
            p.add(new JLabel(T("Priority", "Tier"))); p.add(tier);
            p.add(new JLabel(T("CPU burst", "Minutes at front desk"))); p.add(cpu);
            p.add(new JLabel(T("I/O burst (0 = none)", "Cashier/housekeeping min (0 = none)"))); p.add(io);
            p.add(new JLabel(T("Threads", "Staff tasks"))); p.add(thr);
            if (JOptionPane.showConfirmDialog(this, p, T("create_process()", "New Booking"), JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
            int c = (Integer) cpu.getValue(), i = (Integer) io.getValue();
            int[] segs = (i > 0 && c >= 2) ? new int[]{(c + 1) / 2, i, c - (c + 1) / 2} : new int[]{c};
            String nm = name.getText().trim().isEmpty() ? "Guest" : name.getText().trim();
            PCB np = mk(cur.procs.size() + 1, nm, tier.getSelectedIndex() + 1, cur.time, -1, (Integer) thr.getValue(), segs);
            truncate();
            workload.add(np); cur.procs.add(np.copy()); hist.set(cursor, cur.copy());
            timer.stop(); refresh();
            status("Added " + nm + " - it will be admitted (create_process) on the next step.");
        }

        void showCompare() {
            List<String[]> rows = compare(workload, cfg);
            String[] cols = storyView
                ? new String[]{"Rule", "Avg wait in line", "Avg total stay", "Avg first-served delay", "Guest swaps", "Desk busy", "Day length"}
                : new String[]{"Algorithm", "Avg waiting", "Avg turnaround", "Avg response", "Ctx switches", "CPU util", "Total time"};
            JTable t = styledTable(new DefaultTableModel(rows.toArray(new String[0][]), cols) { @Override public boolean isCellEditable(int r, int c) { return false; } });
            t.setPreferredScrollableViewportSize(new Dimension(640, 110));
            JPanel p = new JPanel(new BorderLayout(0, 8));
            JLabel hint = new JLabel("Same workload (" + PRESETS[presetIdx] + (cfg.algo.equals("Round Robin") ? ", quantum " + cfg.quantum : "") + (cfg.preempt ? ", preemptive" : "") + ")");
            hint.setFont(F(Font.ITALIC, 12));
            p.add(hint, BorderLayout.NORTH); p.add(new JScrollPane(t), BorderLayout.CENTER);
            JOptionPane.showMessageDialog(this, p, T("Compare all schedulers", "Which serving rule is fairest?"), JOptionPane.PLAIN_MESSAGE);
        }

        void onGanttClick(int idx) {
            int pid = cur.gantt.get(idx);
            tabs.setSelectedIndex(3);
            if (pid == -1) {
                selDec = null; decList.clearSelection();
                whyHead.setText(T("t=" + idx + "  CPU idle", "Minute " + idx + "  Front desk idle"));
                whyText.setText(T("The ready queue was empty, so the CPU had nothing to run (idle).",
                                  "No guest was waiting in line, so the receptionist had nothing to do."));
                return;
            }
            Decision found = null;
            for (Decision d : cur.decisions) if (d.t <= idx && d.pid == pid) found = d;
            selDec = found; selectedPid = pid; showWhy(); refresh();
        }

        void showWhy() {
            if (whyText == null) return;
            if (selDec == null) {
                whyHead.setText(T("Why was it scheduled?", "Why this guest?"));
                whyText.setText(T("Click a block in the Gantt chart, a dispatch line in the kernel log, or a decision in the list to see a plain-language reason.",
                                  "Click a block in the timeline, a 'serves' line in the logbook, or a name in the list to hear the reason in plain words."));
                return;
            }
            PCB p = cur.get(selDec.pid);
            whyHead.setText(T("t=" + selDec.t + "  P" + selDec.pid + " dispatched  [" + selDec.algo + "]",
                              "Minute " + selDec.t + "  " + p.guest + " called to the desk  [" + selDec.algo + "]"));
            whyText.setText(T(selDec.os, selDec.story));
        }

        // refresh
        void refresh() {
            updating = true;
            if (selDec != null && selDec.t >= cur.time) { selDec = null; decList.clearSelection(); showWhy(); }
            slider.setMaximum(Math.max(0, hist.size() - 1)); slider.setValue(cursor);
            slider.setMajorTickSpacing(Math.max(1, hist.size() / 10));
            tmLabel.setText(T("t = " + cursor + " / " + (hist.size() - 1), "minute " + cursor + " of " + (hist.size() - 1)));

            pcbModel.fireTableDataChanged(); thrModel.fireTableDataChanged(); statModel.fireTableDataChanged();
            if (selectedPid >= 1 && selectedPid <= cur.procs.size()) pcbTable.setRowSelectionInterval(selectedPid - 1, selectedPid - 1);
            updateThreads();

            double[] s = stats(cur);
            statsLabel.setText(String.format(T("Avg waiting %.2f   |   Avg turnaround %.2f   |   Avg response %.2f   |   Context switches %d   |   CPU util %.0f%%   |   Finished %d/%d   |   %s",
                                               "Avg wait in line %.2f   |   Avg total stay %.2f   |   Avg first-served delay %.2f   |   Guest swaps %d   |   Desk busy %.0f%%   |   Checked out %d/%d   |   %s"),
                               s[0], s[1], s[2], cur.ctx, s[3], (int) s[4], cur.procs.size(),
                               cfg.algo + (cfg.algo.equals("Round Robin") ? " (q=" + cfg.quantum + ")" : cfg.preempt && !cfg.algo.equals("FCFS") ? " (preemptive)" : "")));

            decModel.clear(); for (Decision d : cur.decisions) decModel.addElement(d);
            if (selDec != null) decList.setSelectedValue(selDec, true);
            logModel.clear(); for (Entry e : cur.log) logModel.addElement(e);
            if (logModel.size() > 0) logList.ensureIndexIsVisible(logModel.size() - 1);

            if (cur.kernelMode) {
                chip.setText(T("KERNEL MODE  -  " + cur.lastCall + "()", "STAFF OFFICE  -  Manager: " + cur.lastCall));
                chip.setBackground(GOLD); chip.setForeground(DEEP);
            } else {
                chip.setText(T("USER MODE", "LOBBY (guest area)"));
                chip.setBackground(GREEN); chip.setForeground(Color.WHITE);
            }
            gantt.revalidate(); gantt.repaint(); board.repaint();
            int x = GanttPanel.PAD + cur.time * GanttPanel.CELL;
            gantt.scrollRectToVisible(new Rectangle(Math.max(0, x - 200), 0, 400, 10));
            updating = false;
        }

        void updateThreads() {
            if (selectedPid < 1 || selectedPid > cur.procs.size()) return;
            PCB p = cur.get(selectedPid);
            String sh, pr;
            if (storyView) {
                sh = "<b>Shared by all tasks of Reservation #" + p.pid + ":</b> guest <b>" + p.guest + "</b>, " + p.room + " (" + p.roomType + "), the guest bill, the ID document, tier " + tierName(p.priority) + ".";
                pr = "<b>Private to each task:</b> its own checklist step, notes, and status.";
            } else {
                sh = "<b>Shared by all threads of P" + p.pid + ":</b> PID, address space/code, heap + globals, open files (" + p.room + "), priority " + p.priority + ", PCB registers PC=" + p.regs[0] + " ACC=" + p.regs[1] + ".";
                pr = "<b>Private to each thread:</b> TID, program counter, stack pointer, own registers, thread state.";
            }
            sharedLabel.setText("<html><body style='width:430px'>" + sh + "<br>" + pr + "</body></html>");
            thrModel.fireTableDataChanged();
        }

        // table models
        class PcbModel extends AbstractTableModel {
            final String[] os = {"PID", "Name", "State", "Prio", "Arrival", "Burst", "Remain", "PC", "ACC", "SP", "FLAGS", "Parent"};
            final String[] st = {"Res #", "Guest", "Status", "Tier", "Arrives", "Service", "Time left", "Step", "Notes", "Page", "Flag", "Group"};
            public int getRowCount() { return cur == null ? 0 : cur.procs.size(); }
            public int getColumnCount() { return 12; }
            @Override public String getColumnName(int c) { return storyView ? st[c] : os[c]; }
            public Object getValueAt(int r, int c) {
                PCB p = cur.procs.get(r);
                switch (c) {
                    case 0: return storyView ? "#" + p.pid : "P" + p.pid;
                    case 1: return p.guest;
                    case 2: return p.waitChildren ? (storyView ? "Group wait" : "WAIT(child)") : stateName(p.state);
                    case 3: return storyView ? tierName(p.priority) : "" + p.priority;
                    case 4: return p.arrival; case 5: return p.burst; case 6: return p.remaining;
                    case 7: return p.regs[0]; case 8: return p.regs[1]; case 9: return p.regs[2]; case 10: return p.regs[3];
                    default: return p.parent > 0 ? (storyView ? "#" + p.parent : "P" + p.parent) : "-";
                }
            }
        }

        class ThrModel extends AbstractTableModel {
            public int getRowCount() { return selectedPid >= 1 && selectedPid <= cur.procs.size() ? cur.get(selectedPid).threads.size() + 1 : 0; }
            public int getColumnCount() { return 5; }
            @Override public String getColumnName(int c) {
                String[] os = {"TID", "Function", "State", "PC (private)", "Stack ptr (private)"};
                String[] st = {"Task #", "Staff task", "Status", "Progress (own)", "Own notepad"};
                return storyView ? st[c] : os[c];
            }
            String tState(PCB p, Thr t) {
                if (p.state == St.NEW) return stateName(St.NEW);
                if (t == null) {   // main thread
                    if (p.state == St.TERMINATED) return stateName(St.TERMINATED);
                    if (activeThread(p) != null) return storyView ? "waiting (join)" : "BLOCKED (join)";
                    return stateName(p.state);
                }
                if (t.done) return stateName(St.TERMINATED);
                if (p.state == St.RUNNING) return t == activeThread(p) ? stateName(St.RUNNING) : stateName(St.READY);
                if (p.state == St.WAITING) return stateName(St.WAITING);
                return stateName(p.state);
            }
            public Object getValueAt(int r, int c) {
                PCB p = cur.get(selectedPid);
                Thr t = r == 0 ? null : p.threads.get(r - 1);
                switch (c) {
                    case 0: return "T" + (t == null ? 0 : t.tid);
                    case 1: return t == null ? (storyView ? "Main desk clerk" : "main()") : t.name;
                    case 2: return tState(p, t);
                    case 3: return t == null ? "-" : t.pc + " / " + t.work;
                    default: return String.format("0x%04X", 0x7000 - (t == null ? 0 : t.tid) * 256 - (t == null ? 0 : t.pc) * 8);
                }
            }
        }

        class StatModel extends AbstractTableModel {
            public int getRowCount() { return cur.procs.size(); }
            public int getColumnCount() { return 5; }
            @Override public String getColumnName(int c) {
                String[] os = {"Process", "Waiting", "Turnaround", "Response", "State"};
                String[] st = {"Reservation", "Wait in line", "Total stay", "First-served delay", "Status"};
                return storyView ? st[c] : os[c];
            }
            public Object getValueAt(int r, int c) {
                PCB p = cur.procs.get(r);
                boolean fin = p.state == St.TERMINATED && p.finish >= 0;
                switch (c) {
                    case 0: return (storyView ? "#" + p.pid + " " + p.guest : "P" + p.pid + " " + p.guest);
                    case 1: return p.state == St.NEW ? "-" : "" + p.waited;
                    case 2: return fin ? "" + (p.finish - p.arrival) : "-";
                    case 3: return p.firstRun >= 0 ? "" + (p.firstRun - p.arrival) : "-";
                    default: return stateName(p.state);
                }
            }
        }

        // custom panels
        class GanttPanel extends JPanel {
            static final int CELL = 36, PAD = 14, TOP = 26, H = 46;
            int selT = -1;
            GanttPanel() {
                setBackground(Color.WHITE);
                addMouseListener(new MouseAdapter() {
                    @Override public void mouseClicked(MouseEvent e) {
                        int idx = (e.getX() - PAD) / CELL;
                        if (e.getX() >= PAD && idx >= 0 && idx < cur.gantt.size()) { selT = idx; onGanttClick(idx); }
                    }
                });
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            }
            @Override public Dimension getPreferredSize() { return new Dimension(PAD * 2 + Math.max(20, cur.gantt.size() + 4) * CELL, 100); }
            @Override protected void paintComponent(Graphics g0) {
                super.paintComponent(g0);
                Graphics2D g = (Graphics2D) g0;
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int n = cur.gantt.size();
                for (int i = 0; i < n; i++) {
                    int x = PAD + i * CELL, pid = cur.gantt.get(i);
                    if (pid == -1) {
                        g.setColor(new Color(0xEFE9DC)); g.fillRect(x, TOP, CELL, H);
                        g.setColor(MUTED); g.setFont(F(Font.PLAIN, 10)); g.drawString("idle", x + 7, TOP + H / 2 + 4);
                    } else {
                        g.setColor(pc(pid)); g.fillRect(x, TOP, CELL, H);
                        g.setColor(Color.WHITE); g.setFont(F(Font.BOLD, 11));
                        String s = storyView ? cur.get(pid).guest : "P" + pid;
                        if (storyView && s.length() > 4) s = s.substring(0, 4);
                        FontMetrics fm = g.getFontMetrics();
                        g.drawString(s, x + (CELL - fm.stringWidth(s)) / 2, TOP + H / 2 + 4);
                    }
                    g.setColor(Color.WHITE); g.drawRect(x, TOP, CELL, H);
                    g.setColor(MUTED); g.setFont(F(Font.PLAIN, 10)); g.drawString("" + i, x - 2, TOP + H + 14);
                }
                g.drawString("" + n, PAD + n * CELL - 2, TOP + H + 14);
                for (int s : cur.switches) {
                    int x = PAD + s * CELL;
                    g.setColor(new Color(0xD01F2E));
                    g.fillPolygon(new int[]{x - 6, x + 6, x}, new int[]{TOP - 12, TOP - 12, TOP - 1}, 3);
                    g.drawLine(x, TOP, x, TOP + H);
                }
                if (selT >= 0 && selT < n) { g.setColor(DEEP); g.setStroke(new BasicStroke(2.5f)); g.drawRect(PAD + selT * CELL, TOP, CELL, H); g.setStroke(new BasicStroke(1f)); }
                g.setColor(GOLD); g.setStroke(new BasicStroke(2f));
                int cx = PAD + cur.time * CELL; g.drawLine(cx, TOP - 14, cx, TOP + H + 4);
                g.setStroke(new BasicStroke(1f));
            }
        }

        class BoardPanel extends JPanel implements Scrollable {
            final St[] cols = {St.NEW, St.READY, St.RUNNING, St.WAITING, St.TERMINATED};
            BoardPanel() {
                setBackground(Color.WHITE);
                addMouseListener(new MouseAdapter() {
                    @Override public void mouseClicked(MouseEvent e) {
                        int cw = Math.max(1, getWidth() / 5), col = Math.min(4, e.getX() / cw), idx = (e.getY() - 32) / 42;
                        List<PCB> l = column(cols[col]);
                        if (e.getY() >= 32 && idx >= 0 && idx < l.size()) { selectedPid = l.get(idx).pid; refresh(); }
                    }
                });
            }
            @Override public Dimension getPreferredSize() {
                int mx = 3;
                for (St s : cols) mx = Math.max(mx, column(s).size());
                return new Dimension(600, 40 + mx * 42);
            }
            public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
            public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 21; }
            public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return 84; }
            public boolean getScrollableTracksViewportWidth() { return true; }
            public boolean getScrollableTracksViewportHeight() { return getParent() instanceof JViewport && getParent().getHeight() > getPreferredSize().height; }
            List<PCB> column(St s) {
                List<PCB> l = new ArrayList<>();
                if (s == St.READY) { for (int id : cur.ready) l.add(cur.get(id)); }
                else for (PCB p : cur.procs) if (p.state == s) l.add(p);
                return l;
            }
            @Override protected void paintComponent(Graphics g0) {
                super.paintComponent(g0);
                Graphics2D g = (Graphics2D) g0;
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int cw = Math.max(1, getWidth() / 5);
                String[] os = {"NEW", "READY QUEUE", "RUNNING (CPU)", "WAITING (I/O)", "TERMINATED"};
                String[] st = {"Booked", "Check-in Line", "At Front Desk", "Cashier / Housekeeping", "Checked Out"};
                for (int c = 0; c < 5; c++) {
                    int x = c * cw;
                    g.setColor(tint(cols[c])); g.fillRoundRect(x + 3, 2, cw - 6, getHeight() - 6, 12, 12);
                    g.setColor(c == 2 ? GREEN : CRIMSON); g.fillRoundRect(x + 3, 2, cw - 6, 24, 12, 12); g.fillRect(x + 3, 14, cw - 6, 12);
                    g.setColor(Color.WHITE); g.setFont(F(Font.BOLD, 11));
                    String h = storyView ? st[c] : os[c];
                    FontMetrics fm = g.getFontMetrics();
                    while (fm.stringWidth(h) > cw - 12 && h.length() > 3) h = h.substring(0, h.length() - 2);
                    g.drawString(h, x + (cw - fm.stringWidth(h)) / 2, 19);
                    List<PCB> l = column(cols[c]);
                    for (int i = 0; i < l.size(); i++) {
                        PCB p = l.get(i);
                        int y = 32 + i * 42;
                        g.setColor(Color.WHITE); g.fillRoundRect(x + 8, y, cw - 16, 37, 10, 10);
                        g.setColor(p.pid == selectedPid ? DEEP : LINE); g.setStroke(new BasicStroke(p.pid == selectedPid ? 2.2f : 1f));
                        g.drawRoundRect(x + 8, y, cw - 16, 37, 10, 10); g.setStroke(new BasicStroke(1f));
                        g.setColor(pc(p.pid)); g.fillRoundRect(x + 8, y, 7, 37, 6, 6);
                        g.setColor(INK); g.setFont(F(Font.BOLD, 11));
                        String t1 = (c == 1 ? (i + 1) + ". " : "") + (storyView ? p.guest : "P" + p.pid + " " + p.guest);
                        while (g.getFontMetrics().stringWidth(t1) > cw - 34 && t1.length() > 3) t1 = t1.substring(0, t1.length() - 2);
                        g.drawString(t1, x + 20, y + 15);
                        g.setColor(MUTED); g.setFont(F(Font.PLAIN, 10));
                        String t2;
                        if (p.waitChildren) t2 = storyView ? "waits for group" : "wait(children)";
                        else if (c == 3) t2 = (storyView ? "away " : "I/O ") + p.segLeft + (storyView ? " min" : " left");
                        else if (c == 4) t2 = storyView ? "stay " + (p.finish - p.arrival) + " min" : "TAT " + (p.finish - p.arrival);
                        else if (c == 0) t2 = storyView ? "arrives min " + p.arrival : "arrives t=" + p.arrival;
                        else t2 = storyView ? tierName(p.priority) + " - " + p.remaining + " min left" : "prio " + p.priority + " - rem " + p.remaining;
                        while (g.getFontMetrics().stringWidth(t2) > cw - 34 && t2.length() > 3) t2 = t2.substring(0, t2.length() - 2);
                        g.drawString(t2, x + 20, y + 29);
                    }
                }
            }
        }
    }

    public static void main(String[] args) {
        if (args.length > 0 && args[0].equals("--selftest")) { selfTest(); return; }
        try { UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName()); } catch (Exception ignored) { }
        SwingUtilities.invokeLater(() -> new App().setVisible(true));
    }
}
