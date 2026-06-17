import javax.swing.*;
import java.awt.*;
import java.awt.datatransfer.*;
import java.awt.event.*;
import java.io.*;
import java.util.*;

public class App {

    static final String SAVE_DIR = "saved_sessions";

    // Named colors available in the right-click menu
    static final String[] COLOR_NAMES = {"White", "Light Yellow", "Light Green", "Light Blue","Light Pink", "Lavender", "Peach", "Mint", "Sky", "Default"};
    static final Color[] COLORS = {
        Color.WHITE,
        new Color(255, 255, 200),
        new Color(200, 255, 200),
        new Color(200, 220, 255),
        new Color(255, 200, 220),
        new Color(220, 200, 255),
        new Color(255, 220, 180),
        new Color(180, 255, 220),
        new Color(180, 230, 255),
        null  // null = system default
    };

    public static void main(String[] args) {
        new File(SAVE_DIR).mkdirs();

        JFrame frame = new JFrame("File Start Page");
        JLabel label = new JLabel("open an existing file or create a new one");

        JPanel menuPanel = new JPanel();
        JPanel buttonPanel = new JPanel();

        JButton newButton = new JButton("Create New File");
        JButton oldButton = new JButton("Open Existing File");

        buttonPanel.add(newButton);
        menuPanel.add(oldButton);

        newButton.addActionListener(e -> {
            String name = JOptionPane.showInputDialog(frame, "Enter a name for this file:", "New File", JOptionPane.PLAIN_MESSAGE);
            if (name == null || name.trim().isEmpty()) return;
            openEditorFrame(frame, name.trim(), null, null);
        });

        oldButton.addActionListener(e -> {
            String[] savedFiles = getSavedFileNames();
            if (savedFiles.length == 0) {
                JOptionPane.showMessageDialog(frame, "No saved files found.");
                return;
            }
            String chosen = (String) JOptionPane.showInputDialog(
                frame, "Select a saved file:", "Open Existing File",
                JOptionPane.PLAIN_MESSAGE, null, savedFiles, savedFiles[0]
            );
            if (chosen == null) return;

            Object[] loaded = loadFromFile(chosen);
            openEditorFrame(frame, chosen, (String[]) loaded[0], (Color[]) loaded[1]);
        });

        frame.setSize(800, 400);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setLayout(new BorderLayout());
        frame.add(label, BorderLayout.NORTH);
        frame.add(buttonPanel, BorderLayout.CENTER);
        frame.add(menuPanel, BorderLayout.SOUTH);
        frame.setVisible(true);
    }

    /**
     * Attaches a right-click context menu to a JTextField that allows:
     *   - Changing background color from a preset list
     *   - Copy / Paste of the field's text
     */
    static void attachContextMenu(JTextField field) {
        JPopupMenu popup = new JPopupMenu();

        // ── Color submenu ──────────────────────────────────────────────
        JMenu colorMenu = new JMenu("Change Color");
        for (int i = 0; i < COLOR_NAMES.length; i++) {
            final Color color = COLORS[i];
            final String name  = COLOR_NAMES[i];

            JMenuItem item = new JMenuItem(name);

            // Show a small color swatch next to the name (except Default)
            if (color != null) {
                item.setIcon(createColorIcon(color));
            }

            item.addActionListener(e -> {
                field.setBackground(color != null ? color : UIManager.getColor("TextField.background"));
                field.setOpaque(true);
                field.repaint();
            });
            colorMenu.add(item);
        }

        // ── Copy ───────────────────────────────────────────────────────
        JMenuItem copyItem = new JMenuItem("Copy");
        copyItem.addActionListener(e -> {
            String text = field.getSelectedText();
            if (text == null || text.isEmpty()) text = field.getText();
            StringSelection sel = new StringSelection(text);
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(sel, sel);
        });

        // ── Paste ──────────────────────────────────────────────────────
        JMenuItem pasteItem = new JMenuItem("Paste");
        pasteItem.addActionListener(e -> {
            try {
                String clip = (String) Toolkit.getDefaultToolkit()
                        .getSystemClipboard().getData(DataFlavor.stringFlavor);
                // Replace selection or insert at caret
                int start = field.getSelectionStart();
                int end   = field.getSelectionEnd();
                String current = field.getText();
                String updated = current.substring(0, start) + clip + current.substring(end);
                field.setText(updated);
                field.setCaretPosition(start + clip.length());
            } catch (Exception ex) {
                // Nothing on clipboard or not text — silently ignore
            }
        });

        popup.add(colorMenu);
        popup.addSeparator();
        popup.add(copyItem);
        popup.add(pasteItem);

        field.addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e)  { maybeShow(e); }
            @Override public void mouseReleased(MouseEvent e) { maybeShow(e); }
            private void maybeShow(MouseEvent e) {
                if (e.isPopupTrigger()) {
                    // Give the field focus so selection state is accurate
                    field.requestFocusInWindow();
                    popup.show(field, e.getX(), e.getY());
                }
            }
        });
    }

    /** Creates a 12×12 solid-color icon for the color menu items. */
    static Icon createColorIcon(Color color) {
        return new Icon() {
            public int getIconWidth()  { return 12; }
            public int getIconHeight() { return 12; }
            public void paintIcon(Component c, Graphics g, int x, int y) {
                g.setColor(color);
                g.fillRect(x, y, 12, 12);
                g.setColor(Color.GRAY);
                g.drawRect(x, y, 11, 11);
            }
        };
    }

    static void openEditorFrame(JFrame parent, String fileName, String[] contents, Color[] savedColors) {
        JFrame current = new JFrame(fileName);

        JTextField[][] fieldsHolder    = new JTextField[1][];
        Color[][]      fieldColors     = new Color[1][];
        JPanel[]       arrayPanelHolder = new JPanel[1];
        JScrollPane[]  scrollHolder    = new JScrollPane[1];

        Runnable buildFields = () -> {
            int size = fieldsHolder[0] != null ? fieldsHolder[0].length :
                       (contents != null ? contents.length : 50);

            JPanel array = new JPanel(new GridLayout(0, 5, 4, 4));
            JTextField[] textFields = new JTextField[size];
            Color[]      colors     = new Color[size];

            for (int i = 0; i < size; i++) {
                String value;
                Color  bg;

                if (fieldsHolder[0] != null && i < fieldsHolder[0].length) {
                    value = fieldsHolder[0][i].getText();
                    bg    = fieldsHolder[0][i].getBackground();
                } else if (contents != null && i < contents.length) {
                    value = contents[i];
                    bg    = (savedColors != null && i < savedColors.length) ? savedColors[i] : null;
                } else {
                    value = "";
                    bg    = null;
                }

                textFields[i] = new JTextField(value);
                if (bg != null) {
                    textFields[i].setBackground(bg);
                    textFields[i].setOpaque(true);
                }
                colors[i] = bg;

                attachContextMenu(textFields[i]);
                array.add(textFields[i]);
            }

            fieldsHolder[0]    = textFields;
            fieldColors[0]     = colors;
            arrayPanelHolder[0] = array;
        };

        buildFields.run();
        scrollHolder[0] = new JScrollPane(arrayPanelHolder[0]);

        // ── Toolbar ────────────────────────────────────────────────────
        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JLabel sizeLabel      = new JLabel("Fields: " + fieldsHolder[0].length);
        JButton fileSizeButton = new JButton("File Size");
        JButton renameButton   = new JButton("Rename");
        JButton deleteButton   = new JButton("Delete File");

        fileSizeButton.addActionListener(e -> {
            String input = JOptionPane.showInputDialog(
                current, "Enter new number of text fields:", String.valueOf(fieldsHolder[0].length));
            if (input == null) return;

            int newSize;
            try {
                newSize = Integer.parseInt(input.trim());
                if (newSize < 1) throw new NumberFormatException();
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(current, "Please enter a valid positive integer.");
                return;
            }

            JTextField[] old   = fieldsHolder[0];
            JTextField[] rebuilt = new JTextField[newSize];
            JPanel array = new JPanel(new GridLayout(0, 5, 4, 4));

            for (int i = 0; i < newSize; i++) {
                String value = i < old.length ? old[i].getText() : "";
                Color  bg    = i < old.length ? old[i].getBackground() : null;
                rebuilt[i] = new JTextField(value);
                if (bg != null) { rebuilt[i].setBackground(bg); rebuilt[i].setOpaque(true); }
                attachContextMenu(rebuilt[i]);
                array.add(rebuilt[i]);
            }

            fieldsHolder[0]    = rebuilt;
            arrayPanelHolder[0] = array;
            scrollHolder[0].setViewportView(array);
            sizeLabel.setText("Fields: " + newSize);
            current.revalidate();
            current.repaint();
        });

        renameButton.addActionListener(e -> {
            String newName = JOptionPane.showInputDialog(
                current, "Enter a new name for this file:", current.getTitle());
            if (newName == null || newName.trim().isEmpty()) return;
            newName = newName.trim();

            File target = new File(SAVE_DIR, newName + ".txt");
            if (target.exists()) {
                JOptionPane.showMessageDialog(current, "A file named \"" + newName + "\" already exists.");
                return;
            }
            File oldFile = new File(SAVE_DIR, current.getTitle() + ".txt");
            if (oldFile.exists() && !oldFile.renameTo(target)) {
                JOptionPane.showMessageDialog(current, "Failed to rename file on disk.");
                return;
            }

            final String finalName = newName;
            current.setTitle(finalName);

            for (WindowListener wl : current.getWindowListeners()) current.removeWindowListener(wl);
            current.addWindowListener(new WindowAdapter() {
                @Override public void windowClosing(WindowEvent we) {
                    saveToFile(finalName, fieldsHolder[0]);
                    JOptionPane.showMessageDialog(current, "Saved \"" + finalName + "\" successfully.");
                    current.dispose();
                }
            });
            JOptionPane.showMessageDialog(current, "Renamed to \"" + finalName + "\" successfully.");
        });

        deleteButton.addActionListener(e -> {
            int confirm = JOptionPane.showConfirmDialog(
                current, "Are you sure you want to permanently delete \"" + current.getTitle() + "\"?",
                "Confirm Delete", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (confirm != JOptionPane.YES_OPTION) return;

            File file = new File(SAVE_DIR, current.getTitle() + ".txt");
            if (file.exists() && !file.delete()) {
                JOptionPane.showMessageDialog(current, "Failed to delete file from disk.");
                return;
            }
            for (WindowListener wl : current.getWindowListeners()) current.removeWindowListener(wl);
            current.dispose();
        });

        toolbar.add(fileSizeButton);
        toolbar.add(sizeLabel);
        toolbar.add(Box.createHorizontalStrut(16));
        toolbar.add(renameButton);
        toolbar.add(Box.createHorizontalStrut(4));
        toolbar.add(deleteButton);

        current.setLayout(new BorderLayout());
        current.add(toolbar, BorderLayout.NORTH);
        current.add(scrollHolder[0], BorderLayout.CENTER);
        current.setSize(800, 400);
        current.setLocationRelativeTo(parent);
        current.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);

        current.addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) {
                saveToFile(fileName, fieldsHolder[0]);
                JOptionPane.showMessageDialog(current, "Saved \"" + fileName + "\" successfully.");
                current.dispose();
            }
        });

        current.setVisible(true);
        current.toFront();
        current.requestFocus();
    }

    // ── Persistence ────────────────────────────────────────────────────────────
    // Format: each field is two lines — the text value, then the color as an RGB
    // int (or "-1" for the default/null color).

    static void saveToFile(String fileName, JTextField[] fields) {
        File file = new File(SAVE_DIR, fileName + ".txt");
        try (PrintWriter writer = new PrintWriter(new FileWriter(file))) {
            for (JTextField field : fields) {
                writer.println(field.getText());
                Color bg = field.getBackground();
                // Detect system default: compare to UIManager default
                Color def = UIManager.getColor("TextField.background");
                boolean isDefault = bg == null || bg.equals(def);
                writer.println(isDefault ? -1 : bg.getRGB());
            }
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(null, "Error saving file: " + ex.getMessage());
        }
    }

    /**
     * Loads a file saved in the new two-line-per-field format, or falls back
     * gracefully to the old one-line-per-field format.
     * Returns Object[]{String[] texts, Color[] colors}.
     */
    static Object[] loadFromFile(String fileName) {
        File file = new File(SAVE_DIR, fileName + ".txt");
        ArrayList<String> lines = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) lines.add(line);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(null, "Error loading file: " + ex.getMessage());
        }

        // Detect new format: even-indexed lines are text, odd-indexed are color ints
        // We identify new format if every odd line is parseable as a long integer.
        boolean newFormat = lines.size() % 2 == 0 && lines.size() > 0;
        if (newFormat) {
            for (int i = 1; i < lines.size(); i += 2) {
                try { Long.parseLong(lines.get(i).trim()); }
                catch (NumberFormatException e) { newFormat = false; break; }
            }
        }

        if (newFormat) {
            int count = lines.size() / 2;
            String[] texts  = new String[count];
            Color[]  colors = new Color[count];
            for (int i = 0; i < count; i++) {
                texts[i] = lines.get(i * 2);
                long rgb = Long.parseLong(lines.get(i * 2 + 1).trim());
                colors[i] = (rgb == -1) ? null : new Color((int) rgb);
            }
            return new Object[]{texts, colors};
        } else {
            // Old format — just text lines, no color info
            return new Object[]{lines.toArray(new String[0]), null};
        }
    }

    static String[] getSavedFileNames() {
        File dir = new File(SAVE_DIR);
        File[] files = dir.listFiles((d, name) -> name.endsWith(".txt"));
        if (files == null || files.length == 0) return new String[0];
        return Arrays.stream(files)
                     .map(f -> f.getName().replace(".txt", ""))
                     .sorted()
                     .toArray(String[]::new);
    }
}