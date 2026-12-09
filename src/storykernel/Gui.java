package storykernel;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

import storykernel.Kernel.*;

public class Gui {

    // theme (crimson + gold)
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

    static Color tint(ProcessState s) {
        switch (s) {
            case NEW: return new Color(0xF3EFE6);
            case READY: return new Color(0xFFF3CF);
            case RUNNING: return new Color(0xD9F0DE);
            case WAITING: return new Color(0xFFE0D6);
            default: return new Color(0xE6E6E6);
        }
    }

    // state
    final Scenario scenario;
    final Fcfs fcfs = new Fcfs();
    final RoundRobin rr = new RoundRobin(3);
    Scheduler scheduler = rr;

    List<Pcb> workload;
    World cur;
    final List<World> hist = new ArrayList<>();      // Time Machine: one snapshot per time unit
    int cursor = 0, selectedPid = 1, presetIdx = 0;
    boolean storyView = false, updating = false;
    Decision selDec = null;
    final List<Runnable> skinHooks = new ArrayList<>();   // re-label everything when the view is switched

    JFrame frame;
    final JPanel root;
    javax.swing.Timer timer;
    GanttPanel gantt; BoardPanel board;
    JLabel chip, statsLabel, tmLabel, statusLabel, sharedLabel, whyHead;
    JSlider slider, speed;
    JTable pcbTable, thrTable, statTable;
    AbstractTableModel pcbModel, thrModel, statModel;
    JList<LogEntry> logList; final DefaultListModel<LogEntry> logModel = new DefaultListModel<>();
    JList<Decision> decList; final DefaultListModel<Decision> decModel = new DefaultListModel<>();
    JTextArea whyText;
    JTabbedPane tabs;
    JComboBox<String> algoBox, presetBox;
    JSpinner quantum;
    RoundBtn viewBtn;

    String T(String os, String key) { return storyView ? scenario.label(key) : os; }

    String stateName(ProcessState s) { return storyView ? scenario.stateName(s) : s.name(); }

    String id(Pcb p) { return storyView ? scenario.label("id.prefix") + p.pid : "P" + p.pid; }

    public Gui(Scenario scenario) {
        this.scenario = scenario;
        workload = scenario.preset(0);
        resetWorld();

        root = new JPanel(new BorderLayout(0, 8));
        root.setBackground(CREAM);
        root.add(buildTop(), BorderLayout.NORTH);
        root.add(buildCenter(), BorderLayout.CENTER);
        root.add(buildBottom(), BorderLayout.SOUTH);

        timer = new javax.swing.Timer(700, e -> {
            if (cur.done() && cursor == hist.size() - 1) { timer.stop(); status("Simulation complete."); }
            else stepForward();
        });
        speed.addChangeListener(e -> timer.setDelay(1250 - speed.getValue() * 110));
        timer.setDelay(1250 - speed.getValue() * 110);

        applySkin();
        refresh();
    }

    public void show() {
        frame = new JFrame(scenario.windowTitle());
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setContentPane(root);
        frame.setSize(1400, 880);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    // world control + Time Machine
    void resetWorld() {
        if (timer != null) timer.stop();
        cur = Kernel.newWorld(scenario, workload);
        hist.clear(); hist.add(cur.copy()); cursor = 0; selDec = null;
        if (selectedPid > cur.procs.size()) selectedPid = 1;
    }

    /** Drops the "future" (used when something changes after rewinding: a what-if branch). */
    void truncate() { while (hist.size() > cursor + 1) hist.remove(hist.size() - 1); }

    void stepForward() {
        if (cursor < hist.size() - 1) { cursor++; cur = hist.get(cursor).copy(); }          // replay
        else if (!cur.done()) { Kernel.step(cur, scheduler); hist.add(cur.copy()); cursor++; }
        refresh();
    }

    void stepBack() { if (cursor > 0) { cursor--; cur = hist.get(cursor).copy(); refresh(); } }
    void rewind(int t) { if (t >= 0 && t < hist.size()) { cursor = t; cur = hist.get(t).copy(); refresh(); } }
    void commit() { truncate(); hist.set(cursor, cur.copy()); }

    void status(String s) { statusLabel.setText(s); }

    // top: header + controls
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
        JLabel title = new JLabel(scenario.headerTitle()); title.setFont(SERIF(Font.BOLD, 26)); title.setForeground(GOLD_L);
        JLabel sub = new JLabel(); sub.setFont(F(Font.PLAIN, 12)); sub.setForeground(CREAM);
        skinHooks.add(() -> sub.setText(storyView ? scenario.label("subtitle")
            : "Scenario-Driven Mini-OS Simulator  |  OS View  |  scenario: " + scenario.scenarioName()));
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

        presetBox = new JComboBox<>(scenario.presetNames());
        presetBox.addActionListener(e -> {
            if (updating) return;
            timer.stop();
            presetIdx = presetBox.getSelectedIndex(); workload = scenario.preset(presetIdx); selectedPid = 1;
            resetWorld(); refresh(); status("Loaded preset: " + scenario.presetNames()[presetIdx]);
        });
        algoBox = new JComboBox<>(new String[]{fcfs.name(), rr.name()});
        algoBox.setSelectedItem(rr.name());
        algoBox.addActionListener(e -> {
            if (updating) return;
            scheduler = algoBox.getSelectedIndex() == 0 ? fcfs : rr;
            truncate(); enableCfg(); refresh();
            status("Scheduler changed to " + scheduler.name() + " from t=" + cursor + " (history after this point was branched away).");
        });
        quantum = new JSpinner(new SpinnerNumberModel(3, 1, 10, 1));
        quantum.addChangeListener(e -> { if (!updating) { rr.quantum = (Integer) quantum.getValue(); truncate(); refresh(); } });

        JLabel l1 = lbl(), l2 = lbl(), l3 = lbl();
        skinHooks.add(() -> {
            l1.setText(T("Workload:", "workload"));
            l2.setText(T("Scheduler:", "scheduler"));
            l3.setText(T("Quantum:", "quantum"));
        });
        r1.add(l1); r1.add(presetBox); r1.add(l2); r1.add(algoBox); r1.add(l3); r1.add(quantum);

        RoundBtn start = btn("Start", CRIMSON, Color.WHITE), pause = btn("Pause", DEEP, Color.WHITE),
                 step = btn("Step", GOLD, DEEP), back = btn("Back", GOLD, DEEP), reset = btn("Reset", MUTED, Color.WHITE);
        start.addActionListener(e -> { if (!(cur.done() && cursor == hist.size() - 1)) timer.start(); });
        pause.addActionListener(e -> timer.stop());
        step.addActionListener(e -> { timer.stop(); stepForward(); });
        back.addActionListener(e -> { timer.stop(); stepBack(); });
        reset.addActionListener(e -> { resetWorld(); refresh(); status("Simulation reset."); });
        speed = new JSlider(1, 10, 5); speed.setOpaque(false); speed.setPreferredSize(new Dimension(90, 24));

        RoundBtn addBtn = btn("Add Process", GREEN, Color.WHITE), yieldBtn = btn("Yield", GOLD, DEEP),
                 kill = btn("Terminate", CRIMSON, Color.WHITE), cmp = btn("Compare All", DEEP, GOLD_L);
        skinHooks.add(() -> {
            addBtn.setText(T("Add Process", "add"));
            kill.setText(T("Terminate", "terminate"));
            yieldBtn.setText(T("Yield", "yield"));
        });
        addBtn.addActionListener(e -> addProcessDialog());
        yieldBtn.addActionListener(e -> {
            if (cur.running == -1) { status("Nothing is running, so nothing can yield."); return; }
            Kernel.yield(cur); commit(); refresh();
        });
        kill.addActionListener(e -> {
            Pcb p = cur.get(selectedPid);
            if (p.state == ProcessState.TERMINATED) { status("That one is already finished."); return; }
            if (p.state == ProcessState.NEW) { status("It has not been admitted yet - step the clock first."); return; }
            Kernel.terminate(cur, p, cur.time, true); commit(); refresh();
        });
        cmp.addActionListener(e -> showCompare());
        JLabel sp = lbl(); skinHooks.add(() -> sp.setText(T("Speed:", "speed")));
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

    void enableCfg() { quantum.setEnabled(scheduler == rr); }

    JPanel titled(String os, String key, JComponent body, JComponent rightSide) {
        Card c = new Card(new BorderLayout(0, 6));
        JPanel head = new JPanel(new BorderLayout()); head.setOpaque(false);
        JLabel l = new JLabel(); l.setFont(SERIF(Font.BOLD, 15)); l.setForeground(CRIMSON);
        skinHooks.add(() -> l.setText(T(os, key)));
        head.add(l, BorderLayout.WEST);
        if (rightSide != null) head.add(rightSide, BorderLayout.EAST);
        c.add(head, BorderLayout.NORTH); c.add(body, BorderLayout.CENTER);
        return c;
    }

    // centre: board + Gantt (left), inspector (right)
    JComponent buildCenter() {
        board = new BoardPanel();
        JScrollPane bs = new JScrollPane(board, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        bs.setBorder(null); bs.getViewport().setBackground(Color.WHITE);
        JLabel lg2 = new JLabel(); lg2.setFont(F(Font.PLAIN, 11)); lg2.setForeground(MUTED);
        skinHooks.add(() -> lg2.setText(T("5-state life cycle", "board.legend")));
        JPanel boardCard = titled("Process States & Ready Queue", "board.title", bs, lg2);

        gantt = new GanttPanel();
        JScrollPane gs = new JScrollPane(gantt, ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        gs.setBorder(null); gs.getViewport().setBackground(Color.WHITE); gs.setPreferredSize(new Dimension(300, 140));
        JLabel legend = new JLabel(); legend.setFont(F(Font.PLAIN, 11)); legend.setForeground(MUTED);
        skinHooks.add(() -> legend.setText(T("red marker = context switch", "gantt.legend")));
        JPanel ganttCard = titled("Gantt Chart (CPU timeline)", "gantt.title", gs, legend);

        JPanel left = new JPanel(new BorderLayout(0, 8)); left.setOpaque(false);
        left.add(boardCard, BorderLayout.CENTER); left.add(ganttCard, BorderLayout.SOUTH);

        // inspector tabs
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
                String text = storyView ? String.format(scenario.label("why.item"), d.t, cur.get(d.pid).guest) : "t=" + d.t + "  dispatch P" + d.pid;
                super.getListCellRendererComponent(l, text, i, sel, foc);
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

        JTable mapTable = styledTable(new DefaultTableModel(scenario.termMap(), new String[]{"OS term", "Story term", "Meaning"}) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        });
        mapTable.getColumnModel().getColumn(0).setPreferredWidth(150);
        mapTable.getColumnModel().getColumn(1).setPreferredWidth(190);
        mapTable.getColumnModel().getColumn(2).setPreferredWidth(280);
        tabs.addTab("Story <-> OS Map", new JScrollPane(mapTable));

        JPanel rightCard = titled("Inspector", "inspector", tabs, null);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, rightCard);
        split.setResizeWeight(0.55); split.setDividerLocation(740); split.setOpaque(false);
        split.setBorder(new EmptyBorder(0, 12, 0, 12));
        return split;
    }

    // bottom: Time Machine + kernel log
    JComponent buildBottom() {
        JPanel tm = new JPanel(new BorderLayout(10, 0)); tm.setOpaque(false);
        JLabel tl = new JLabel(); tl.setFont(SERIF(Font.BOLD, 15)); tl.setForeground(CRIMSON);
        skinHooks.add(() -> tl.setText(T("Time Machine", "tm.title")));
        slider = new JSlider(0, 0, 0); slider.setOpaque(false); slider.setPaintTicks(true);
        slider.addChangeListener(e -> { if (updating) return; timer.stop(); rewind(slider.getValue()); });
        tmLabel = new JLabel(" "); tmLabel.setFont(F(Font.BOLD, 12)); tmLabel.setForeground(DEEP);
        tm.add(tl, BorderLayout.WEST); tm.add(slider, BorderLayout.CENTER); tm.add(tmLabel, BorderLayout.EAST);

        logList = new JList<>(logModel);
        logList.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        logList.setCellRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean sel, boolean foc) {
                LogEntry e = (LogEntry) v;
                super.getListCellRendererComponent(l, String.format("t=%02d  %s", e.t, storyView ? e.story : e.os), i, sel, foc);
                setForeground(e.kernel ? CRIMSON : MUTED);
                setBackground(sel ? GOLD_L : Color.WHITE);
                return this;
            }
        });
        logList.addListSelectionListener(e -> {
            if (updating || e.getValueIsAdjusting()) return;
            LogEntry en = logList.getSelectedValue();
            if (en == null || !en.os.contains("dispatch")) return;
            for (Decision d : cur.decisions) if (d.t == en.t) { selDec = d; showWhy(); tabs.setSelectedIndex(3); break; }
        });
        JScrollPane ls = new JScrollPane(logList); ls.setBorder(null); ls.setPreferredSize(new Dimension(300, 140));

        statusLabel = new JLabel("Ready. Press Start or Step."); statusLabel.setFont(F(Font.ITALIC, 12)); statusLabel.setForeground(MUTED);
        JLabel legend = new JLabel(); legend.setFont(F(Font.PLAIN, 11)); legend.setForeground(MUTED);
        skinHooks.add(() -> legend.setText(T("click a dispatch line for its 'Why?'", "log.legend")));
        JPanel lr = new JPanel(new BorderLayout()); lr.setOpaque(false);
        lr.add(statusLabel, BorderLayout.WEST); lr.add(legend, BorderLayout.EAST);
        JPanel logBody = new JPanel(new BorderLayout(0, 4)); logBody.setOpaque(false);
        logBody.add(ls, BorderLayout.CENTER); logBody.add(lr, BorderLayout.SOUTH);
        JPanel logCard = titled("Kernel Log", "log.title", logBody, null);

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

    // actions
    void applySkin() {
        viewBtn.setText(storyView ? "Switch to OS View" : "Switch to Story View");
        for (Runnable r : skinHooks) r.run();
        pcbModel.fireTableStructureChanged(); thrModel.fireTableStructureChanged(); statModel.fireTableStructureChanged();
        int[] w = {50, 120, 80, 50, 60, 55, 70, 40, 40, 55, 50, 55};
        for (int i = 0; i < w.length && i < pcbTable.getColumnCount(); i++) pcbTable.getColumnModel().getColumn(i).setPreferredWidth(w[i]);
        showWhy();
    }

    /** The user-triggered create_process system call. */
    void addProcessDialog() {
        JTextField name = new JTextField("Walk-in Guest");
        JComboBox<String> tier = new JComboBox<>(new String[]{scenario.tierName(1), scenario.tierName(2), scenario.tierName(3)});
        tier.setSelectedIndex(2);
        JSpinner cpu = new JSpinner(new SpinnerNumberModel(4, 1, 15, 1)), io = new JSpinner(new SpinnerNumberModel(0, 0, 8, 1)),
                 thr = new JSpinner(new SpinnerNumberModel(2, 1, 4, 1));
        JPanel p = new JPanel(new GridLayout(0, 2, 8, 8));
        p.add(new JLabel(T("Name", "dlg.name"))); p.add(name);
        p.add(new JLabel(T("Priority", "dlg.prio"))); p.add(tier);
        p.add(new JLabel(T("CPU burst", "dlg.cpu"))); p.add(cpu);
        p.add(new JLabel(T("I/O burst (0 = none)", "dlg.io"))); p.add(io);
        p.add(new JLabel(T("Threads", "dlg.thr"))); p.add(thr);
        if (JOptionPane.showConfirmDialog(root, p, T("create_process()", "dlg.title"), JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        int c = (Integer) cpu.getValue(), i = (Integer) io.getValue();
        int[] segs = (i > 0 && c >= 2) ? new int[]{(c + 1) / 2, i, c - (c + 1) / 2} : new int[]{c};
        String nm = name.getText().trim().isEmpty() ? "Guest" : name.getText().trim();
        Pcb np = scenario.process(cur.procs.size() + 1, nm, tier.getSelectedIndex() + 1, cur.time, -1, (Integer) thr.getValue(), segs);
        truncate();
        workload.add(np); cur.procs.add(np.copy()); hist.set(cursor, cur.copy());
        timer.stop(); refresh();
        status("Added " + nm + " - it will be admitted (create_process) on the next step.");
    }

    void showCompare() {
        List<String[]> rows = Kernel.compare(scenario, workload, rr.quantum);
        String[] cols = storyView ? scenario.labels("cmp.cols")
            : new String[]{"Scheduler", "Avg waiting", "Avg turnaround", "Avg response", "Ctx switches", "CPU util", "Total time"};
        JTable t = styledTable(new DefaultTableModel(rows.toArray(new String[0][]), cols) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        });
        t.setPreferredScrollableViewportSize(new Dimension(640, 70));
        JPanel p = new JPanel(new BorderLayout(0, 8));
        JLabel hint = new JLabel("Same workload (" + scenario.presetNames()[presetIdx] + "), Round Robin quantum " + rr.quantum);
        hint.setFont(F(Font.ITALIC, 12));
        p.add(hint, BorderLayout.NORTH); p.add(new JScrollPane(t), BorderLayout.CENTER);
        JOptionPane.showMessageDialog(root, p, T("Compare FCFS vs Round Robin", "cmp.title"), JOptionPane.PLAIN_MESSAGE);
    }

    void onGanttClick(int idx) {
        int pid = cur.gantt.get(idx);
        tabs.setSelectedIndex(3);
        if (pid == -1) {
            selDec = null; decList.clearSelection();
            whyHead.setText(storyView ? String.format(scenario.label("why.idle.head"), idx) : "t=" + idx + "  CPU idle");
            whyText.setText(T("The ready queue was empty, so the CPU had nothing to run (idle).", "why.idle.text"));
            return;
        }
        Decision found = null;
        for (Decision d : cur.decisions) if (d.t <= idx && d.pid == pid) found = d;
        selDec = found; selectedPid = pid; showWhy(); refresh();
    }

    void showWhy() {
        if (whyText == null) return;
        if (selDec == null) {
            whyHead.setText(T("Why was it scheduled?", "why.title"));
            whyText.setText(T("Click a block in the Gantt chart, a dispatch line in the kernel log, or a decision in the list to see a plain-language reason.", "why.hint"));
            return;
        }
        Pcb p = cur.get(selDec.pid);
        whyHead.setText(storyView ? String.format(scenario.label("why.head"), selDec.t, p.guest, selDec.algo)
                                  : "t=" + selDec.t + "  P" + selDec.pid + " dispatched  [" + selDec.algo + "]");
        whyText.setText(storyView ? selDec.story : selDec.os);
    }

    // refresh
    void refresh() {
        updating = true;
        if (selDec != null && selDec.t >= cur.time) { selDec = null; decList.clearSelection(); showWhy(); }   // rewound past it
        slider.setMaximum(Math.max(0, hist.size() - 1)); slider.setValue(cursor);
        slider.setMajorTickSpacing(Math.max(1, hist.size() / 10));
        tmLabel.setText(storyView ? String.format(scenario.label("tm.pos"), cursor, hist.size() - 1) : "t = " + cursor + " / " + (hist.size() - 1));

        pcbModel.fireTableDataChanged(); thrModel.fireTableDataChanged(); statModel.fireTableDataChanged();
        if (selectedPid >= 1 && selectedPid <= cur.procs.size()) pcbTable.setRowSelectionInterval(selectedPid - 1, selectedPid - 1);
        updateThreads();

        double[] s = Kernel.stats(cur);
        String fmt = storyView ? scenario.label("stats.format")
            : "Avg waiting %.2f   |   Avg turnaround %.2f   |   Avg response %.2f   |   Context switches %d   |   CPU util %.0f%%   |   Finished %d/%d   |   %s";
        statsLabel.setText(String.format(fmt, s[0], s[1], s[2], cur.ctx, s[3], (int) s[4], cur.procs.size(),
                                         scheduler.name() + (scheduler == rr ? " (q=" + rr.quantum + ")" : "")));

        decModel.clear(); for (Decision d : cur.decisions) decModel.addElement(d);
        if (selDec != null) decList.setSelectedValue(selDec, true);
        logModel.clear(); for (LogEntry e : cur.log) logModel.addElement(e);
        if (logModel.size() > 0) logList.ensureIndexIsVisible(logModel.size() - 1);

        if (cur.kernelMode) {
            chip.setText(storyView ? String.format(scenario.label("chip.kernel"), cur.lastCall) : "KERNEL MODE  -  " + cur.lastCall + "()");
            chip.setBackground(GOLD); chip.setForeground(DEEP);
        } else {
            chip.setText(T("USER MODE", "chip.user"));
            chip.setBackground(GREEN); chip.setForeground(Color.WHITE);
        }
        gantt.revalidate(); gantt.repaint(); board.revalidate(); board.repaint();
        int x = GanttPanel.PAD + cur.time * GanttPanel.CELL;
        gantt.scrollRectToVisible(new Rectangle(Math.max(0, x - 200), 0, 400, 10));
        updating = false;
    }

    void updateThreads() {
        if (selectedPid < 1 || selectedPid > cur.procs.size()) return;
        Pcb p = cur.get(selectedPid);
        String sh, pr;
        if (storyView) {
            sh = String.format(scenario.label("shared.text"), p.pid, p.guest, p.room, p.roomType, scenario.tierName(p.priority));
            pr = scenario.label("private.text");
        } else {
            sh = "<b>Shared by all threads of P" + p.pid + ":</b> PID, address space/code, heap + globals, open files (" + p.room + "), priority " + p.priority + ", PCB registers PC=" + p.regs[0] + " ACC=" + p.regs[1] + ".";
            pr = "<b>Private to each thread:</b> TID, program counter, stack pointer, own registers, thread state.";
        }
        sharedLabel.setText("<html><body style='width:430px'>" + sh + "<br>" + pr + "</body></html>");
        thrModel.fireTableDataChanged();
    }

    //  table models
    class PcbModel extends AbstractTableModel {
        final String[] os = {"PID", "Name", "State", "Prio", "Arrival", "Burst", "Remain", "PC", "ACC", "SP", "FLAGS", "Parent"};
        public int getRowCount() { return cur == null ? 0 : cur.procs.size(); }
        public int getColumnCount() { return 12; }
        @Override public String getColumnName(int c) { return storyView ? scenario.labels("pcb.cols")[c] : os[c]; }
        public Object getValueAt(int r, int c) {
            Pcb p = cur.procs.get(r);
            switch (c) {
                case 0: return id(p);
                case 1: return p.guest;
                case 2: return p.waitChildren ? T("WAIT(child)", "group.wait") : stateName(p.state);
                case 3: return storyView ? scenario.tierName(p.priority) : "" + p.priority;
                case 4: return p.arrival;
                case 5: return p.burst;
                case 6: return p.remaining;
                case 7: return p.regs[0];
                case 8: return p.regs[1];
                case 9: return p.regs[2];
                case 10: return p.regs[3];
                default: return p.parent > 0 ? (storyView ? scenario.label("id.prefix") + p.parent : "P" + p.parent) : "-";
            }
        }
    }

    class ThrModel extends AbstractTableModel {
        final String[] os = {"TID", "Function", "State", "PC (private)", "Stack ptr (private)"};
        public int getRowCount() { return selectedPid >= 1 && selectedPid <= cur.procs.size() ? cur.get(selectedPid).threads.size() + 1 : 0; }
        public int getColumnCount() { return 5; }
        @Override public String getColumnName(int c) { return storyView ? scenario.labels("thr.cols")[c] : os[c]; }
        String tState(Pcb p, Tcb t) {
            if (p.state == ProcessState.NEW) return stateName(ProcessState.NEW);
            if (t == null) {   // main thread
                if (p.state == ProcessState.TERMINATED) return stateName(ProcessState.TERMINATED);
                if (Kernel.activeThread(p) != null) return T("BLOCKED (join)", "thr.joinwait");
                return stateName(p.state);
            }
            if (t.done) return stateName(ProcessState.TERMINATED);
            if (p.state == ProcessState.RUNNING) return t == Kernel.activeThread(p) ? stateName(ProcessState.RUNNING) : stateName(ProcessState.READY);
            if (p.state == ProcessState.WAITING) return stateName(ProcessState.WAITING);
            return stateName(p.state);
        }
        public Object getValueAt(int r, int c) {
            Pcb p = cur.get(selectedPid);
            Tcb t = r == 0 ? null : p.threads.get(r - 1);
            switch (c) {
                case 0: return "T" + (t == null ? 0 : t.tid);
                case 1: return t == null ? T("main()", "thr.main") : t.name;
                case 2: return tState(p, t);
                case 3: return t == null ? "-" : t.pc + " / " + t.work;
                default: return String.format("0x%04X", 0x7000 - (t == null ? 0 : t.tid) * 256 - (t == null ? 0 : t.pc) * 8);
            }
        }
    }

    class StatModel extends AbstractTableModel {
        final String[] os = {"Process", "Waiting", "Turnaround", "Response", "State"};
        public int getRowCount() { return cur.procs.size(); }
        public int getColumnCount() { return 5; }
        @Override public String getColumnName(int c) { return storyView ? scenario.labels("stat.cols")[c] : os[c]; }
        public Object getValueAt(int r, int c) {
            Pcb p = cur.procs.get(r);
            boolean fin = p.state == ProcessState.TERMINATED && p.finish >= 0;
            switch (c) {
                case 0: return id(p) + " " + p.guest;
                case 1: return p.state == ProcessState.NEW ? "-" : "" + p.waited;
                case 2: return fin ? "" + (p.finish - p.arrival) : "-";
                case 3: return p.firstRun >= 0 ? "" + (p.firstRun - p.arrival) : "-";
                default: return stateName(p.state);
            }
        }
    }

    // small widgets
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
        final Color bg;
        RoundBtn(String text, Color bg, Color fg) {
            super(text); this.bg = bg;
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

    // Gantt chart
    class GanttPanel extends JPanel {
        static final int CELL = 36, PAD = 14, TOP = 26, H = 46;
        int selT = -1;

        GanttPanel() {
            setBackground(Color.WHITE);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) {
                    int idx = (e.getX() - PAD) / CELL;
                    if (e.getX() >= PAD && idx >= 0 && idx < cur.gantt.size()) { selT = idx; onGanttClick(idx); }
                }
            });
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
            g.setColor(MUTED); g.drawString("" + n, PAD + n * CELL - 2, TOP + H + 14);
            for (int sw : cur.switches) {                         // context-switch markers
                int x = PAD + sw * CELL;
                g.setColor(new Color(0xD01F2E));
                g.fillPolygon(new int[]{x - 6, x + 6, x}, new int[]{TOP - 12, TOP - 12, TOP - 1}, 3);
                g.drawLine(x, TOP, x, TOP + H);
            }
            if (selT >= 0 && selT < n) {                          // selected block
                g.setColor(DEEP); g.setStroke(new BasicStroke(2.5f));
                g.drawRect(PAD + selT * CELL, TOP, CELL, H); g.setStroke(new BasicStroke(1f));
            }
            g.setColor(GOLD); g.setStroke(new BasicStroke(2f));    // "now" cursor
            int cx = PAD + cur.time * CELL; g.drawLine(cx, TOP - 14, cx, TOP + H + 4);
            g.setStroke(new BasicStroke(1f));
        }
    }

    // 5-state board
    class BoardPanel extends JPanel implements Scrollable {
        final ProcessState[] cols = {ProcessState.NEW, ProcessState.READY, ProcessState.RUNNING, ProcessState.WAITING, ProcessState.TERMINATED};

        BoardPanel() {
            setBackground(Color.WHITE);
            addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) {
                    int cw = Math.max(1, getWidth() / 5), col = Math.min(4, e.getX() / cw), idx = (e.getY() - 32) / 42;
                    List<Pcb> l = column(cols[col]);
                    if (e.getY() >= 32 && idx >= 0 && idx < l.size()) { selectedPid = l.get(idx).pid; refresh(); }
                }
            });
        }

        List<Pcb> column(ProcessState s) {
            List<Pcb> l = new ArrayList<>();
            if (s == ProcessState.READY) { for (int id : cur.ready) l.add(cur.get(id)); }
            else for (Pcb p : cur.procs) if (p.state == s) l.add(p);
            return l;
        }

        @Override public Dimension getPreferredSize() {
            int mx = 3;
            for (ProcessState s : cols) mx = Math.max(mx, column(s).size());
            return new Dimension(600, 40 + mx * 42);
        }
        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 21; }
        public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return 84; }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() { return getParent() instanceof JViewport && getParent().getHeight() > getPreferredSize().height; }

        @Override protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            Graphics2D g = (Graphics2D) g0;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int cw = Math.max(1, getWidth() / 5);
            String[] os = {"NEW", "READY QUEUE", "RUNNING (CPU)", "WAITING (I/O)", "TERMINATED"};
            String[] st = scenario.labels("board.cols");
            for (int c = 0; c < 5; c++) {
                int x = c * cw;
                g.setColor(tint(cols[c])); g.fillRoundRect(x + 3, 2, cw - 6, getHeight() - 6, 12, 12);
                g.setColor(c == 2 ? GREEN : CRIMSON); g.fillRoundRect(x + 3, 2, cw - 6, 24, 12, 12); g.fillRect(x + 3, 14, cw - 6, 12);
                g.setColor(Color.WHITE); g.setFont(F(Font.BOLD, 11));
                String h = storyView ? st[c] : os[c];
                FontMetrics fm = g.getFontMetrics();
                while (fm.stringWidth(h) > cw - 12 && h.length() > 3) h = h.substring(0, h.length() - 2);
                g.drawString(h, x + (cw - fm.stringWidth(h)) / 2, 19);
                List<Pcb> l = column(cols[c]);
                for (int i = 0; i < l.size(); i++) {
                    Pcb p = l.get(i);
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
                    if (p.waitChildren) t2 = T("wait(children)", "board.groupwait");
                    else if (c == 3) t2 = storyView ? String.format(scenario.label("board.away"), p.segLeft) : "I/O " + p.segLeft + " left";
                    else if (c == 4) t2 = storyView ? String.format(scenario.label("board.stay"), p.finish - p.arrival) : "TAT " + (p.finish - p.arrival);
                    else if (c == 0) t2 = storyView ? String.format(scenario.label("board.arrives"), p.arrival) : "arrives t=" + p.arrival;
                    else t2 = storyView ? String.format(scenario.label("board.left"), scenario.tierName(p.priority), p.remaining) : "rem " + p.remaining;
                    while (g.getFontMetrics().stringWidth(t2) > cw - 34 && t2.length() > 3) t2 = t2.substring(0, t2.length() - 2);
                    g.drawString(t2, x + 20, y + 29);
                }
            }
        }
    }
}

