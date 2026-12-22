package me.weishu.kernelsu.lint

import com.android.tools.lint.client.api.IssueRegistry
import com.android.tools.lint.detector.api.CURRENT_API
import com.android.tools.lint.detector.api.Issue

class FolkIssueRegistry : IssueRegistry() {
    override val issues: List<Issue> = listOf(
        DirectAlertDialogDetector.ISSUE,
    )

    override val api = CURRENT_API
}
