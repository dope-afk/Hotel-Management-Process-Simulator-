package storykernel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import storykernel.Kernel.Pcb;
import storykernel.Kernel.ProcessState;

public class HotelManagement extends Scenario {
    private final Map<String, String> L = new HashMap<>();

    public HotelManagement() {
        //  header / controls
        L.put("subtitle", "The FLAM Hotel Reservation Desk  |  Story View  ");
        L.put("workload", "Today's guests:");
        L.put("scheduler", "Serving rule:");
        L.put("quantum", "Max minutes per turn:");
        L.put("speed", "Pace:");
        L.put("add", "Add Guest");
        L.put("terminate", "Check-out now");
        L.put("yield", "Let next go");
        L.put("chip.user", "LOBBY (guest area)");
        L.put("chip.kernel", "STAFF OFFICE  -  Manager: %s");
        L.put("tag.kernel", "[MANAGER]");
        L.put("tag.user", "[LOBBY]");
        
        //  cards
        L.put("board.title", "Where Every Guest Is Right Now");
        L.put("board.legend", "Guest journey");
        L.put("board.cols", "Booked|Check-in Line|At Front Desk|Cashier / HK|Checked Out");
        L.put("board.away", "away %d min");
        L.put("board.groupwait", "waits for group");
        L.put("board.stay", "stay %d min");
        L.put("board.arrives", "arrives min %d");
        L.put("board.left", "%s - %d min left");
        L.put("gantt.title", "Front-Desk Timeline");
        L.put("gantt.legend", "red marker = guest swap, gold line = now");
        L.put("inspector", "Hotel Inspector");
        L.put("tm.title", "Rewind the Day");
        L.put("tm.pos", "minute %d of %d");
        L.put("log.title", "Manager's Logbook");
        L.put("log.legend", "click a dispatch line to hear why");
        
        // Why? explainer
        L.put("why.title", "Why this guest?");
        L.put("why.hint", "Click a block in the timeline, a 'serves' line in the logbook, or a name in the list to hear the reason in plain words.");
        L.put("why.head", "Minute %d  %s called to the desk  [%s]");
        L.put("why.idle.head", "Minute %d  Front desk idle");
        L.put("why.idle.text", "No guest was waiting in line, so the receptionist had nothing to do.");
        L.put("why.item", "t=%d  serve %s");
        
        // tables
        L.put("pcb.cols", "Res #|Guest|Status|Tier|Arrives|Service|Time left|Step|Notes|Page|Flag|Group");
        L.put("thr.cols", "Task #|Staff task|Status|Progress (own)|Own notepad");
        L.put("stat.cols", "Reservation|Wait in line|Total stay|First-served delay|Status");
        L.put("cmp.cols", "Rule|Avg wait in line|Avg total stay|Avg first-served delay|Guest swaps|Desk busy|Day length");
        L.put("cmp.title", "Which serving rule is fairest?");
        L.put("id.prefix", "#");
        L.put("thr.main", "Main desk clerk");
        L.put("thr.joinwait", "waiting (join)");
        L.put("group.wait", "Group wait");
        L.put("shared.text", "<b>Shared by all tasks of Reservation #%d:</b> guest <b>%s</b>, %s (%s), the guest bill, the ID document, tier %s.");
        L.put("private.text", "<b>Private to each task:</b> its own checklist step, notes, and status.");
        L.put("stats.format", "Avg wait in line %.2f   |   Avg total stay %.2f   |   Avg first-served delay %.2f   |   Guest swaps %d   |   Desk busy %.0f%%   |   Checked out %d/%d   |   %s");
        
        // add-process dialog
        L.put("dlg.title", "New Booking");
        L.put("dlg.name", "Guest name");
        L.put("dlg.prio", "Tier");
        L.put("dlg.cpu", "Minutes at front desk");
        L.put("dlg.io", "Cashier/housekeeping min (0 = none)");
        L.put("dlg.thr", "Staff tasks");
    }

    @Override public String scenarioName() { return "The FLAM Hotel reservation desk"; }

    @Override public String windowTitle() { return "Hotel Reservation Management- Welcome to the FLAM Hotel!"; }

    @Override public String headerTitle() { return "HOTEL MANAGEMENT SYSTEM"; }

    @Override public String[] presetNames() { return new String[]{"Morning Check-in", "Afternoon Check-in", "Evening Check-in"}; }

    @Override public String[] taskNames() { return new String[]{"Verify ID", "Assign Room", "Take Payment", "Issue Key Card"}; }

    @Override public String tierName(int p) { return p == 1 ? "VIP" : p == 2 ? "Member" : "Regular"; }

    @Override public String resourceType(int p) { return p == 1 ? "Suite" : p == 2 ? "Family" : "Standard"; }

    @Override public String resourceName(int pid) { return "Rm " + (100 + pid); }

    @Override public String stateName(ProcessState s) {
        switch (s) {
            case NEW: return "Booked";
            case READY: return "In line";
            case RUNNING: return "At desk";
            case WAITING: return "Cashier/HK";
            default: return "Checked out";
        }
    }

    @Override public String label(String key) { return L.getOrDefault(key, key); }

    @Override public String story(String event, Pcb p, Pcb q, String... x) {
        switch (event) {
            case "create_process":
                return "New booking accepted: Reservation #" + p.pid + " for " + p.guest + " (" + tierName(p.priority) + ")"
                     + (p.parent > 0 ? " (part of group booking #" + p.parent + ")" : "") + ". Guest joins the check-in line.";
            case "create_thread":
                return "Front-desk tasks assigned for #" + p.pid + ": " + x[0] + ".";
            case "terminate":
                return "Reservation #" + p.pid + " (" + p.guest + ") " + (x[0].equals("killed") ? "cancelled" : "checks out") + ". " + p.room + " is released.";
            case "yield":
                return p.guest + " steps aside and lets the next guest go first.";
            case "timer_interrupt":
                return "Time is up for " + p.guest + "; they go to the back of the line.";
            case "dispatch":
                return "Front desk now serves " + p.guest + " (#" + p.pid + ").";
            case "context_switch":
                return "Receptionist closes " + p.guest + "'s folder and opens " + q.guest + "'s folder.";
            case "thread_done":
                return "Task '" + x[0] + "' for " + p.guest + " is done.";
            case "join_thread":
                return "All tasks for " + p.guest + " are complete; the main desk clerk collects the results.";
            case "io_request":
                return p.guest + " is sent to the cashier / housekeeping for " + x[0] + " min.";
            case "wait_children":
                return "Group booking #" + p.pid + " waits until every room in the group is checked out.";
            case "io_interrupt":
                return p.guest + " is back from the cashier / housekeeping and rejoins the check-in line.";
            case "why_only":
                return p.guest + " was the only guest waiting, so the front desk serves them right away.";
            case "why_fcfs":
                return p.guest + " has been in the check-in line the longest, so they are called first. Still waiting: " + x[0] + ".";
            case "why_rr":
                return "Everyone gets a fair turn of " + x[1] + " minute(s). " + p.guest + " was at the front of the line. Next: " + x[0] + ".";
            default:
                return event;
        }
    }

    @Override public String[][] termMap() {
        return new String[][]{
            {"Kernel", "Hotel Management Office (the Manager)", "Controls everything: accepts requests and decides who is served."},
            {"User mode / Kernel mode", "Lobby (guest area) / Staff-only office", "Normal work happens in the lobby; privileged actions go through the office."},
            {"System call", "Request to the Manager", "A program asks the kernel to do something privileged."},
            {"Kernel log", "Manager's logbook", "Every request the kernel handled, in order."},
            {"Process", "Reservation (a guest request)", "A program in execution = a guest being served."},
            {"PCB", "Reservation card", "ID, state, tier, times and saved registers of one reservation."},
            {"PID", "Reservation No.", "Unique number of the process."},
            {"Priority (PCB field)", "Guest tier (VIP / Member / Regular)", "Stored in the PCB and shown on the card."},
            {"Arrival time", "Arrival at the lobby", "When the guest shows up."},
            {"CPU burst", "Minutes at the front desk", "Time actually served by the receptionist."},
            {"I/O burst", "Minutes at cashier / housekeeping", "Time waiting on something other than the CPU."},
            {"Registers (PC, ACC, SP, FLAGS)", "Folder: step, notes, page, flag", "Saved and restored on every context switch."},
            {"CPU", "Front-desk receptionist", "Serves only one guest at a time."},
            {"Ready queue", "Check-in line", "Guests waiting for the receptionist."},
            {"FCFS", "First in line is served first", "Each guest keeps the desk until done or sent to the cashier."},
            {"Round Robin", "Everyone gets a short turn", "After the time quantum the guest goes to the back of the line."},
            {"Time quantum", "Max minutes per turn", "Round Robin's time slice."},
            {"Context switch", "Swap guest folders", "Save one PCB, load another."},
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
    }

    @Override public List<Pcb> preset(int which) {
        List<Pcb> l = new ArrayList<>();
        switch (which) {
            case 1:   // Afternoon: a group booking (parent + two child room bookings)
                l.add(process(1, "Deticio", 2, 0, -1, 3, 4, 2, 2));
                l.add(process(2, "Deticio - Room A", 3, 1, 1, 2, 3));
                l.add(process(3, "Deticio - Room B", 3, 2, 1, 2, 3, 1, 1));
                l.add(process(4, "Tomas", 1, 3, -1, 2, 3));
                l.add(process(5, "Rojas", 3, 4, -1, 1, 2));
                break;
            case 2:   // Evening: one long request first, then shorter ones
                l.add(process(1, "Bilugan", 3, 0, -1, 2, 6));
                l.add(process(2, "Bote", 1, 1, -1, 2, 2, 2, 2));
                l.add(process(3, "Lomahan", 2, 2, -1, 1, 3));
                l.add(process(4, "Cantero", 1, 3, -1, 3, 4));
                l.add(process(5, "Bongat", 3, 5, -1, 1, 2, 1, 1));
                l.add(process(6, "Trimothca", 2, 7, -1, 2, 3));
                break;
            default:  // Morning
                l.add(process(1, "Sevilla", 3, 0, -1, 2, 5, 2, 2));
                l.add(process(2, "Dellomas", 2, 1, -1, 2, 3));
                l.add(process(3, "Rojas", 1, 2, -1, 3, 4, 3, 1));
                l.add(process(4, "Lagarto", 3, 3, -1, 1, 2));
                l.add(process(5, "Pasco", 2, 4, -1, 2, 3, 2, 2));
                l.add(process(6, "Sir Java", 1, 6, -1, 2, 2));
        }
        return l;
    }
}
