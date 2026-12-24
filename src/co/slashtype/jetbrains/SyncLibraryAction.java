package co.slashtype.jetbrains;

import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.project.DumbAware;

public final class SyncLibraryAction extends AnAction implements DumbAware {
    @Override
    public void actionPerformed(AnActionEvent e) {
        SlashtypeUi.syncLibrary(e.getProject(), null);
    }
}
