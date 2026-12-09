package storykernel;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import storykernel.Kernel.World;

public class Main {

    public static void main(String[] args) {
        if (args.length > 0 && args[0].equals("--selftest")) { selfTest(); return; }
        try { UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName()); } catch (Exception ignored) { }
        SwingUtilities.invokeLater(() -> new Gui(new HotelManagement()).show());
    }

    /** Runs every preset of the scenario under both schedulers without opening a window. */
    static void selfTest() {
        Scenario sc = new HotelManagement();
        String[] names = sc.presetNames();
        for (int i = 0; i < names.length; i++) {
            for (Scheduler s : new Scheduler[]{new Fcfs(), new RoundRobin(3)}) {
                World w = Kernel.newWorld(sc, sc.preset(i)); int g = 0;
                while (!w.done() && g++ < 3000) Kernel.step(w, s);
                if (!w.done()) throw new IllegalStateException("did not finish: " + names[i] + " " + s.name());
                double[] st = Kernel.stats(w);
                System.out.printf("%-20s %-12s wt=%.2f tat=%.2f rt=%.2f ctx=%d t=%d%n", names[i], s.name(), st[0], st[1], st[2], w.ctx, w.time);
            }
        }
        System.out.println("SELFTEST OK");
    }
}
