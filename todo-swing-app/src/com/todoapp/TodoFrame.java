package com.todoapp;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Clean To-Do Swing App (folder + task list only, dialogs for add/edit/view)
 */
public class TodoFrame extends JFrame {
    private static final long serialVersionUID = 1L;

    // --- UI components ---
    private final DefaultListModel<Task> taskListModel = new DefaultListModel<>();
    private final JList<Task> taskList = new JList<>(taskListModel);
    private final JComboBox<String> folderCombo = new JComboBox<>();
    private final JTextField newFolderField = new JTextField();
    private final JButton addFolderBtn = new JButton("Add Folder");
    private final JButton renameFolderBtn = new JButton("Rename Folder");
    private final JButton deleteFolderBtn = new JButton("Delete Folder");
    private final JTextField searchField = new JTextField();
    private final JButton addTaskBtn = new JButton("Add Task");
    private final JButton editTaskBtn = new JButton("Edit Task");
    private final JButton deleteTaskBtn = new JButton("Delete Task");
    private final JButton toggleCompleteBtn = new JButton("Toggle Complete");
    private final JButton clearCompletedBtn = new JButton("Clear Completed");
    private final JButton exportBtn = new JButton("Export Folder");

    // --- Data ---
    private Map<String, List<Task>> folders = new LinkedHashMap<>();
    private String currentFolder = "Default";

    // --- Persistence file ---
    private final File storageFile = new File(System.getProperty("user.home"), ".todo_app_data.dat");

    public TodoFrame() {
        setTitle("To-Do App (Swing)");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(700, 500);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10, 10));
        ((JComponent) getContentPane()).setBorder(new EmptyBorder(10, 10, 10, 10));

        initData();
        initUI();
        loadAll();
        refreshFolderCombo();
        switchToFolder(currentFolder);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                saveAll();
                super.windowClosing(e);
            }
        });
    }

    // --- Init data ---
    private void initData() {
        folders.putIfAbsent("Default", new ArrayList<>());
    }

    // --- Build UI ---
    private void initUI() {
        // ----- Folder controls -----
        JPanel folderPanel = new JPanel(new GridBagLayout());
        folderPanel.setBorder(BorderFactory.createTitledBorder("Folders"));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4,4,4,4);
        c.gridx = 0; c.gridy = 0; c.fill = GridBagConstraints.HORIZONTAL; c.weightx = 1;
        folderPanel.add(folderCombo, c);

        c.gridy = 1; folderPanel.add(newFolderField, c);

        c.gridy = 2;
        JPanel fBtns = new JPanel(new GridLayout(1, 3, 6, 6));
        fBtns.add(addFolderBtn); fBtns.add(renameFolderBtn); fBtns.add(deleteFolderBtn);
        folderPanel.add(fBtns, c);

        add(folderPanel, BorderLayout.NORTH);

        // ----- Task area -----
        taskList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        taskList.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                Component comp = super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof Task) {
                    Task t = (Task) value;
                    setText(t.toString());
                }
                return comp;
            }
        });

        JScrollPane listScroll = new JScrollPane(taskList);
        add(listScroll, BorderLayout.CENTER);

        // ----- Bottom controls -----
        JPanel bottom = new JPanel(new BorderLayout(6,6));

        JPanel topRow = new JPanel(new GridLayout(1,4,6,6));
        topRow.add(addTaskBtn);
        topRow.add(editTaskBtn);
        topRow.add(deleteTaskBtn);
        topRow.add(toggleCompleteBtn);

        JPanel midRow = new JPanel(new BorderLayout(6,6));
        midRow.add(new JLabel("Search:"), BorderLayout.WEST);
        midRow.add(searchField, BorderLayout.CENTER);

        JPanel bottomRow = new JPanel(new GridLayout(1,2,6,6));
        bottomRow.add(clearCompletedBtn);
        bottomRow.add(exportBtn);

        bottom.add(topRow, BorderLayout.NORTH);
        bottom.add(midRow, BorderLayout.CENTER);
        bottom.add(bottomRow, BorderLayout.SOUTH);

        add(bottom, BorderLayout.SOUTH);

        // --- Wire folder actions ---
        addFolderBtn.addActionListener(e -> onAddFolder());
        renameFolderBtn.addActionListener(e -> onRenameFolder());
        deleteFolderBtn.addActionListener(e -> onDeleteFolder());
        folderCombo.addActionListener(e -> {
            String sel = (String) folderCombo.getSelectedItem();
            if (sel != null && !sel.equals(currentFolder)) switchToFolder(sel);
        });

        // --- Wire task actions ---
        addTaskBtn.addActionListener(e -> showAddTaskDialog());
        editTaskBtn.addActionListener(e -> showEditTaskDialog());
        deleteTaskBtn.addActionListener(e -> onDeleteTask());
        toggleCompleteBtn.addActionListener(e -> onToggleComplete());
        clearCompletedBtn.addActionListener(e -> onClearCompleted());
        exportBtn.addActionListener(e -> onExportFolder());

        // --- Search live filter ---
        searchField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            private void update() { SwingUtilities.invokeLater(() -> refreshListFiltered()); }
            public void insertUpdate(javax.swing.event.DocumentEvent e) { update(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { update(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { update(); }
        });

        // Double click shows view dialog (read-only)
        taskList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    Task sel = taskList.getSelectedValue();
                    if (sel == null) return;

                    JTextArea area = new JTextArea();
                    area.setEditable(false);
                    area.setLineWrap(true);
                    area.setWrapStyleWord(true);
                    StringBuilder sb = new StringBuilder();
                    sb.append("Title: ").append(sel.getTitle()).append("\n\n");
                    sb.append("Completed: ").append(sel.isCompleted() ? "Yes" : "No").append("\n");
                    sb.append("Created At: ").append(sel.getCreatedAt()).append("\n\n");
                    sb.append("Description:\n").append(sel.getDescription());
                    area.setText(sb.toString());
                    JScrollPane sp = new JScrollPane(area);
                    sp.setPreferredSize(new Dimension(420, 300));

                    JOptionPane.showMessageDialog(
                            TodoFrame.this,
                            sp,
                            "Task Details",
                            JOptionPane.INFORMATION_MESSAGE
                    );
                }
            }
        });
    }

    // --- Folder methods ---
    private void onAddFolder() {
        String name = newFolderField.getText().trim();
        if (name.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Enter a folder name.", "Warning", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (folders.containsKey(name)) {
            JOptionPane.showMessageDialog(this, "Folder already exists.", "Duplicate", JOptionPane.WARNING_MESSAGE);
            return;
        }
        folders.put(name, new ArrayList<>());
        refreshFolderCombo();
        folderCombo.setSelectedItem(name);
        newFolderField.setText("");
        saveAll();
    }

    private void onRenameFolder() {
        String sel = (String) folderCombo.getSelectedItem();
        if (sel == null) return;
        String newName = JOptionPane.showInputDialog(this, "Enter new folder name:", sel);
        if (newName == null) return;
        newName = newName.trim();
        if (newName.isEmpty() || folders.containsKey(newName)) {
            JOptionPane.showMessageDialog(this, "Invalid or duplicate name.", "Warning", JOptionPane.WARNING_MESSAGE);
            return;
        }
        List<Task> tasks = folders.remove(sel);
        folders.put(newName, tasks);
        refreshFolderCombo();
        folderCombo.setSelectedItem(newName);
        saveAll();
    }

    private void onDeleteFolder() {
        String sel = (String) folderCombo.getSelectedItem();
        if (sel == null) return;
        if (folders.size() == 1) {
            JOptionPane.showMessageDialog(this, "Cannot delete the only folder.", "Warning", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(this, "Delete folder '" + sel + "' and all its tasks?",
                "Confirm", JOptionPane.YES_NO_OPTION);
        if (confirm == JOptionPane.YES_OPTION) {
            folders.remove(sel);
            String first = folders.keySet().iterator().next();
            refreshFolderCombo();
            folderCombo.setSelectedItem(first);
            saveAll();
        }
    }

    private void refreshFolderCombo() {
        DefaultComboBoxModel<String> model = new DefaultComboBoxModel<>();
        for (String name : folders.keySet()) model.addElement(name);
        folderCombo.setModel(model);
    }

    private void switchToFolder(String folder) {
        currentFolder = folder;
        refreshListFiltered();
    }

    // --- Task dialogs ---
    private void showAddTaskDialog() {
        JTextField titleField = new JTextField();
        JTextArea descArea = new JTextArea(5, 30);
        descArea.setLineWrap(true); descArea.setWrapStyleWord(true);
        JScrollPane sp = new JScrollPane(descArea);

        JPanel panel = new JPanel(new BorderLayout(6,6));
        JPanel top = new JPanel(new BorderLayout(6,6));
        top.add(new JLabel("Title:"), BorderLayout.WEST);
        top.add(titleField, BorderLayout.CENTER);
        panel.add(top, BorderLayout.NORTH);
        panel.add(sp, BorderLayout.CENTER);

        int res = JOptionPane.showConfirmDialog(this, panel, "Add Task", JOptionPane.OK_CANCEL_OPTION);
        if (res == JOptionPane.OK_OPTION) {
            String title = titleField.getText().trim();
            if (title.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Title cannot be empty.", "Warning", JOptionPane.WARNING_MESSAGE);
                return;
            }
            String desc = descArea.getText().trim();
            Task t = new Task(title, desc);
            folders.get(currentFolder).add(t);
            refreshListFiltered();
            saveAll();
        }
    }

    private void showEditTaskDialog() {
        Task sel = taskList.getSelectedValue();
        if (sel == null) {
            JOptionPane.showMessageDialog(this, "Select a task to edit.", "Warning", JOptionPane.WARNING_MESSAGE);
            return;
        }
        JTextField titleField = new JTextField(sel.getTitle());
        JTextArea descArea = new JTextArea(sel.getDescription(), 5, 30);
        descArea.setLineWrap(true); descArea.setWrapStyleWord(true);
        JScrollPane sp = new JScrollPane(descArea);

        JPanel panel = new JPanel(new BorderLayout(6,6));
        JPanel top = new JPanel(new BorderLayout(6,6));
        top.add(new JLabel("Title:"), BorderLayout.WEST);
        top.add(titleField, BorderLayout.CENTER);
        panel.add(top, BorderLayout.NORTH);
        panel.add(sp, BorderLayout.CENTER);

        int res = JOptionPane.showConfirmDialog(this, panel, "Edit Task", JOptionPane.OK_CANCEL_OPTION);
        if (res == JOptionPane.OK_OPTION) {
            String title = titleField.getText().trim();
            if (title.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Title cannot be empty.", "Warning", JOptionPane.WARNING_MESSAGE);
                return;
            }
            sel.setTitle(title);
            sel.setDescription(descArea.getText().trim());
            taskList.repaint();
            saveAll();
        }
    }

    // --- Task operations ---
    private void onDeleteTask() {
        Task sel = taskList.getSelectedValue();
        if (sel == null) {
            JOptionPane.showMessageDialog(this, "Select a task to delete.", "Warning", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(this, "Delete selected task?", "Confirm", JOptionPane.YES_NO_OPTION);
        if (confirm == JOptionPane.YES_OPTION) {
            folders.get(currentFolder).removeIf(t -> t.getId().equals(sel.getId()));
            refreshListFiltered();
            saveAll();
        }
    }

    private void onToggleComplete() {
        Task sel = taskList.getSelectedValue();
        if (sel == null) {
            JOptionPane.showMessageDialog(this, "Select a task to toggle complete.", "Warning", JOptionPane.WARNING_MESSAGE);
            return;
        }
        sel.setCompleted(!sel.isCompleted());
        taskList.repaint();
        saveAll();
    }

    private void onClearCompleted() {
        List<Task> tasks = folders.getOrDefault(currentFolder, new ArrayList<>());
        tasks.removeIf(Task::isCompleted);
        refreshListFiltered();
        saveAll();
    }

    private void onExportFolder() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Export folder: " + currentFolder);
        chooser.setSelectedFile(new File(currentFolder + "-tasks.txt"));
        int res = chooser.showSaveDialog(this);
        if (res == JFileChooser.APPROVE_OPTION) {
            File f = chooser.getSelectedFile();
            try (BufferedWriter bw = Files.newBufferedWriter(f.toPath())) {
                for (Task t : folders.getOrDefault(currentFolder, Collections.emptyList())) {
                    bw.write("Title: " + t.getTitle()); bw.newLine();
                    bw.write("Completed: " + t.isCompleted()); bw.newLine();
                    bw.write("Created: " + t.getCreatedAt()); bw.newLine();
                    bw.write("Description: " + t.getDescription()); bw.newLine();
                    bw.write("----"); bw.newLine();
                }
                JOptionPane.showMessageDialog(this, "Exported to " + f.getAbsolutePath());
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(this, "Error: " + ex.getMessage(), "Export failed", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    // --- Filter & persistence ---
    private void refreshListFiltered() {
        SwingUtilities.invokeLater(() -> {
            taskListModel.clear();
            String q = searchField.getText().trim().toLowerCase();
            List<Task> tasks = folders.getOrDefault(currentFolder, Collections.emptyList());
            tasks.stream()
                    .filter(t -> t.getTitle().toLowerCase().contains(q) || t.getDescription().toLowerCase().contains(q))
                    .sorted(Comparator.comparing(Task::isCompleted).thenComparing(Task::getCreatedAt))
                    .forEach(taskListModel::addElement);
        });
    }

    @SuppressWarnings("unchecked")
    private void loadAll() {
        if (!storageFile.exists()) return;
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(storageFile))) {
            Object obj = ois.readObject();
            if (obj instanceof Map<?, ?>) {
                Map<?, ?> raw = (Map<?, ?>) obj;
                Map<String, List<Task>> loaded = new LinkedHashMap<>();
                for (Map.Entry<?, ?> e : raw.entrySet()) {
                    String key = e.getKey().toString();
                    List<?> list = (List<?>) e.getValue();
                    List<Task> tasks = list.stream()
                            .filter(o -> o instanceof Task)
                            .map(o -> (Task) o)
                            .collect(Collectors.toList());
                    loaded.put(key, new ArrayList<>(tasks));
                }
                if (!loaded.isEmpty()) {
                    folders = loaded;
                    currentFolder = folders.keySet().iterator().next();
                }
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Failed to load saved tasks. Starting fresh.\n" + ex.getMessage());
        }
    }

    private void saveAll() {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(storageFile))) {
            oos.writeObject(folders);
        } catch (IOException ex) {
            System.err.println("Save failed: " + ex.getMessage());
        }
    }
}