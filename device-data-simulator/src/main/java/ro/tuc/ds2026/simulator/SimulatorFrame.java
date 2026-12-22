package ro.tuc.ds2026.simulator;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.time.LocalTime;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;

public class SimulatorFrame extends JFrame {
    private static final int MAX_LOG_CHARS = 200_000;

    private final JTextField host = new JTextField(16);
    private final JTextField port = new JTextField(6);
    private final JTextField user = new JTextField(10);
    private final JPasswordField password = new JPasswordField(10);
    private final JTextField queue = new JTextField(16);
    private final JTextArea hosts = new JTextArea(4, 36);
    private final JSpinner interval = new JSpinner(new SpinnerNumberModel(10, 1, 1440, 1));
    private final JSpinner speed = new JSpinner(new SpinnerNumberModel(1.0, 0.1, 100000.0, 1.0));
    private final JTextField start = new JTextField(20);
    private final JButton startButton = new JButton("Start");
    private final JButton stopButton = new JButton("Stop");
    private final JTextArea logArea = new JTextArea(16, 70);

    private final SimulatorConfig base;
    private SimulationRunner runner;

    public SimulatorFrame(SimulatorConfig initial) {
        super("NEXUS Infrastructure & Security Simulator");
        this.base = initial;
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                stopSimulation();
                dispose();
                System.exit(0);
            }
        });

        host.setText(initial.host);
        port.setText(String.valueOf(initial.port));
        user.setText(initial.username);
        password.setText(initial.password);
        queue.setText(initial.queue);
        hosts.setText(String.join("\n", initial.hostIds));
        interval.setValue(initial.intervalMinutes);
        speed.setValue(initial.speed);
        start.setText(initial.start == null ? "" : initial.start.toString());
        start.setToolTipText("Empty = now. Example: 2026-11-09T00:00:00Z generates history for that day");
        speed.setToolTipText("1 = real time (one reading every 10 minutes). 600 = one reading per second");
        stopButton.setEnabled(false);
        logArea.setEditable(false);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 8, 8, 8));
        int row = 0;
        addRow(form, row++, "Broker host / port", host, port);
        addRow(form, row++, "User / password", user, password);
        addRow(form, row++, "Queue", queue, null);
        addRow(form, row++, "Monitored host ids (one per line)", new JScrollPane(hosts), null);
        addRow(form, row++, "Interval (minutes) / speed", interval, speed);
        addRow(form, row++, "Start time (UTC, optional)", start, null);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        buttons.add(startButton);
        buttons.add(stopButton);
        startButton.addActionListener(e -> startSimulation());
        stopButton.addActionListener(e -> stopSimulation());

        JPanel top = new JPanel(new BorderLayout());
        top.add(form, BorderLayout.CENTER);
        top.add(buttons, BorderLayout.SOUTH);

        setLayout(new BorderLayout());
        add(top, BorderLayout.NORTH);
        add(new JScrollPane(logArea), BorderLayout.CENTER);
        setMinimumSize(new Dimension(760, 560));
        pack();
        setLocationRelativeTo(null);
    }

    private static void addRow(JPanel panel, int row, String label, java.awt.Component first, java.awt.Component second) {
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(3, 3, 3, 3);
        c.gridy = row;
        c.gridx = 0;
        c.anchor = GridBagConstraints.WEST;
        panel.add(new JLabel(label), c);
        c.gridx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        c.gridwidth = second == null ? 2 : 1;
        panel.add(first, c);
        if (second != null) {
            c.gridx = 2;
            c.gridwidth = 1;
            c.weightx = 0;
            panel.add(second, c);
        }
    }

    private void startSimulation() {
        SimulatorConfig config = new SimulatorConfig();
        try {
            config.host = host.getText().trim();
            config.port = Integer.parseInt(port.getText().trim());
            config.username = user.getText().trim();
            config.password = new String(password.getPassword());
            config.virtualHost = base.virtualHost;
            config.queue = queue.getText().trim();
            config.hostIds = SimulatorConfig.parseHostIds(hosts.getText());
            config.intervalMinutes = ((Number) interval.getValue()).intValue();
            config.speed = ((Number) speed.getValue()).doubleValue();
            config.start = start.getText().isBlank() ? null : Instant.parse(start.getText().trim());
            config.stopAtNow = base.stopAtNow;
            config.seed = base.seed;
            config.validate();
        } catch (NumberFormatException | DateTimeParseException ex) {
            JOptionPane.showMessageDialog(this, "Check the port and the start time (format 2026-11-09T00:00:00Z).",
                    "Invalid settings", JOptionPane.WARNING_MESSAGE);
            return;
        } catch (IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Invalid settings", JOptionPane.WARNING_MESSAGE);
            return;
        }

        startButton.setEnabled(false);
        SimulationRunner newRunner = new SimulationRunner(config, this::log);
        runner = newRunner;
        new Thread(() -> {
            try {
                newRunner.start();
                SwingUtilities.invokeLater(() -> stopButton.setEnabled(true));
            } catch (Exception ex) {
                log("Could not connect to the broker: " + ex.getMessage());
                SwingUtilities.invokeLater(() -> startButton.setEnabled(true));
            }
        }, "simulator-start").start();
    }

    private void stopSimulation() {
        if (runner != null) {
            runner.stop();
            runner = null;
        }
        SwingUtilities.invokeLater(() -> {
            startButton.setEnabled(true);
            stopButton.setEnabled(false);
        });
    }

    private void log(String line) {
        SwingUtilities.invokeLater(() -> {
            logArea.append(LocalTime.now().withNano(0) + "  " + line + "\n");
            if (logArea.getDocument().getLength() > MAX_LOG_CHARS) {
                try {
                    logArea.getDocument().remove(0, MAX_LOG_CHARS / 2);
                } catch (javax.swing.text.BadLocationException ignored) {
                }
            }
            logArea.setCaretPosition(logArea.getDocument().getLength());
        });
    }
}
