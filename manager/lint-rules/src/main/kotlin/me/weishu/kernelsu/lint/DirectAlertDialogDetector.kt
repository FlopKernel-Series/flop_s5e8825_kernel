package me.weishu.kernelsu.lint

import com.android.tools.lint.client.api.UElementHandler
import com.android.tools.lint.detector.api.Category
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.Implementation
import com.android.tools.lint.detector.api.Issue
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.Scope
import com.android.tools.lint.detector.api.Severity
import com.android.tools.lint.detector.api.SourceCodeScanner
import org.jetbrains.uast.UCallExpression

/** Requires M3 dialogs to go through FolkAlertDialog so width, scrolling and button style stay uniform. */
class DirectAlertDialogDetector :
    Detector(),
    SourceCodeScanner {
    override fun getApplicableUastTypes() = listOf(UCallExpression::class.java)

    override fun createUastHandler(context: JavaContext) = object : UElementHandler() {
        override fun visitCallExpression(node: UCallExpression) {
            val method = node.resolve() ?: return
            if (method.name != "AlertDialog") return
            if (method.containingClass?.qualifiedName?.startsWith("androidx.compose.material3.") != true) return
            if (context.file.name in ALLOWED_FILES) return

            context.report(
                ISSUE,
                node,
                context.getLocation(node),
                "Do NOT call AlertDialog directly, use FolkAlertDialog from ui/component/material/FolkDialogs.kt.",
            )
        }
    }

    companion object {
        private val ALLOWED_FILES = setOf("FolkDialogs.kt", "ExpressiveDialog.kt")

        val ISSUE: Issue = Issue.create(
            id = "DirectAlertDialog",
            briefDescription = "Direct AlertDialog usage",
            explanation = "Use FolkAlertDialog so M3 dialogs share the same shape, body scroll cap, wallpaper isolation and action buttons.",
            category = Category.CORRECTNESS,
            priority = 8,
            severity = Severity.ERROR,
            implementation = Implementation(
                DirectAlertDialogDetector::class.java,
                Scope.JAVA_FILE_SCOPE,
            ),
        )
    }
}
