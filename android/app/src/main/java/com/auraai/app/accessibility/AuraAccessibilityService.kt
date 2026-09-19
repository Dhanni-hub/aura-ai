package com.auraai.app.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.auraai.app.commands.ScreenReadMode

class AuraAccessibilityService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    fun getScreenContent(mode: ScreenReadMode = ScreenReadMode.FULL): String {
        val rootNode = rootInActiveWindow ?: return "I cannot see anything on the screen right now."
        val nodes = mutableListOf<ReadableNode>()
        traverseNodes(rootNode, nodes, depth = 0)
        rootNode.recycle()

        val filteredNodes = when (mode) {
            ScreenReadMode.FULL -> nodes
            ScreenReadMode.MAIN_CONTENT -> mainContentNodes(nodes)
            ScreenReadMode.HEADINGS_ONLY -> nodes.filter { it.isHeadingLike }
            ScreenReadMode.LINKS_ONLY -> nodes.filter { it.isLinkLike }
        }

        val content = filteredNodes
            .map { it.label }
            .distinctBy { normalizeLabel(it) }
            .joinToString(". ")
            .trim()

        return if (content.isEmpty()) {
            when (mode) {
                ScreenReadMode.HEADINGS_ONLY -> "I could not find any headings on this screen."
                ScreenReadMode.LINKS_ONLY -> "I could not find any links on this screen."
                ScreenReadMode.MAIN_CONTENT -> "I could not identify the main content on this screen."
                ScreenReadMode.FULL -> "The screen seems to be empty or I cannot read its content."
            }
        } else {
            content
        }
    }

    private fun traverseNodes(node: AccessibilityNodeInfo?, nodes: MutableList<ReadableNode>, depth: Int) {
        if (node == null) return
        
        if (node.isVisibleToUser) {
            val text = node.text?.toString()
            val contentDescription = node.contentDescription?.toString()
            val hint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                node.hintText?.toString()
            } else null
            
            // Basic filtering: avoid passwords and nulls
            if (!node.isPassword) {
                val label = when {
                    !text.isNullOrBlank() -> text
                    !contentDescription.isNullOrBlank() -> contentDescription
                    !hint.isNullOrBlank() -> hint
                    else -> null
                }?.replace(Regex("\\s+"), " ")?.trim()

                if (!label.isNullOrBlank()) {
                    nodes.add(
                        ReadableNode(
                            label = label,
                            className = node.className?.toString().orEmpty(),
                            viewId = node.viewIdResourceName.orEmpty(),
                            depth = depth,
                            isClickable = node.isClickable,
                            isHeading = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) node.isHeading else false
                        )
                    )
                }
            }
        }
        
        for (i in 0 until node.childCount) {
            val child = node.getChild(i)
            traverseNodes(child, nodes, depth + 1)
            child?.recycle()
        }
    }

    private fun mainContentNodes(nodes: List<ReadableNode>): List<ReadableNode> {
        val content = nodes.filterNot { it.isNavigationChrome }
        val longText = content.filter { it.label.length >= 25 && !it.isClickable }
        return if (longText.size >= 2) longText else content
    }

    private fun normalizeLabel(value: String): String = value.lowercase().trim()

    private data class ReadableNode(
        val label: String,
        val className: String,
        val viewId: String,
        val depth: Int,
        val isClickable: Boolean,
        val isHeading: Boolean
    ) {
        val isLinkLike: Boolean
            get() {
                val normalized = "$label $className $viewId".lowercase()
                return isClickable && (
                    normalized.contains("link") ||
                        normalized.contains("url") ||
                        normalized.startsWith("http") ||
                        normalized.contains(".com") ||
                        normalized.contains(".org") ||
                        normalized.contains(".net")
                    )
            }

        val isHeadingLike: Boolean
            get() {
                val normalized = "$className $viewId".lowercase()
                return isHeading ||
                    normalized.contains("title") ||
                    normalized.contains("heading") ||
                    (depth <= 4 && label.length in 4..80 && !isClickable)
            }

        val isNavigationChrome: Boolean
            get() {
                val normalized = "$label $className $viewId".lowercase()
                val commonLabels = setOf("home", "back", "menu", "search", "profile", "settings", "notifications")
                return normalized.contains("toolbar") ||
                    normalized.contains("navigation") ||
                    normalized.contains("bottom_nav") ||
                    normalized.contains("tab") ||
                    normalized.contains("action_bar") ||
                    (isClickable && label.lowercase() in commonLabels)
            }
    }

    companion object {
        private var instance: AuraAccessibilityService? = null
        
        fun isEnabled(): Boolean = instance != null

        fun isEnabled(context: Context): Boolean {
            if (instance != null) return true

            val expectedName = ComponentName(context, AuraAccessibilityService::class.java).flattenToString()
            val expectedShortName = ComponentName(context, AuraAccessibilityService::class.java).flattenToShortString()
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false

            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabledServices)
            for (service in splitter) {
                if (service.equals(expectedName, ignoreCase = true) ||
                    service.equals(expectedShortName, ignoreCase = true)
                ) {
                    return true
                }
            }

            return false
        }
        
        fun get(): AuraAccessibilityService? = instance
    }
}
