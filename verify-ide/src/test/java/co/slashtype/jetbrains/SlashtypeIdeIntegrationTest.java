package co.slashtype.jetbrains;

import com.intellij.openapi.actionSystem.ActionManager;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.KeyboardShortcut;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.keymap.Keymap;
import com.intellij.openapi.keymap.ex.KeymapManagerEx;
import com.intellij.openapi.ui.TestDialog;
import com.intellij.openapi.ui.TestDialogManager;
import com.intellij.openapi.wm.RegisterToolWindowTask;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowAnchor;
import com.intellij.openapi.wm.ToolWindowEP;
import com.intellij.openapi.wm.ToolWindowManager;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;

import javax.swing.KeyStroke;
import java.util.Arrays;
import java.util.List;

/**
 * Real IntelliJ IDEA Platform integration tests (zero stubs).
 * Runs inside headless IntelliJ IDEA 2023.1.7 via org.jetbrains.intellij test task.
 */
public class SlashtypeIdeIntegrationTest extends BasePlatformTestCase {
    private TestDialog previousDialog;

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        previousDialog = TestDialogManager.setTestDialog(TestDialog.OK);
        SlashtypeUi.STORE.saveSnippets(SlashtypeCore.starterSnippets());
    }

    @Override
    protected void tearDown() throws Exception {
        try {
            TestDialogManager.setTestDialog(previousDialog);
        } finally {
            super.tearDown();
        }
    }

    public void testExpandPrAtCaretInRealIde() {
        myFixture.configureByText("BillingService.java", "/pr");
        myFixture.getEditor().getCaretModel().moveToOffset(3);

        AnAction action = ActionManager.getInstance().getAction("Slashtype.ExpandAtCaret");
        assertNotNull("Slashtype.ExpandAtCaret must be registered in ActionManager", action);

        myFixture.performEditorAction("Slashtype.ExpandAtCaret");

        String text = myFixture.getEditor().getDocument().getText();
        assertTrue("Expected expanded PR summary, got: " + text, text.contains("## Summary\n- File: BillingService.java"));
        assertTrue("Expected Verification section, got: " + text, text.contains("## Verification"));
        assertEquals("Must contain zero CR characters", -1, text.indexOf('\r'));
    }

    public void testCursorPlaceholderAndWindowsCrlfInRealDocumentImpl() throws Exception {
        SlashtypeUi.STORE.upsertLocalSnippet(
            new SlashtypeCore.Snippet("/cur", "Cursor & CRLF", "Hello {cursor}from {filename}\r\nLine2\rLine3"),
            false
        );

        myFixture.configureByText("Main.java", "/cur");
        myFixture.getEditor().getCaretModel().moveToOffset(4);
        myFixture.performEditorAction("Slashtype.ExpandAtCaret");

        String text = myFixture.getEditor().getDocument().getText();
        assertEquals("Hello from Main.java\nLine2\nLine3", text);
        assertEquals("Caret must land at {cursor} offset", 6, myFixture.getEditor().getCaretModel().getOffset());
        assertEquals("Must contain zero CR characters", -1, text.indexOf('\r'));
    }

    public void testReadOnlyDocumentDoesNotThrow() {
        myFixture.configureByText("LibrarySource.java", "/pr");
        Document doc = myFixture.getEditor().getDocument();
        myFixture.getEditor().getCaretModel().moveToOffset(3);
        doc.setReadOnly(true);
        try {
            myFixture.performEditorAction("Slashtype.ExpandAtCaret");
            assertEquals("Read-only document must remain unmodified", "/pr", doc.getText());
        } finally {
            doc.setReadOnly(false);
        }
    }

    public void testKeymapShortcutsHaveZeroConflictsOnDefaultAndMac() {
        KeymapManagerEx km = KeymapManagerEx.getInstanceEx();
        KeyboardShortcut expandKey = new KeyboardShortcut(KeyStroke.getKeyStroke("alt shift SEMICOLON"), null);
        KeyboardShortcut insertKey = new KeyboardShortcut(KeyStroke.getKeyStroke("alt shift BACK_SLASH"), null);

        for (String name : List.of("$default", "Mac OS X 10.5+")) {
            Keymap keymap = km.getKeymap(name);
            assertNotNull("Expected keymap " + name, keymap);

            List<String> expandIds = Arrays.asList(keymap.getActionIds(expandKey));
            assertTrue("Slashtype.ExpandAtCaret missing in " + name + ": " + expandIds, expandIds.contains("Slashtype.ExpandAtCaret"));
            assertEquals("Unexpected shortcut clash for ExpandAtCaret in " + name + ": " + expandIds, 1, expandIds.size());

            List<String> insertIds = Arrays.asList(keymap.getActionIds(insertKey));
            assertTrue("Slashtype.InsertSnippet missing in " + name + ": " + insertIds, insertIds.contains("Slashtype.InsertSnippet"));
            assertEquals("Unexpected shortcut clash for InsertSnippet in " + name + ": " + insertIds, 1, insertIds.size());
        }
    }

    public void testSlashtypeToolWindowRegisteredAndBuildsPanel() {
        boolean foundEp = false;
        for (ToolWindowEP ep : ToolWindowEP.EP_NAME.getExtensionList()) {
            if ("Slashtype".equals(ep.id) && "co.slashtype.jetbrains.SlashtypeToolWindowFactory".equals(ep.factoryClass)) {
                foundEp = true;
                break;
            }
        }
        assertTrue("Slashtype toolWindow EP must be registered from plugin.xml", foundEp);

        ToolWindowManager mgr = ToolWindowManager.getInstance(getProject());
        ToolWindow tw = mgr.getToolWindow("Slashtype");
        if (tw == null) {
            tw = mgr.registerToolWindow(RegisterToolWindowTask.closable("Slashtype", ToolWindowAnchor.RIGHT));
        }
        new SlashtypeToolWindowFactory().createToolWindowContent(getProject(), tw);
        assertTrue("Slashtype ToolWindow must have at least one content panel", tw.getContentManager().getContentCount() >= 1);
    }
}
