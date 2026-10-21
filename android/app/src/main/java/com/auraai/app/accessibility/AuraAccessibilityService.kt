package com.auraai.app.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.auraai.app.commands.ScreenReadMode

@Suppress("UNUSED_PARAMETER")
internal fun isAccessibilityServiceActuallyEnabled(
    accessibilityGloballyEnabled: Boolean,
    componentPersistedEnabled: Boolean,
    serviceConnected: Boolean,
    serviceReportedEnabled: Boolean
): Boolean = accessibilityGloballyEnabled && componentPersistedEnabled

internal data class AccessibleWindowCandidate(
    val type: Int,
    val layer: Int,
    val packageName: String?
)

private val IgnoredReadablePackages = setOf(
    "com.android.systemui",
    "com.android.inputmethod",
    "com.google.android.inputmethod",
    "com.oppo.inputmethod",
    "com.swiftkey",
    "com.touchtype",
    "com.samsung.android.honeyboard",
    "com.android.permissioncontroller",
    "com.google.android.permissioncontroller",
    "com.android.packageinstaller",
    "com.google.android.packageinstaller",
)

enum class ScreenReadUnavailableReason {
    ServiceDisconnected,
    WindowRetrievalFailed,
    NoTargetApplicationWindow,
    TargetWindowUnavailable,
    NoReadableContent,
    TraversalFailed,
}

sealed interface ScreenReadOutcome {
    data class Content(
        val text: String,
        val packageName: String,
        val nodeCount: Int,
    ) : ScreenReadOutcome

    data class Unavailable(val reason: ScreenReadUnavailableReason) : ScreenReadOutcome
}

internal fun isReadableTargetPackage(packageName: String?, auraPackage: String): Boolean {
    if (packageName.isNullOrBlank() || packageName == auraPackage) return false
    return IgnoredReadablePackages.none(packageName::startsWith)
}

internal fun isSafeActiveRootFallback(
    rootPackage: String?,
    lastNonAuraApplicationPackage: String?,
    auraPackage: String,
): Boolean =
    isReadableTargetPackage(rootPackage, auraPackage) &&
        !lastNonAuraApplicationPackage.isNullOrBlank() &&
        rootPackage == lastNonAuraApplicationPackage

internal fun selectTargetAccessibilityWindow(
    windows: List<AccessibleWindowCandidate>,
    applicationWindowType: Int,
    auraPackage: String
): Int? = windows.indices
    .filter { index ->
        val window = windows[index]
        window.type == applicationWindowType &&
            isReadableTargetPackage(window.packageName, auraPackage)
    }
    .maxByOrNull { windows[it].layer }

class AuraAccessibilityService : AccessibilityService() {
    @Volatile
    private var lastNonAuraApplicationPackage: String? = null

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val eventPackage = event.packageName?.toString()
        if (isReadableTargetPackage(eventPackage, packageName)) {
            lastNonAuraApplicationPackage = eventPackage
        }
    }

    override fun onInterrupt() {}

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        Log.i(TAG, "accessibility_enabled=true Aura service connected=true screen_reading_available=true")
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    fun getScreenContent(mode: ScreenReadMode = ScreenReadMode.FULL): ScreenReadOutcome {
        var windowRetrievalFailed = false
        val activeWindows = try {
            getWindows()
        } catch (exception: RuntimeException) {
            Log.w(TAG, "SCREEN_READ_WINDOW_SELECTION_FAILED exception=${exception.javaClass.simpleName}")
            windowRetrievalFailed = true
            emptyList()
        }

        val roots = mutableListOf<AccessibilityNodeInfo?>()
        var fallbackRoot: AccessibilityNodeInfo? = null
        return try {
            val candidates = activeWindows.map { window ->
                val root = try {
                    window.root
                } catch (exception: RuntimeException) {
                    Log.w(TAG, "SCREEN_READ_WINDOW_ROOT_FAILED exception=${exception.javaClass.simpleName}")
                    null
                }
                roots.add(root)
                AccessibleWindowCandidate(
                    type = window.type,
                    layer = window.layer,
                    packageName = root?.packageName?.toString()
                )
            }
            val selectedIndex = selectTargetAccessibilityWindow(
                candidates,
                AccessibilityWindowInfo.TYPE_APPLICATION,
                packageName
            )
            var selectedRoot = selectedIndex?.let(roots::get)
            if (selectedRoot == null) {
                fallbackRoot = try {
                    rootInActiveWindow
                } catch (exception: RuntimeException) {
                    Log.w(TAG, "SCREEN_READ_ACTIVE_ROOT_FAILED exception=${exception.javaClass.simpleName}")
                    null
                }
                fallbackRoot?.packageName?.toString()?.let { rootPackage ->
                    if (isSafeActiveRootFallback(rootPackage, lastNonAuraApplicationPackage, packageName)) {
                        roots.add(fallbackRoot)
                        selectedRoot = fallbackRoot
                    }
                }
            }
            if (selectedRoot == null) {
                val reason = if (windowRetrievalFailed) {
                    ScreenReadUnavailableReason.WindowRetrievalFailed
                } else if (selectedIndex != null) {
                    ScreenReadUnavailableReason.TargetWindowUnavailable
                } else {
                    ScreenReadUnavailableReason.NoTargetApplicationWindow
                }
                Log.i(TAG, "SCREEN_READ_WINDOW_SELECTION status=${reason.name}")
                return ScreenReadOutcome.Unavailable(reason)
            }
            val nodes = mutableListOf<ReadableNode>()
            val traversal = TraversalLimit()
            traverseNodes(selectedRoot, nodes, depth = 0, limit = traversal)
            Log.i(
                TAG,
                "SCREEN_READ_WINDOW_SELECTED package=${selectedRoot.packageName} extractedNodes=${nodes.size} visitedNodes=${traversal.visitedNodes}"
            )

            val filteredNodes = when (mode) {
                ScreenReadMode.FULL -> nodes
                ScreenReadMode.MAIN_CONTENT -> mainContentNodes(nodes)
                ScreenReadMode.HEADINGS_ONLY -> nodes.filter { it.isHeadingLike }
                ScreenReadMode.LINKS_ONLY -> nodes.filter { it.isLinkLike }
            }
            val labels = LinkedHashSet<String>()
            val content = StringBuilder()
            for (node in filteredNodes) {
                if (!labels.add(normalizeLabel(node.label))) continue
                val separator = if (content.isEmpty()) "" else ". "
                val remaining = MAX_READABLE_CHARACTERS - content.length - separator.length
                if (remaining <= 0) break
                content.append(separator)
                content.append(node.label.take(remaining))
            }
            if (content.isEmpty()) {
                Log.i(TAG, "SCREEN_READ_WINDOW_CONTENT status=empty extractedNodes=${nodes.size}")
                ScreenReadOutcome.Unavailable(ScreenReadUnavailableReason.NoReadableContent)
            } else {
                ScreenReadOutcome.Content(
                    text = content.toString(),
                    packageName = selectedRoot.packageName?.toString().orEmpty(),
                    nodeCount = nodes.size,
                )
            }
        } catch (exception: RuntimeException) {
            Log.w(TAG, "SCREEN_READ_WINDOW_TRAVERSAL_FAILED exception=${exception.javaClass.simpleName}")
            ScreenReadOutcome.Unavailable(ScreenReadUnavailableReason.TraversalFailed)
        } finally {
            roots.forEach { it?.recycle() }
            fallbackRoot?.takeIf { root -> roots.none { it === root } }?.recycle()
            activeWindows.forEach { it.recycle() }
        }
    }

    private data class TraversalLimit(
        var visitedNodes: Int = 0,
        var capturedCharacters: Int = 0,
    )

    private fun traverseNodes(
        node: AccessibilityNodeInfo?,
        nodes: MutableList<ReadableNode>,
        depth: Int,
        limit: TraversalLimit,
    ) {
        if (node == null || depth > MAX_NODE_DEPTH || limit.visitedNodes >= MAX_VISITED_NODES ||
            limit.capturedCharacters >= MAX_READABLE_CHARACTERS
        ) return
        limit.visitedNodes++
        try {
            if (node.isPassword) return
            if (node.isVisibleToUser) {
                val text = node.text?.toString()
                val contentDescription = node.contentDescription?.toString()
                val hint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    node.hintText?.toString()
                } else null

                val label = when {
                    !text.isNullOrBlank() -> text
                    !contentDescription.isNullOrBlank() -> contentDescription
                    !hint.isNullOrBlank() -> hint
                    else -> null
                }?.replace(Regex("\\s+"), " ")?.trim()
                    ?.take(MAX_LABEL_CHARACTERS)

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
                    limit.capturedCharacters += label.length
                }
            }

            for (i in 0 until node.childCount) {
                if (limit.visitedNodes >= MAX_VISITED_NODES ||
                    limit.capturedCharacters >= MAX_READABLE_CHARACTERS
                ) break
                val child = node.getChild(i)
                try {
                    traverseNodes(child, nodes, depth + 1, limit)
                } finally {
                    child?.recycle()
                }
            }
        } catch (exception: RuntimeException) {
            Log.i(TAG, "SCREEN_READ_NODE_SKIPPED exception=${exception.javaClass.simpleName}")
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
        private const val TAG = "AuraAccessibility"
        private const val MAX_VISITED_NODES = 600
        private const val MAX_NODE_DEPTH = 40
        private const val MAX_LABEL_CHARACTERS = 1_000
        private const val MAX_READABLE_CHARACTERS = 8_000
        private var instance: AuraAccessibilityService? = null
        
        fun isEnabled(): Boolean = instance != null

        fun isEnabled(context: Context): Boolean {
            val component = ComponentName(context, AuraAccessibilityService::class.java)
            val expectedName = component.flattenToString()
            val expectedShortName = component.flattenToShortString()
            val globallyEnabled = Settings.Secure.getInt(
                context.contentResolver,
                Settings.Secure.ACCESSIBILITY_ENABLED,
                0
            ) == 1
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ).orEmpty()
            var persisted = false
            if (enabledServices.isNotBlank()) {
                val splitter = TextUtils.SimpleStringSplitter(':')
                splitter.setString(enabledServices)
                for (service in splitter) {
                    if (service.equals(expectedName, ignoreCase = true) ||
                        service.equals(expectedShortName, ignoreCase = true)
                    ) {
                        persisted = true
                        break
                    }
                }
            }

            val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
            val reportedEnabled = manager?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                ?.any { info ->
                    val serviceInfo = info.resolveInfo?.serviceInfo ?: return@any false
                    serviceInfo.packageName.equals(component.packageName, ignoreCase = true) &&
                        serviceInfo.name.equals(component.className, ignoreCase = true)
                } == true
            Log.i(
                TAG,
                "accessibility_enabled=$globallyEnabled Aura service present=$persisted service_connected=${instance != null} manager_reports_enabled=$reportedEnabled"
            )
            return isAccessibilityServiceActuallyEnabled(globallyEnabled, persisted, instance != null, reportedEnabled)
        }
        
        fun get(): AuraAccessibilityService? = instance
    }
}
