package co.slashtype.jetbrains;

import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowFactory;
import com.intellij.ui.content.Content;
import com.intellij.ui.content.ContentFactory;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;

/**
 * Right-sidebar Slashtype Tool Window for all JetBrains IDEs.
 */
public final class SlashtypeToolWindowFactory implements ToolWindowFactory, DumbAware {
    @Override
    public void createToolWindowContent(Project project, ToolWindow toolWindow) {
        JPanel panel = buildPanel(project);
        Content content = ContentFactory.getInstance().createContent(panel, "", false);
        toolWindow.getContentManager().addContent(content);
    }

    private JPanel buildPanel(Project project) {
        JPanel root = new JPanel(new BorderLayout(8, 8));
        root.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel top = new JPanel(new BorderLayout(6, 6));
        JTextField search = new JTextField();
        search.setToolTipText("Search /keywords, titles, or snippet text");
        top.add(search, BorderLayout.CENTER);

        JPanel actionsRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        JButton addBtn = new JButton("+ New");
        JButton syncBtn = new JButton("Sync");
        JButton connectBtn = new JButton("Connect");
        actionsRow.add(addBtn);
        actionsRow.add(syncBtn);
        actionsRow.add(connectBtn);
        top.add(actionsRow, BorderLayout.SOUTH);
        root.add(top, BorderLayout.NORTH);

        DefaultListModel<SlashtypeCore.Snippet> model = new DefaultListModel<>();
        JList<SlashtypeCore.Snippet> list = new JList<>(model);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer((jList, value, index, isSelected, cellHasFocus) -> {
            JPanel row = new JPanel(new BorderLayout(4, 2));
            row.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
            row.setOpaque(true);
            row.setBackground(isSelected ? jList.getSelectionBackground() : jList.getBackground());
            JLabel kw = new JLabel(value.keyword + "  ·  " + value.name);
            kw.setFont(kw.getFont().deriveFont(Font.BOLD));
            kw.setForeground(isSelected ? jList.getSelectionForeground() : jList.getForeground());
            String preview = value.text.replace('\n', ' ');
            if (preview.length() > 64) preview = preview.substring(0, 64) + "…";
            JLabel sub = new JLabel(preview);
            sub.setForeground(isSelected ? jList.getSelectionForeground() : Color.GRAY);
            row.add(kw, BorderLayout.NORTH);
            row.add(sub, BorderLayout.SOUTH);
            return row;
        });

        Runnable refresh = () -> {
            List<SlashtypeCore.Snippet> filtered = SlashtypeCore.filter(SlashtypeUi.STORE.loadSnippets(), search.getText());
            model.clear();
            for (SlashtypeCore.Snippet s : filtered) model.addElement(s);
            if (!model.isEmpty()) list.setSelectedIndex(0);
            boolean connected = SlashtypeUi.STORE.loadApiKey() != null;
            connectBtn.setText(connected ? "Connected" : "Connect");
        };
        refresh.run();

        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { refresh.run(); }
            public void removeUpdate(DocumentEvent e) { refresh.run(); }
            public void changedUpdate(DocumentEvent e) { refresh.run(); }
        });

        Runnable insertSelected = () -> {
            SlashtypeCore.Snippet chosen = list.getSelectedValue();
            if (chosen == null) return;
            Editor active = FileEditorManager.getInstance(project).getSelectedTextEditor();
            SlashtypeUi.insertIntoEditor(project, active, null, chosen);
        };

        list.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) insertSelected.run();
            }
        });

        root.add(new JScrollPane(list), BorderLayout.CENTER);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        JButton copyBtn = new JButton("Copy");
        JButton insertBtn = new JButton("Insert");
        copyBtn.addActionListener(e -> {
            SlashtypeCore.Snippet chosen = list.getSelectedValue();
            if (chosen != null) {
                Editor active = FileEditorManager.getInstance(project).getSelectedTextEditor();
                SlashtypeUi.copyToClipboard(SlashtypeCore.expand(chosen.text, SlashtypeUi.buildContext(active, null)));
            }
        });
        insertBtn.addActionListener(e -> insertSelected.run());
        addBtn.addActionListener(e -> {
            Editor active = FileEditorManager.getInstance(project).getSelectedTextEditor();
            SlashtypeUi.saveNewSnippet(project, active, refresh);
        });
        syncBtn.addActionListener(e -> SlashtypeUi.syncLibrary(project, refresh));
        connectBtn.addActionListener(e -> SlashtypeUi.connectLibrary(project, refresh));

        bottom.add(copyBtn);
        bottom.add(insertBtn);
        root.add(bottom, BorderLayout.SOUTH);

        return root;
    }
}
