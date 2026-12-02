import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.TitledBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class AeroSim2D extends JFrame {

    private static final double DRAG_C = 0.01; // Coeficiente cuadrático (1/2 * rho * Cd * A / m)
    private static final Color[] TRAIL_COLORS = {
        new Color(56, 189, 248),
        new Color(244, 114, 182),
        new Color(167, 139, 250),
        new Color(52, 211, 153),
        new Color(251, 191, 36)
    };

    // Controles
    private final JSlider sldV0 = new JSlider(5, 60, 20);
    private final JSlider sldAngle = new JSlider(0, 89, 45);
    private final JSlider sldY0 = new JSlider(0, 25, 0);
    private final JSlider sldTarget = new JSlider(10, 150, 35);

    private final JLabel lblV0 = new JLabel("20 m/s");
    private final JLabel lblAngle = new JLabel("45°");
    private final JLabel lblY0 = new JLabel("0 m");
    private final JLabel lblTarget = new JLabel("35 m");

    private final JComboBox<GravityOption> cmbGravity = new JComboBox<>(new GravityOption[]{
        new GravityOption("Tierra (9.81 m/s²)", 9.81),
        new GravityOption("Luna (1.62 m/s²)", 1.62),
        new GravityOption("Marte (3.72 m/s²)", 3.72),
        new GravityOption("Júpiter (24.79 m/s²)", 24.79)
    });

    private final JCheckBox chkAirDrag = new JCheckBox("Resistencia del aire (c = 0.01 m⁻¹)");
    private final JCheckBox chkShowVector = new JCheckBox("Mostrar vector velocidad", true);
    private final JCheckBox chkTargetMode = new JCheckBox("Modo Diana (objetivo en el suelo)");

    private final JButton btnLaunch = new JButton("Lanzar Proyectil");
    private final JButton btnPause = new JButton("Pausar");
    private final JButton btnClear = new JButton("Limpiar");

    // Telemetría y estado
    private final JLabel mTime = new JLabel("0.00 s");
    private final JLabel mX = new JLabel("0.00 m");
    private final JLabel mY = new JLabel("0.00 m");
    private final JLabel mV = new JLabel("0.00 m/s");
    private final JLabel mHmax = new JLabel("0.00 m");
    private final JLabel mRange = new JLabel("0.00 m");
    private final JLabel statusLabel = new JLabel("Ajusta los parámetros y pulsa Lanzar Proyectil.");

    // Tabla historial
    private final DefaultTableModel tableModel = new DefaultTableModel(
        new String[]{"#", "v0 (m/s)", "Ángulo", "y0 (m)", "g (m/s²)", "Aire", "t vuelo (s)", "H máx (m)", "Alcance (m)"}, 0
    ) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };

    // Estado de simulación
    private final SimCanvas canvas = new SimCanvas();
    private final List<Trail> trails = new ArrayList<>();
    private Shot activeShot = null;
    private boolean paused = false;
    private long lastNanoTime = 0;
    private double viewMaxX = 50;
    private double viewMaxY = 25;
    private int launchCount = 0;

    private final Timer timer = new Timer(16, e -> tick());

    public AeroSim2D() {
        super("AeroSim 2D — Simulador de Movimiento Parabólico (Java)");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout(12, 12));
        ((JComponent) getContentPane()).setBorder(new EmptyBorder(12, 12, 12, 12));

        // Panel central: Canvas + Telemetría + Historial
        JPanel leftPanel = new JPanel(new BorderLayout(10, 10));
        leftPanel.add(canvas, BorderLayout.CENTER);

        JPanel telemetryAndStatus = new JPanel(new BorderLayout(8, 8));
        telemetryAndStatus.add(buildTelemetryPanel(), BorderLayout.CENTER);
        statusLabel.setBorder(new EmptyBorder(6, 8, 6, 8));
        statusLabel.setOpaque(true);
        statusLabel.setBackground(new Color(226, 232, 240));
        telemetryAndStatus.add(statusLabel, BorderLayout.SOUTH);

        JPanel bottomPanel = new JPanel(new BorderLayout(8, 8));
        bottomPanel.add(telemetryAndStatus, BorderLayout.NORTH);

        JTable table = new JTable(tableModel);
        table.setRowHeight(22);
        JScrollPane scrollTable = new JScrollPane(table);
        scrollTable.setPreferredSize(new Dimension(780, 130));
        scrollTable.setBorder(new TitledBorder("Historial de Pruebas (Testeo y Comparativa)"));
        bottomPanel.add(scrollTable, BorderLayout.CENTER);

        leftPanel.add(bottomPanel, BorderLayout.SOUTH);

        // Panel derecho: Controles
        JPanel controlPanel = buildControlPanel();

        add(leftPanel, BorderLayout.CENTER);
        add(controlPanel, BorderLayout.EAST);

        wireEvents();
        updateLabelsAndPreview();

        pack();
        setMinimumSize(new Dimension(1050, 720));
        setLocationRelativeTo(null);
    }

    private JPanel buildTelemetryPanel() {
        JPanel panel = new JPanel(new GridLayout(1, 6, 8, 8));
        panel.add(makeMetricBox("Tiempo (t)", mTime));
        panel.add(makeMetricBox("Posición X", mX));
        panel.add(makeMetricBox("Altura Y", mY));
        panel.add(makeMetricBox("Velocidad |v|", mV));
        panel.add(makeMetricBox("H máx (Teórica)", mHmax));
        panel.add(makeMetricBox("Alcance (Teórico)", mRange));
        return panel;
    }

    private JPanel makeMetricBox(String title, JLabel valueLabel) {
        JPanel box = new JPanel(new BorderLayout());
        box.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(203, 213, 225)),
            new EmptyBorder(6, 8, 6, 8)
        ));
        JLabel lblTitle = new JLabel(title);
        lblTitle.setFont(new Font("SansSerif", Font.PLAIN, 11));
        lblTitle.setForeground(new Color(100, 116, 139));
        valueLabel.setFont(new Font("SansSerif", Font.BOLD, 14));
        valueLabel.setForeground(new Color(2, 132, 199));
        box.add(lblTitle, BorderLayout.NORTH);
        box.add(valueLabel, BorderLayout.CENTER);
        return box;
    }

    private JPanel buildControlPanel() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setPreferredSize(new Dimension(290, 0));
        panel.setBorder(new TitledBorder("Parámetros de Lanzamiento"));

        panel.add(makeSliderBlock("Velocidad inicial (v₀)", sldV0, lblV0));
        panel.add(Box.createVerticalStrut(10));
        panel.add(makeSliderBlock("Ángulo (θ)", sldAngle, lblAngle));
        panel.add(Box.createVerticalStrut(10));
        panel.add(makeSliderBlock("Altura inicial (y₀)", sldY0, lblY0));
        panel.add(Box.createVerticalStrut(12));

        JLabel lblG = new JLabel("Entorno / Gravedad (g):");
        lblG.setAlignmentX(Component.LEFT_ALIGNMENT);
        cmbGravity.setAlignmentX(Component.LEFT_ALIGNMENT);
        cmbGravity.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        panel.add(lblG);
        panel.add(Box.createVerticalStrut(4));
        panel.add(cmbGravity);
        panel.add(Box.createVerticalStrut(14));

        chkAirDrag.setAlignmentX(Component.LEFT_ALIGNMENT);
        chkShowVector.setAlignmentX(Component.LEFT_ALIGNMENT);
        chkTargetMode.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(chkAirDrag);
        panel.add(chkShowVector);
        panel.add(chkTargetMode);
        panel.add(Box.createVerticalStrut(8));

        JPanel targetBlock = makeSliderBlock("Distancia de diana (m)", sldTarget, lblTarget);
        targetBlock.setName("targetBlock");
        panel.add(targetBlock);
        panel.add(Box.createVerticalStrut(16));

        JPanel btnPanel = new JPanel(new GridLayout(2, 2, 8, 8));
        btnPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 80));
        btnLaunch.setFont(new Font("SansSerif", Font.BOLD, 13));
        btnPanel.add(btnLaunch);
        btnPanel.add(btnPause);
        btnPanel.add(btnClear);

        panel.add(btnPanel);
        panel.add(Box.createVerticalGlue());
        return panel;
    }

    private JPanel makeSliderBlock(String title, JSlider slider, JLabel valueLbl) {
        JPanel block = new JPanel(new BorderLayout(4, 2));
        block.setAlignmentX(Component.LEFT_ALIGNMENT);
        block.setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));

        JPanel top = new JPanel(new BorderLayout());
        top.add(new JLabel(title), BorderLayout.WEST);
        valueLbl.setFont(new Font("SansSerif", Font.BOLD, 12));
        top.add(valueLbl, BorderLayout.EAST);

        block.add(top, BorderLayout.NORTH);
        block.add(slider, BorderLayout.CENTER);
        return block;
    }

    private void wireEvents() {
        sldV0.addChangeListener(e -> updateLabelsAndPreview());
        sldAngle.addChangeListener(e -> updateLabelsAndPreview());
        sldY0.addChangeListener(e -> updateLabelsAndPreview());
        sldTarget.addChangeListener(e -> updateLabelsAndPreview());
        cmbGravity.addActionListener(e -> updateLabelsAndPreview());
        chkTargetMode.addActionListener(e -> updateLabelsAndPreview());
        chkShowVector.addActionListener(e -> canvas.repaint());

        btnLaunch.addActionListener(e -> launch());
        btnPause.addActionListener(e -> {
            if (activeShot == null) return;
            paused = !paused;
            btnPause.setText(paused ? "Reanudar" : "Pausar");
            if (!paused) lastNanoTime = System.nanoTime();
        });
        btnClear.addActionListener(e -> {
            timer.stop();
            activeShot = null;
            paused = false;
            btnPause.setText("Pausar");
            trails.clear();
            launchCount = 0;
            tableModel.setRowCount(0);
            statusLabel.setText("Historial limpio. Ajusta los parámetros y pulsa Lanzar Proyectil.");
            updateLabelsAndPreview();
        });
    }

    private Params getParams() {
        double v0 = sldV0.getValue();
        double angleDeg = sldAngle.getValue();
        double y0 = sldY0.getValue();
        double g = ((GravityOption) cmbGravity.getSelectedItem()).g;
        return new Params(
            v0, angleDeg, Math.toRadians(angleDeg), y0, g,
            chkAirDrag.isSelected(), chkTargetMode.isSelected(), sldTarget.getValue()
        );
    }

    private IdealResult calcIdeal(Params p) {
        double vx0 = p.v0 * Math.cos(p.rad);
        double vy0 = p.v0 * Math.sin(p.rad);
        double tFlight = (vy0 + Math.sqrt(vy0 * vy0 + 2.0 * p.g * p.y0)) / p.g;
        double range = vx0 * tFlight;
        double hMax = vy0 > 0 ? p.y0 + (vy0 * vy0) / (2.0 * p.g) : p.y0;
        return new IdealResult(vx0, vy0, tFlight, range, hMax);
    }

    private void updateLabelsAndPreview() {
        Params p = getParams();
        IdealResult ideal = calcIdeal(p);

        lblV0.setText(String.format(Locale.US, "%.0f m/s", p.v0));
        lblAngle.setText(String.format(Locale.US, "%.0f°", p.angleDeg));
        lblY0.setText(String.format(Locale.US, "%.0f m", p.y0));
        lblTarget.setText(String.format(Locale.US, "%.0f m", p.targetX));
        sldTarget.setEnabled(p.targetOn);

        mHmax.setText(String.format(Locale.US, "%.2f m", ideal.hMax));
        mRange.setText(String.format(Locale.US, "%.2f m", ideal.range));

        if (activeShot == null) {
            viewMaxX = Math.max(50, Math.max(ideal.range * 1.15, p.targetOn ? p.targetX + 12 : 0));
            viewMaxY = Math.max(24, Math.max(ideal.hMax * 1.25, p.y0 + 10));
            canvas.repaint();
        }
    }

    private void launch() {
        timer.stop();
        Params p = getParams();
        IdealResult ideal = calcIdeal(p);

        paused = false;
        btnPause.setText("Pausar");

        viewMaxX = Math.max(viewMaxX, Math.max(ideal.range * 1.15, p.targetOn ? p.targetX + 12 : 0));
        viewMaxY = Math.max(viewMaxY, Math.max(ideal.hMax * 1.25, p.y0 + 10));

        Color color = TRAIL_COLORS[launchCount % TRAIL_COLORS.length];
        activeShot = new Shot(p, ideal, color);

        if (p.y0 == 0 && p.angleDeg == 0) {
            finishShot();
            return;
        }

        statusLabel.setText(p.air
            ? "Simulando lanzamiento CON resistencia del aire..."
            : "Simulando lanzamiento IDEAL (sin resistencia del aire)...");
        lastNanoTime = System.nanoTime();
        timer.start();
    }

    private void tick() {
        if (activeShot == null || activeShot.finished || paused) return;

        long now = System.nanoTime();
        double dt = Math.min((now - lastNanoTime) / 1_000_000_000.0, 0.05);
        lastNanoTime = now;

        stepPhysics(dt);
        if (activeShot != null) updateTelemetry(activeShot);
        canvas.repaint();
    }

    private void stepPhysics(double dt) {
        Shot s = activeShot;
        Params p = s.params;

        if (!p.air) {
            // Solución cinemática exacta (0% de error frente a PhET y cálculo manual)
            s.t += dt;
            if (s.t >= s.ideal.tFlight) {
                s.t = s.ideal.tFlight;
                s.x = s.ideal.range;
                s.y = 0;
                s.vx = s.ideal.vx0;
                s.vy = s.ideal.vy0 - p.g * s.t;
                s.points.add(new Point2D.Double(s.x, s.y));
                finishShot();
                return;
            }
            s.x = s.ideal.vx0 * s.t;
            s.y = p.y0 + s.ideal.vy0 * s.t - 0.5 * p.g * s.t * s.t;
            s.vy = s.ideal.vy0 - p.g * s.t;
            if (s.y > s.maxYReached) s.maxYReached = s.y;
            s.points.add(new Point2D.Double(s.x, s.y));
        } else {
            // Integración numérica con subpasos y rozamiento cuadrático
            int subSteps = 10;
            double h = dt / subSteps;
            for (int i = 0; i < subSteps; i++) {
                double prevX = s.x, prevY = s.y, prevT = s.t;
                double speed = Math.hypot(s.vx, s.vy);
                double ax = -DRAG_C * speed * s.vx;
                double ay = -p.g - DRAG_C * speed * s.vy;

                s.vx += ax * h;
                s.vy += ay * h;
                s.x += s.vx * h;
                s.y += s.vy * h;
                s.t += h;

                if (s.y > s.maxYReached) s.maxYReached = s.y;

                if (s.y <= 0) {
                    double denom = prevY - s.y;
                    double frac = denom != 0 ? prevY / denom : 1.0;
                    s.x = prevX + (s.x - prevX) * frac;
                    s.t = prevT + h * frac;
                    s.y = 0;
                    s.points.add(new Point2D.Double(s.x, 0));
                    finishShot();
                    return;
                }
            }
            s.points.add(new Point2D.Double(s.x, s.y));
        }
    }

    private void finishShot() {
        timer.stop();
        Shot s = activeShot;
        s.finished = true;
        launchCount++;
        trails.add(new Trail(s.points, s.color));

        updateTelemetry(s);

        String msg = String.format(Locale.US,
            "Lanzamiento #%d completado: Alcance = %.2f m | H máx = %.2f m | t = %.2f s",
            launchCount, s.x, s.maxYReached, s.t);

        if (s.params.targetOn) {
            double diff = Math.abs(s.x - s.params.targetX);
            if (diff <= 1.5) {
                msg += String.format(Locale.US, "  --> ¡IMPACTO EN LA DIANA! (error %.2f m)", diff);
            } else {
                msg += String.format(Locale.US, "  --> Fallaste la diana por %.2f m", diff);
            }
        }
        statusLabel.setText(msg);

        tableModel.insertRow(0, new Object[]{
            launchCount,
            String.format(Locale.US, "%.0f", s.params.v0),
            String.format(Locale.US, "%.0f°", s.params.angleDeg),
            String.format(Locale.US, "%.0f", s.params.y0),
            String.format(Locale.US, "%.2f", s.params.g),
            s.params.air ? "Sí" : "No",
            String.format(Locale.US, "%.2f", s.t),
            String.format(Locale.US, "%.2f", s.maxYReached),
            String.format(Locale.US, "%.2f", s.x)
        });

        activeShot = null;
        canvas.repaint();
    }

    private void updateTelemetry(Shot s) {
        mTime.setText(String.format(Locale.US, "%.2f s", s.t));
        mX.setText(String.format(Locale.US, "%.2f m", s.x));
        mY.setText(String.format(Locale.US, "%.2f m", Math.max(0, s.y)));
        mV.setText(String.format(Locale.US, "%.2f m/s", Math.hypot(s.vx, s.vy)));
    }

    // Lienzo de dibujo con Graphics2D
    private class SimCanvas extends JPanel {
        SimCanvas() {
            setPreferredSize(new Dimension(820, 420));
            setBackground(new Color(11, 17, 32));
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int W = getWidth();
            int H = getHeight();
            int padL = 52, padR = 25, padT = 25, padB = 42;
            double drawW = Math.max(100, W - padL - padR);
            double drawH = Math.max(100, H - padT - padB);

            // Escala uniforme (mantiene la proporción real de ángulos)
            double scale = Math.min(drawW / viewMaxX, drawH / viewMaxY);

            double rawStep = Math.max(viewMaxX, viewMaxY) / 10.0;
            int step = rawStep <= 5 ? 5 : rawStep <= 10 ? 10 : rawStep <= 25 ? 25 : 50;

            // Cuadrícula
            g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
            for (int mx = 0; mx * scale <= drawW; mx += step) {
                double px = padL + mx * scale;
                g2.setColor(new Color(30, 41, 59));
                g2.draw(new Line2D.Double(px, padT, px, H - padB));
                g2.setColor(new Color(148, 163, 184));
                g2.drawString(mx + "m", (float) px - 8, H - padB + 16);
            }
            for (int my = 0; my * scale <= drawH; my += step) {
                double py = H - padB - my * scale;
                g2.setColor(new Color(30, 41, 59));
                g2.draw(new Line2D.Double(padL, py, W - padR, py));
                g2.setColor(new Color(148, 163, 184));
                g2.drawString(my + "m", 10, (float) py + 4);
            }

            // Suelo
            double groundY = H - padB;
            g2.setColor(new Color(100, 116, 139));
            g2.setStroke(new BasicStroke(2f));
            g2.draw(new Line2D.Double(padL, groundY, W - padR, groundY));

            Params p = getParams();

            // Diana
            if (p.targetOn) {
                double tx = padL + p.targetX * scale;
                double halfW = Math.max(6, 1.5 * scale);
                g2.setColor(new Color(239, 68, 68));
                g2.fillRect((int) (tx - halfW), (int) groundY - 6, (int) (halfW * 2), 6);
                g2.setColor(new Color(252, 165, 165));
                g2.drawString("Diana " + (int) p.targetX + "m", (float) tx - 22, (float) groundY - 12);
            }

            // Estelas guardadas
            g2.setStroke(new BasicStroke(2f));
            for (Trail tr : trails) {
                g2.setColor(new Color(tr.color.getRed(), tr.color.getGreen(), tr.color.getBlue(), 150));
                drawPath(g2, tr.points, padL, H - padB, scale);
            }

            // Cañón en (0, y0)
            double cx = padL;
            double cy = H - padB - p.y0 * scale;
            Graphics2D gCannon = (Graphics2D) g2.create();
            gCannon.translate(cx, cy);
            gCannon.rotate(-p.rad);
            gCannon.setColor(new Color(148, 163, 184));
            gCannon.fillRect(0, -5, 24, 10);
            gCannon.dispose();

            g2.setColor(new Color(226, 232, 240));
            g2.fill(new Ellipse2D.Double(cx - 7, cy - 7, 14, 14));

            // Disparo activo
            if (activeShot != null) {
                g2.setColor(activeShot.color);
                g2.setStroke(new BasicStroke(2.5f));
                drawPath(g2, activeShot.points, padL, H - padB, scale);

                double bx = padL + activeShot.x * scale;
                double by = H - padB - activeShot.y * scale;
                g2.setColor(Color.WHITE);
                g2.fill(new Ellipse2D.Double(bx - 6, by - 6, 12, 12));

                if (chkShowVector.isSelected()) {
                    double vScale = 1.4;
                    g2.setColor(new Color(34, 197, 94));
                    g2.setStroke(new BasicStroke(2f));
                    g2.draw(new Line2D.Double(bx, by, bx + activeShot.vx * vScale, by - activeShot.vy * vScale));
                }
            }
        }

        private void drawPath(Graphics2D g2, List<Point2D.Double> pts, int padL, int baseY, double scale) {
            if (pts.size() < 2) return;
            Path2D.Double path = new Path2D.Double();
            Point2D.Double p0 = pts.get(0);
            path.moveTo(padL + p0.x * scale, baseY - p0.y * scale);
            for (int i = 1; i < pts.size(); i++) {
                Point2D.Double pt = pts.get(i);
                path.lineTo(padL + pt.x * scale, baseY - pt.y * scale);
            }
            g2.draw(path);
        }
    }

    // Clases auxiliares de datos
    private static class GravityOption {
        final String label;
        final double g;
        GravityOption(String label, double g) { this.label = label; this.g = g; }
        @Override public String toString() { return label; }
    }

    private static class Params {
        final double v0, angleDeg, rad, y0, g, targetX;
        final boolean air, targetOn;
        Params(double v0, double angleDeg, double rad, double y0, double g, boolean air, boolean targetOn, double targetX) {
            this.v0 = v0; this.angleDeg = angleDeg; this.rad = rad; this.y0 = y0;
            this.g = g; this.air = air; this.targetOn = targetOn; this.targetX = targetX;
        }
    }

    private static class IdealResult {
        final double vx0, vy0, tFlight, range, hMax;
        IdealResult(double vx0, double vy0, double tFlight, double range, double hMax) {
            this.vx0 = vx0; this.vy0 = vy0; this.tFlight = tFlight; this.range = range; this.hMax = hMax;
        }
    }

    private static class Trail {
        final List<Point2D.Double> points;
        final Color color;
        Trail(List<Point2D.Double> points, Color color) { this.points = points; this.color = color; }
    }

    private static class Shot {
        final Params params;
        final IdealResult ideal;
        final Color color;
        final List<Point2D.Double> points = new ArrayList<>();
        double t = 0, x = 0, y, vx, vy, maxYReached;
        boolean finished = false;

        Shot(Params params, IdealResult ideal, Color color) {
            this.params = params;
            this.ideal = ideal;
            this.color = color;
            this.y = params.y0;
            this.vx = ideal.vx0;
            this.vy = ideal.vy0;
            this.maxYReached = params.y0;
            this.points.add(new Point2D.Double(0, params.y0));
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new AeroSim2D().setVisible(true));
    }
}