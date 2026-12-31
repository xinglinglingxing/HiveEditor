package hive;

import com.formdev.flatlaf.FlatDarkLaf;
import java.awt.*;
import java.awt.event.*;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.*;
import javax.swing.*;
import javax.swing.undo.UndoManager;

public final class Main {
    private final JFrame frame = new JFrame("HiveEditor");
    private final JTextArea code = new JTextArea(Core.template());
    private final JLabel status = new JLabel(" Pronto");
    private final JTabbedPane tabs = new JTabbedPane();
    private final Map<String, Core.Item> placed = new LinkedHashMap<>();
    private final Grid editor = new Grid(), preview = new Grid();
    private final UndoManager undo = new UndoManager();
    private String tool = "Block", type = "", saved = code.getText();
    private File file;

    private final class Grid extends JPanel {
        java.util.List<Core.Item> items = new ArrayList<>();
        int z = 32;
        static final int ROWS = 20;

        void refresh() {
            double max = 60;
            for (Core.Item i : items) max = Math.max(max, i.x + 20);
            setPreferredSize(new Dimension((int) Math.min(max * z, 2_000_000), ROWS * z));
            revalidate();
            repaint();
        }

        @Override protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            Graphics2D g = (Graphics2D) g0;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int base = (ROWS - 2) * z;
            Rectangle v = g.getClipBounds();
            g.setColor(new Color(255, 255, 255, 25));
            for (int x = v.x / z * z; x < v.x + v.width; x += z) g.drawLine(x, 0, x, getHeight());
            for (int y = 0; y <= ROWS * z; y += z) g.drawLine(v.x, y, v.x + v.width, y);
            g.setColor(new Color(0x333b55));
            g.fillRect(v.x, base + z, v.width, z);
            for (Core.Item i : items) {
                int x = (int) (i.x * z), y = base - (int) (i.y * z);
                g.setColor(new Color(Core.color(i), true));
                switch (i.kind) {
                    case "Event": g.fillRect(x, 0, 2, getHeight()); break;
                    case "Spike": g.fillPolygon(new int[] {x, x + z / 2, x + z}, new int[] {y + z, y, y + z}, 3); break;
                    case "Saw": case "Coin": case "Orb": g.fillOval(x + 3, y + 3, z - 6, z - 6); break;
                    case "Pad": g.fillRect(x, y + z * 3 / 4, z, z / 4); break;
                    case "Portal": g.fillOval(x + z / 6, y - z / 2, z * 2 / 3, z * 3 / 2); break;
                    case "Text": g.drawString(i.type, x, y + z / 2); break;
                    default: g.fillRoundRect(x + 1, y + 1, z - 2, z - 2, 6, 6);
                }
            }
        }
    }

    private JButton button(String label, Runnable action) {
        JButton b = new JButton(label);
        b.addActionListener(e -> action.run());
        return b;
    }

    private JScrollPane scroll(Grid g) {
        JScrollPane s = new JScrollPane(g);
        s.getHorizontalScrollBar().setUnitIncrement(32);
        s.getVerticalScrollBar().setUnitIncrement(32);
        return s;
    }

    private boolean discard() {
        return code.getText().equals(saved) || JOptionPane.showConfirmDialog(frame,
                "Descartar alterações não salvas?", "HiveEditor", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }

    private void load(String text, File f) {
        code.setText(text);
        saved = text;
        file = f;
        undo.discardAllEdits();
        frame.setTitle("HiveEditor" + (f == null ? "" : " - " + f.getName()));
    }

    private void open() {
        JFileChooser c = new JFileChooser();
        if (!discard() || c.showOpenDialog(frame) != JFileChooser.APPROVE_OPTION) return;
        try { load(Files.readString(c.getSelectedFile().toPath()), c.getSelectedFile()); }
        catch (IOException e) { status.setText(" Erro ao abrir: " + e.getMessage()); }
    }

    private void save() {
        File f = file;
        if (f == null) {
            JFileChooser c = new JFileChooser();
            c.setSelectedFile(new File("meu-nivel.hive"));
            if (c.showSaveDialog(frame) != JFileChooser.APPROVE_OPTION) return;
            f = c.getSelectedFile();
            if (f.exists() && JOptionPane.showConfirmDialog(frame, "Substituir " + f.getName() + "?",
                    "HiveEditor", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        }
        try {
            Files.writeString(f.toPath(), code.getText());
            file = f;
            saved = code.getText();
            frame.setTitle("HiveEditor - " + f.getName());
            status.setText(" Salvo");
        } catch (IOException e) { status.setText(" Erro ao salvar: " + e.getMessage()); }
    }

    private void preview() {
        Core.Result r = Core.run(code.getText());
        preview.items = r.items;
        preview.refresh();
        tabs.setSelectedIndex(2);
        status.setText(r.error.isEmpty() ? " " + r.items.size() + " itens (preview aproximado)" : " Erro: " + r.error);
    }

    private void generate() {
        if (JOptionPane.showConfirmDialog(frame, "Substituir o código pelo desenho do editor?", "HiveEditor",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        String name = file == null ? "meu-nivel" : file.getName().replaceFirst("\\.[^.]*$", "");
        code.setText(Core.generate(name, placed.values()));
        tabs.setSelectedIndex(0);
    }

    private void start() {
        code.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 15));
        code.setTabSize(2);
        code.getDocument().addUndoableEditListener(undo);
        int menu = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        key("save", KeyStroke.getKeyStroke(KeyEvent.VK_S, menu), this::save);
        key("undo", KeyStroke.getKeyStroke(KeyEvent.VK_Z, menu), () -> { if (undo.canUndo()) undo.undo(); });
        key("redo", KeyStroke.getKeyStroke(KeyEvent.VK_Y, menu), () -> { if (undo.canRedo()) undo.redo(); });
        key("run", KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0), this::preview);

        JToolBar bar = new JToolBar();
        bar.add(button("Novo", () -> { if (discard()) load(Core.template(), null); }));
        bar.add(button("Abrir", this::open));
        bar.add(button("Salvar", this::save));
        bar.addSeparator();
        bar.add(button("▶ Preview (F5)", this::preview));

        JToolBar tools = new JToolBar();
        ButtonGroup group = new ButtonGroup();
        java.util.List<String> names = new ArrayList<>(Arrays.asList(Core.TOOLS));
        names.add("Apagar");
        for (String n : names) {
            JToggleButton b = new JToggleButton(n, n.equals("Block"));
            b.addActionListener(e -> {
                tool = n;
                type = Core.defaultType(n);
                if (Core.typed(n)) {
                    String t = JOptionPane.showInputDialog(frame, "Tipo de " + n, type);
                    if (t != null) type = t;
                }
            });
            group.add(b);
            tools.add(b);
        }
        tools.addSeparator();
        tools.add(button("Limpar", () -> { placed.clear(); redrawEditor(); }));
        tools.add(button("Gerar código", this::generate));

        editor.addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                int x = e.getX() / editor.z;
                int y = (int) Math.ceil(((Grid.ROWS - 2) * editor.z - e.getY()) / (double) editor.z);
                if (y < 0) return;
                String k = x + "," + y;
                if (tool.equals("Apagar") || SwingUtilities.isRightMouseButton(e)) placed.remove(k);
                else placed.put(k, new Core.Item(tool, x, y, type, 0));
                redrawEditor();
            }
        });

        JPanel edit = new JPanel(new BorderLayout());
        edit.add(tools, BorderLayout.NORTH);
        edit.add(scroll(editor));
        tabs.addTab("Código", new JScrollPane(code));
        tabs.addTab("Editor", edit);
        tabs.addTab("Preview", scroll(preview));
        redrawEditor();
        preview.refresh();

        frame.add(bar, BorderLayout.NORTH);
        frame.add(tabs);
        frame.add(status, BorderLayout.SOUTH);
        frame.setSize(1100, 750);
        frame.setLocationRelativeTo(null);
        frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { if (discard()) System.exit(0); }
        });
        frame.setVisible(true);
    }

    private void redrawEditor() {
        editor.items = new ArrayList<>(placed.values());
        editor.refresh();
    }

    private void key(String id, KeyStroke k, Runnable r) {
        JRootPane root = frame.getRootPane();
        code.getInputMap().put(k, id);
        code.getActionMap().put(id, action(r));
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(k, id);
        root.getActionMap().put(id, action(r));
    }

    private static Action action(Runnable r) {
        return new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { r.run(); }
        };
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> { FlatDarkLaf.setup(); new Main().start(); });
    }
}
