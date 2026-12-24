package co.slashtype.jetbrains;

import com.intellij.ide.BrowserUtil;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.command.WriteCommandAction;
import com.intellij.openapi.editor.CaretModel;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.editor.SelectionModel;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.Messages;
import com.intellij.openapi.vfs.VirtualFile;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Shared UI helpers for Slashtype actions and Tool Window.
 */
public final class SlashtypeUi {
    public static final SlashtypeStore STORE = new SlashtypeStore();
    public static final SlashtypeApiClient API = new SlashtypeApiClient();

    private SlashtypeUi() {}

    public static String readSystemClipboard() {
        try {
            Object data = Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.stringFlavor);
            return data instanceof String ? (String) data : "";
        } catch (Exception e) {
            return "";
        }
    }

    public static void copyToClipboard(String text) {
        try {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
        } catch (Exception ignored) {}
    }

    public static boolean isEditable(Document doc, VirtualFile file) {
        if (doc == null || !doc.isWritable()) return false;
        VirtualFile resolved = file != null ? file : FileDocumentManager.getInstance().getFile(doc);
        return resolved == null || resolved.isWritable();
    }

    public static SlashtypeCore.ExpandContext buildContext(Editor editor, VirtualFile file) {
        VirtualFile resolved = file;
        if (resolved == null && editor != null) {
            resolved = FileDocumentManager.getInstance().getFile(editor.getDocument());
        }
        String filename = resolved != null ? resolved.getName() : "";
        String selection = "";
        if (editor != null) {
            SelectionModel sel = editor.getSelectionModel();
            if (sel.hasSelection() && sel.getSelectedText() != null) {
                selection = sel.getSelectedText();
            }
        }
        return new SlashtypeCore.ExpandContext(
            filename,
            selection,
            SlashtypeUi::readSystemClipboard,
            LocalDate.now(),
            LocalTime.now()
        );
    }

    public static void insertIntoEditor(Project project, Editor editor, VirtualFile file, SlashtypeCore.Snippet snippet) {
        SlashtypeCore.ExpandedResult expanded = SlashtypeCore.expandWithCursor(snippet.text, buildContext(editor, file));
        if (project == null || editor == null) {
            copyToClipboard(expanded.text);
            Messages.showInfoMessage(
                project,
                "Copied \"" + snippet.keyword + "\" to your clipboard (no active editor).",
                "Slashtype"
            );
            return;
        }
        Document doc = editor.getDocument();
        if (!isEditable(doc, file)) {
            copyToClipboard(expanded.text);
            Messages.showInfoMessage(
                project,
                "This file is read-only. Copied \"" + snippet.keyword + "\" to your clipboard instead.",
                "Slashtype"
            );
            return;
        }
        WriteCommandAction.runWriteCommandAction(project, () -> {
            SelectionModel sel = editor.getSelectionModel();
            CaretModel caret = editor.getCaretModel();
            if (sel.hasSelection()) {
                int start = sel.getSelectionStart();
                int end = sel.getSelectionEnd();
                doc.replaceString(start, end, expanded.text);
                caret.moveToOffset(start + expanded.cursorOffset);
            } else {
                int offset = caret.getOffset();
                doc.insertString(offset, expanded.text);
                caret.moveToOffset(offset + expanded.cursorOffset);
            }
        });
    }

    public static void openQuickInsertDialog(Project project, Editor editor, VirtualFile file) {
        List<SlashtypeCore.Snippet> all = STORE.loadSnippets();
        JDialog dialog = new JDialog((Frame) null, "Slashtype: Insert Snippet", true);
        dialog.setSize(520, 420);
        dialog.setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout(8, 8));
        root.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JTextField search = new JTextField();
        search.setToolTipText("Filter snippets by /keyword, title, or text");
        root.add(search, BorderLayout.NORTH);

        DefaultListModel<SlashtypeCore.Snippet> model = new DefaultListModel<>();
        for (SlashtypeCore.Snippet s : all) model.addElement(s);

        JList<SlashtypeCore.Snippet> list = new JList<>(model);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer((jList, value, index, isSelected, cellHasFocus) -> {
            JPanel row = new JPanel(new BorderLayout(6, 2));
            row.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
            row.setOpaque(true);
            row.setBackground(isSelected ? jList.getSelectionBackground() : jList.getBackground());
            JLabel title = new JLabel(value.keyword + "  ·  " + value.name);
            title.setFont(title.getFont().deriveFont(Font.BOLD));
            title.setForeground(isSelected ? jList.getSelectionForeground() : jList.getForeground());
            String preview = value.text.replace('\n', ' ');
            if (preview.length() > 78) preview = preview.substring(0, 78) + "…";
            JLabel sub = new JLabel(preview);
            sub.setForeground(isSelected ? jList.getSelectionForeground() : Color.GRAY);
            row.add(title, BorderLayout.NORTH);
            row.add(sub, BorderLayout.SOUTH);
            return row;
        });
        if (!model.isEmpty()) list.setSelectedIndex(0);

        Runnable applyFilter = () -> {
            List<SlashtypeCore.Snippet> filtered = SlashtypeCore.filter(all, search.getText());
            model.clear();
            for (SlashtypeCore.Snippet s : filtered) model.addElement(s);
            if (!model.isEmpty()) list.setSelectedIndex(0);
        };
        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { applyFilter.run(); }
            public void removeUpdate(DocumentEvent e) { applyFilter.run(); }
            public void changedUpdate(DocumentEvent e) { applyFilter.run(); }
        });

        Runnable doInsert = () -> {
            SlashtypeCore.Snippet chosen = list.getSelectedValue();
            if (chosen == null) return;
            dialog.dispose();
            Editor active = editor;
            if (active == null && project != null) {
                active = FileEditorManager.getInstance(project).getSelectedTextEditor();
            }
            insertIntoEditor(project, active, file, chosen);
        };

        list.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) doInsert.run();
            }
        });
        search.addActionListener(e -> doInsert.run());

        root.add(new JScrollPane(list), BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        JButton copyBtn = new JButton("Copy");
        copyBtn.addActionListener(e -> {
            SlashtypeCore.Snippet chosen = list.getSelectedValue();
            if (chosen != null) {
                copyToClipboard(SlashtypeCore.expand(chosen.text, buildContext(editor, file)));
                dialog.dispose();
            }
        });
        JButton insertBtn = new JButton("Insert");
        insertBtn.addActionListener(e -> doInsert.run());
        JButton cancelBtn = new JButton("Cancel");
        cancelBtn.addActionListener(e -> dialog.dispose());
        footer.add(copyBtn);
        footer.add(cancelBtn);
        footer.add(insertBtn);
        root.add(footer, BorderLayout.SOUTH);

        // Escape closes the window, and the arrow keys walk the list while the search field keeps the focus.
        int anywhere = JComponent.WHEN_IN_FOCUSED_WINDOW;
        root.registerKeyboardAction(e -> dialog.dispose(), KeyStroke.getKeyStroke("ESCAPE"), anywhere);
        search.registerKeyboardAction(e -> moveSelection(list, 1), KeyStroke.getKeyStroke("DOWN"), JComponent.WHEN_FOCUSED);
        search.registerKeyboardAction(e -> moveSelection(list, -1), KeyStroke.getKeyStroke("UP"), JComponent.WHEN_FOCUSED);

        dialog.setContentPane(root);
        dialog.setVisible(true);
    }

    private static void moveSelection(JList<?> list, int by) {
        int size = list.getModel().getSize();
        if (size == 0) return;
        int next = Math.max(0, Math.min(size - 1, list.getSelectedIndex() + by));
        list.setSelectedIndex(next);
        list.ensureIndexIsVisible(next);
    }

    public static void connectLibrary(Project project, Runnable onSynced) {
        BrowserUtil.browse(SlashtypeCore.PAIR_URL);
        String key = Messages.showInputDialog(
            project,
            "Your browser opened the Apps & keys page on slashtype.co.\nMake a key for JetBrains there and paste it here:",
            "Connect Slashtype Library",
            null
        );
        if (key == null || key.isBlank()) return;
        String cleaned = key.trim();
        ApplicationManager.getApplication().executeOnPooledThread(() -> {
            try {
                List<SlashtypeCore.Snippet> synced = API.fetchSnippets(cleaned);
                STORE.saveApiKey(cleaned);
                STORE.saveSnippets(synced);
                ApplicationManager.getApplication().invokeLater(() -> {
                    if (onSynced != null) onSynced.run();
                    Messages.showInfoMessage(
                        project,
                        "Connected to Slashtype. Synced " + synced.size() + " snippets.",
                        "Slashtype"
                    );
                });
            } catch (Exception ex) {
                ApplicationManager.getApplication().invokeLater(() ->
                    Messages.showWarningDialog(
                        project,
                        "Could not verify Slashtype key: " + ex.getMessage(),
                        "Slashtype"
                    )
                );
            }
        });
    }

    public static void syncLibrary(Project project, Runnable onSynced) {
        String key = STORE.loadApiKey();
        if (key == null) {
            connectLibrary(project, onSynced);
            return;
        }
        ApplicationManager.getApplication().executeOnPooledThread(() -> {
            try {
                List<SlashtypeCore.Snippet> synced = API.fetchSnippets(key);
                STORE.saveSnippets(synced);
                ApplicationManager.getApplication().invokeLater(() -> {
                    if (onSynced != null) onSynced.run();
                    Messages.showInfoMessage(project, "Synced " + synced.size() + " snippets.", "Slashtype");
                });
            } catch (Exception ex) {
                ApplicationManager.getApplication().invokeLater(() ->
                    Messages.showWarningDialog(project, "Sync failed: " + ex.getMessage(), "Slashtype")
                );
            }
        });
    }

    public static void saveNewSnippet(Project project, Editor editor, Runnable onSaved) {
        String initialBody = "";
        if (editor != null && editor.getSelectionModel().hasSelection()) {
            String sel = editor.getSelectionModel().getSelectedText();
            if (sel != null) initialBody = sel;
        }
        String keyword = Messages.showInputDialog(
            project,
            "Shortcut keyword (for example /deploy):",
            "Save Slashtype Snippet",
            null
        );
        if (keyword == null || keyword.isBlank()) return;
        String name = Messages.showInputDialog(
            project,
            "Snippet title:",
            "Save Slashtype Snippet",
            null
        );
        String body = initialBody.isEmpty()
            ? Messages.showInputDialog(project, "Snippet text (supports {filename}, {selection}, {clipboard}, {date}, {time}, {cursor}):", "Save Slashtype Snippet", null)
            : initialBody;
        if (body == null || body.isEmpty()) return;

        SlashtypeCore.Snippet snippet = new SlashtypeCore.Snippet(keyword, name, body);
        String apiKey = STORE.loadApiKey();
        boolean connected = apiKey != null;
        try {
            boolean saved = STORE.upsertLocalSnippet(snippet, connected);
            if (!saved) {
                Messages.showWarningDialog(
                    project,
                    "Free offline library holds up to " + SlashtypeCore.FREE_LIMIT
                        + " snippets. Connect a Slashtype Personal ($39 once) or Team library for unlimited snippets.",
                    "Slashtype"
                );
                return;
            }
            if (connected) {
                ApplicationManager.getApplication().executeOnPooledThread(() -> {
                    try {
                        API.createSnippet(apiKey, snippet);
                    } catch (Exception ignored) {}
                });
            }
            if (onSaved != null) onSaved.run();
            Messages.showInfoMessage(project, "Saved " + snippet.keyword + ".", "Slashtype");
        } catch (IOException ex) {
            Messages.showWarningDialog(project, "Could not save snippet: " + ex.getMessage(), "Slashtype");
        }
    }
}
