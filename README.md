# Hotel Management Process Simulator (StoryKernel)

A scenario-driven mini operating-system simulator written in Java Swing. Every hotel guest is an OS **process**, the front-desk receptionist is the **CPU**, and the hotel manager is the **kernel**. Flip between **OS View** and **Story View** to see the same simulation in technical terms or in plain hotel language.

> Built as an Operating Systems course project to make process management, CPU scheduling and threads easier to understand.

<!-- Add a screenshot: save it as docs/screenshot.png and uncomment the line below -->
<!-- ![Screenshot](docs/screenshot.png) -->

## Features

- **Dual View** - one click switches every label, log line and explanation between OS terms and hotel-story terms.
- **5-state process life cycle** - NEW, READY, RUNNING, WAITING, TERMINATED, shown on a live board.
- **CPU schedulers** - First Come First Served (FCFS, non-preemptive) and Round Robin (adjustable quantum, 1-10).
- **Gantt chart** - CPU timeline with idle blocks, context-switch markers and a "now" cursor. Click a block to see why it was scheduled.
- **"Why?" explainer** - plain-language reason for every dispatch decision.
- **Time Machine** - slider and Back/Step buttons to rewind to any time unit, then replay or branch into a what-if (change scheduler or add a process mid-run).
- **Kernel log** - every system call (`create_process`, `dispatch`, `context_switch`, `io_request`, `io_interrupt`, `yield`, `terminate_process`, ...) with user/kernel mode indicator.
- **PCB and TCB inspector** - process control block (PID, state, priority, PC, ACC, SP, FLAGS, parent) and per-thread view showing what is shared vs private.
- **Parent/child processes** - a group booking waits until all its room bookings finish.
- **I/O bursts** - guests go to the cashier/housekeeping (WAITING) and return via an I/O interrupt.
- **Interactive controls** - Add Process, Yield, Terminate, speed slider, 3 preset workloads.
- **Compare All** - runs the same workload under FCFS and Round Robin and compares average waiting, turnaround and response time, context switches and CPU utilization.
- **Story <-> OS Map** tab - glossary mapping each OS concept to its hotel counterpart.

## OS concept to hotel story

| OS concept | Hotel story |
|---|---|
| Kernel | Hotel Management Office (the Manager) |
| User / Kernel mode | Lobby / Staff-only office |
| Process / PCB | Reservation / Reservation card |
| CPU | Front-desk receptionist |
| Ready queue | Check-in line |
| Context switch | Swap guest folders |
| Time quantum | Max minutes per turn |
| Threads / TCB | Staff tasks (Verify ID, Assign Room, Take Payment, Issue Key Card) |
| I/O burst | Cashier / housekeeping |
| Parent / child process | Group booking / room booking |

The full table is available inside the app (Inspector > "Story <-> OS Map").

## Getting started

### Requirements
- JDK 17 or newer (the code uses only standard Java and Swing, no external libraries)
- Optional: Apache NetBeans (the project is a NetBeans Ant project)

### Run with NetBeans
1. Clone the repository and open the folder as a project in NetBeans.
2. Open **Project Properties > Run** and set the main class to `storykernel.Main`.
3. Press **Run**.

### Run from the command line

```bash
git clone https://github.com/<your-username>/HotelManagementProcess.git
cd HotelManagementProcess

# compile
mkdir -p build/classes
javac -d build/classes src/storykernel/*.java

# run the GUI
java -cp build/classes storykernel.Main
```

On Windows PowerShell, create the folder with `mkdir build\classes` and compile with `javac -d build\classes src\storykernel\*.java`.

### Headless self-test

Runs every preset under both schedulers without opening a window and prints the metrics:

```bash
java -cp build/classes storykernel.Main --selftest
```

A successful run ends with `SELFTEST OK`.

## How to use

1. Pick a **workload** (Morning, Afternoon or Evening Check-in) and a **scheduler**.
2. Press **Start** to run automatically, or **Step** to advance one time unit.
3. Watch guests move across the board, and the Gantt chart and kernel log fill in.
4. Click a Gantt block or a `dispatch` log line to open the **Why?** explanation.
5. Drag the **Time Machine** slider back, then change the scheduler or add a guest to branch the timeline.
6. Press **Compare All** to see FCFS vs Round Robin on the same workload.
7. Use **Switch to Story View** to toggle the wording.

## Project structure

```
src/storykernel/
  Main.java             Entry point (GUI and --selftest)
  Gui.java              Swing interface: board, Gantt, inspector, Time Machine
  Kernel.java           Simulation engine: PCB/TCB, World state, system calls, step(), stats, compare
  Scheduler.java        Abstract scheduling policy
  Fcfs.java             First Come First Served
  RoundRobin.java       Round Robin with configurable quantum
  Scenario.java         Abstract "story" skin (labels, wording, presets, term map)
  HotelManagement.java  The hotel scenario
  StoryKernel.java      Earlier single-file version (also had SJF and Priority scheduling)
```

### Architecture

The engine is separated from the story. `Kernel` only knows about processes and schedulers, and asks a `Scenario` for all wording. The `World` object is deep-copied every time unit, which is what powers the Time Machine.

### Extending

- **New scheduler**: extend `Scheduler` and implement `name()`, `pick()` and `explain()`; override `quantum()` / `shouldPreempt()` for time slicing.
- **New scenario** (e.g. a restaurant or hospital): extend `Scenario`, provide labels, state names, term map and presets, then pass it to `new Gui(...)` in `Main`.

## Tech stack

Java, Swing/AWT, Apache Ant (NetBeans project).

## Authors

- Maria Sevilla and team

## License

Released under the [MIT License](LICENSE).
