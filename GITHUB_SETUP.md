# GitHub Posting Sheet (not part of the repo - copy values into GitHub)

## Repository name
`HotelManagementProcess`  (alternatives: `hotel-os-simulator`, `story-kernel`)

## Short description (About box, max ~350 chars)
Scenario-driven mini-OS simulator in Java Swing: hotel guests are processes, the front desk is the CPU. Visualizes FCFS and Round Robin scheduling, context switches, threads, I/O and a rewindable Time Machine, with a Story View / OS View toggle.

## Topics (tags)
`java` `swing` `operating-system` `os-simulator` `cpu-scheduling` `round-robin` `fcfs` `process-management` `gantt-chart` `netbeans` `education` `visualization` `threads` `context-switch`

## Visibility
Public (good for a portfolio) - or Private if your instructor requires it.

## Before you push - check these

1. **Main class**: `nbproject/project.properties` has `main.class=storykernel.StoryKernel`, which is the older single-file version. Change it to `main.class=storykernel.Main` so the NetBeans Run button and the built JAR launch the current app.
2. **Java version**: `javac.source=26` and `javac.target=26` force a very new JDK. Change both to `17` so more people can build it.
3. **Private files**: `nbproject/private/` (it contains your local Windows path) is excluded by the included `.gitignore`.
4. **Old file**: `StoryKernel.java` duplicates the engine and GUI that now live in `Kernel.java` and `Gui.java`. Keep it as history, or delete it to avoid confusion (then update the README structure section).
5. **Screenshot**: take one of the app (OS View and Story View), save as `docs/screenshot.png`, and uncomment the image line in the README.
6. **License name**: confirm the name in `LICENSE`, and add teammates in the README Authors section.

## Suggested folder layout in the repo

```
HotelManagementProcess/
  src/storykernel/*.java
  nbproject/            (project.xml, project.properties, build-impl.xml, genfiles.properties)
  build.xml
  manifest.mf
  docs/screenshot.png
  README.md
  LICENSE
  .gitignore
```

## Commands (from the project folder)

```bash
git init
git add .
git commit -m "Initial commit: Hotel Management Process Simulator"
git branch -M main
git remote add origin https://github.com/<your-username>/HotelManagementProcess.git
git push -u origin main
```

Create the empty repository on GitHub first (do not tick "Add README", since you already have one).

## Optional: first release
Tag `v1.0.0`, title "v1.0.0 - First release", and attach `dist/HotelManagementProcess.jar` (built via NetBeans Clean and Build). Release notes:

- FCFS and Round Robin schedulers
- Dual Story/OS view
- Gantt chart, Why? explainer, Time Machine
- PCB/TCB inspector and kernel log
- Three preset hotel workloads and Compare All

## Suggested commit message style
`feat: add ...`, `fix: ...`, `docs: ...`, `refactor: ...`
