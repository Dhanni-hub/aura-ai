package com.auraai.app.accessibility

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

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

    fun getScreenContent(): String {
        val rootNode = rootInActiveWindow ?: return "I cannot see anything on the screen right now."
        val sb = StringBuilder()
        traverseNodes(rootNode, sb)
        rootNode.recycle()
        
        val content = sb.toString().trim()
        return if (content.isEmpty()) "The screen seems to be empty or I cannot read its content." else content
    }

    private fun traverseNodes(node: AccessibilityNodeInfo?, sb: StringBuilder) {
        if (node == null) return
        
        if (node.isVisibleToUser) {
            val text = node.text?.toString()
            val contentDescription = node.contentDescription?.toString()
            val hint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                node.hintText?.toString()
            } else null
            
            // Basic filtering: avoid passwords and nulls
            if (!node.isPassword) {
                if (!text.isNullOrBlank()) {
                    sb.append(text).append(". ")
                } else if (!contentDescription.isNullOrBlank()) {
                    sb.append(contentDescription).append(". ")
                } else if (!hint.isNullOrBlank()) {
                    sb.append(hint).append(". ")
                }
            }
        }
        
        for (i in 0 until node.childCount) {
            val child = node.getChild(i)
            traverseNodes(child, sb)
            child?.recycle()
        }
    }

    companion object {
        private var instance: AuraAccessibilityService? = null
        
        fun isEnabled(): Boolean = instance != null
        
        fun get(): AuraAccessibilityService? = instance
    }
}
