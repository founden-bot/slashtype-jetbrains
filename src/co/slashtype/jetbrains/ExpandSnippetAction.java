package co.slashtype.jetbrains;

import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.CommonDataKeys;
import com.intellij.openapi.command.WriteCommandAction;
import com.intellij.openapi.editor.CaretModel;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.Messages;
import com.intellij.openapi.util.TextRange;
import com.intellij.openapi.vfs.VirtualFile;

import java.util.List;

/**
 * Expands the /keyword immediately before the editor caret.
 * Falls back to the searchable Quick Insert dialog if no matching /keyword is at the caret.
 */
public final class ExpandSnippetAction extends AnAction implements DumbAware {
    @Override
    public ActionUpdateThread getActionUpdateThread() {
        return ActionUpdateThread.BGT;
    }

    @Override
    public void actionPerformed(AnActionEvent e) {
        Project project = e.getProject();
        Editor editor = e.getData(CommonDataKeys.EDITOR);
        VirtualFile file = e.getData(CommonDataKeys.VIRTUAL_FILE);

        if (project == null || editor == null) {
            SlashtypeUi.openQuickInsertDialog(project, editor, file);
            return;
        }

        Document doc = editor.getDocument();
        CaretModel caret = editor.getCaretModel();
        int offset = caret.getOffset();
        int line = doc.getLineNumber(offset);
        int lineStart = doc.getLineStartOffset(line);
        String beforeCaret = doc.getText(new TextRange(lineStart, offset));

        SlashtypeCore.TriggerMatch match = SlashtypeCore.extractTriggerBeforeCaret(beforeCaret, beforeCaret.length());
        if (match == null) {
            SlashtypeUi.openQuickInsertDialog(project, editor, file);
            return;
        }

        List<SlashtypeCore.Snippet> snippets = SlashtypeUi.STORE.loadSnippets();
        SlashtypeCore.Snippet found = SlashtypeCore.findByKeyword(snippets, match.keyword);
        if (found == null) {
            SlashtypeUi.openQuickInsertDialog(project, editor, file);
            return;
        }

        SlashtypeCore.ExpandedResult expanded = SlashtypeCore.expandWithCursor(found.text, SlashtypeUi.buildContext(editor, file));
        if (!SlashtypeUi.isEditable(doc, file)) {
            SlashtypeUi.copyToClipboard(expanded.text);
            Messages.showInfoMessage(
                project,
                "This file is read-only. Copied \"" + found.keyword + "\" to your clipboard instead.",
                "Slashtype"
            );
            return;
        }

        int replaceStart = lineStart + match.startInLine;
        int replaceEnd = lineStart + match.endInLine;

        WriteCommandAction.runWriteCommandAction(project, () -> {
            doc.replaceString(replaceStart, replaceEnd, expanded.text);
            caret.moveToOffset(replaceStart + expanded.cursorOffset);
        });
    }
}
