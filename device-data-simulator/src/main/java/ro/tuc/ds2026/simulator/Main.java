package ro.tuc.ds2026.simulator;

import java.awt.GraphicsEnvironment;
import java.time.LocalTime;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

public class Main {

    public static void main(String[] args) throws Exception {
        SimulatorConfig config;
        try {
            config = SimulatorConfig.load(args);
        } catch (IllegalArgumentException ex) {
            System.err.println(ex.getMessage());
            System.err.println("Settings: --host --port --user --password --vhost --queue --devices --interval-minutes"
                    + " --speed --start --seed --stop-at-now --headless --config");
            System.exit(2);
            return;
        }

        if (config.headless || GraphicsEnvironment.isHeadless()) {
            runConsole(config);
        } else {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
            }
            SimulatorConfig initial = config;
            SwingUtilities.invokeLater(() -> new SimulatorFrame(initial).setVisible(true));
        }
    }

    private static void runConsole(SimulatorConfig config) throws Exception {
        SimulationRunner runner = new SimulationRunner(config,
                line -> System.out.println(LocalTime.now().withNano(0) + "  " + line));
        Runtime.getRuntime().addShutdownHook(new Thread(runner::stop));
        try {
            runner.start();
        } catch (IllegalArgumentException ex) {
            System.err.println(ex.getMessage());
            System.exit(2);
        } catch (Exception ex) {
            System.err.println("Could not connect to the broker at " + config.host + ":" + config.port + " - " + ex.getMessage());
            System.exit(1);
        }
        runner.awaitStop();
    }
}
