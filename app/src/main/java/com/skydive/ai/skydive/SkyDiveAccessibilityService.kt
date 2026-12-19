package com.skydive.ai.skydive

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class SkyDiveAccessibilityService : AccessibilityService() {

    @Volatile
    var currentPackage: String = ""
        private set

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString()
        if (!pkg.isNullOrBlank()) {
            currentPackage = pkg
        }
    }

    override fun onInterrupt() {
        // Nothing queued to flush
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    fun captureScreenTree(maxNodes: Int = 90): String {
        val root = rootInActiveWindow ?: return "Screen tree unavailable (no active window)."
        val pkg = root.packageName?.toString() ?: currentPackage
        val lines = mutableListOf<String>()
        lines.add("APP: $pkg")

        val stack = ArrayDeque<AccessibilityNodeInfo>()
        stack.add(root)
        var emitted = 0
        val bounds = Rect()

        while (stack.isNotEmpty() && emitted < maxNodes) {
            val node = stack.removeFirst()
            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            val hint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                node.hintText?.toString()?.trim().orEmpty()
            } else ""
            val clickable = node.isClickable
            val editable = node.isEditable
            val scrollable = node.isScrollable

            if (node.isVisibleToUser && (text.isNotEmpty() || desc.isNotEmpty() || editable || (clickable && hint.isNotEmpty()))) {
                node.getBoundsInScreen(bounds)
                val cx = bounds.centerX()
                val cy = bounds.centerY()
                val flags = buildList {
                    if (clickable) add("click")
                    if (editable) add("input")
                    if (scrollable) add("scroll")
                    if (node.isChecked) add("checked")
                }.joinToString(",")
                val role = node.className?.toString()?.substringAfterLast('.') ?: "View"
                val label = listOf(text, desc, hint).filter { it.isNotEmpty() }.distinct().joinToString(" | ").take(90)
                val viewId = node.viewIdResourceName?.substringAfterLast('/').orEmpty()
                val idPart = if (viewId.isNotEmpty()) " #$viewId" else ""
                lines.add("[$emitted] $role$idPart \"$label\" @($cx,$cy)${if (flags.isNotEmpty()) " {$flags}" else ""}")
                emitted++
            }

            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { stack.addLast(it) }
            }
        }
        return lines.joinToString("\n")
    }

    fun clickNodeByText(target: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val needle = target.trim().lowercase()
        if (needle.isEmpty()) return false

        val exact = mutableListOf<AccessibilityNodeInfo>()
        val partial = mutableListOf<AccessibilityNodeInfo>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)

        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (node.isVisibleToUser) {
                val t = node.text?.toString()?.trim()?.lowercase().orEmpty()
                val d = node.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
                val h = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    node.hintText?.toString()?.trim()?.lowercase().orEmpty()
                } else ""
                when {
                    t == needle || d == needle || h == needle -> exact.add(node)
                    t.contains(needle) || d.contains(needle) || h.contains(needle) -> partial.add(node)
                }
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.addLast(it) }
            }
        }

        val chosen = exact.firstOrNull() ?: partial.firstOrNull() ?: return false
        // Walk upward to a clickable ancestor if needed
        var cursor: AccessibilityNodeInfo? = chosen
        repeat(4) {
            if (cursor != null && cursor!!.isClickable) {
                return cursor!!.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            cursor = cursor?.parent
        }
        // Fallback: tap center of node bounds
        val rect = Rect()
        chosen.getBoundsInScreen(rect)
        return if (!rect.isEmpty) {
            tapAt(rect.centerX().toFloat(), rect.centerY().toFloat())
        } else {
            false
        }
    }

    fun typeText(text: String, targetHint: String? = null, submit: Boolean = false): Boolean {
        val root = rootInActiveWindow ?: return false
        val editable = findEditableNode(root, targetHint?.lowercase()?.trim()) ?: return false
        editable.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        val ok = editable.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        if (ok && submit && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            editable.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
        }
        return ok
    }

    private fun findEditableNode(root: AccessibilityNodeInfo, hintNeedle: String?): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var focused: AccessibilityNodeInfo? = null
        var firstEditable: AccessibilityNodeInfo? = null

        while (queue.isNotEmpty()) {
            val n = queue.removeFirst()
            if (n.isVisibleToUser && n.isEditable) {
                if (firstEditable == null) firstEditable = n
                if (n.isFocused) focused = n
                if (!hintNeedle.isNullOrEmpty()) {
                    val h = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) n.hintText?.toString()?.lowercase().orEmpty() else ""
                    val d = n.contentDescription?.toString()?.lowercase().orEmpty()
                    val t = n.text?.toString()?.lowercase().orEmpty()
                    if (h.contains(hintNeedle) || d.contains(hintNeedle) || t.contains(hintNeedle)) return n
                }
            }
            for (i in 0 until n.childCount) {
                n.getChild(i)?.let { queue.addLast(it) }
            }
        }
        return focused ?: firstEditable
    }

    fun tapAt(x: Float, y: Float): Boolean {
        if (x < 0f || y < 0f) return false
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 90L)
        return dispatchBlocking(GestureDescription.Builder().addStroke(stroke).build())
    }

    fun scroll(direction: String): Boolean {
        val dm = resources.displayMetrics
        val w = dm.widthPixels.toFloat()
        val h = dm.heightPixels.toFloat()
        val (sx, sy, ex, ey) = when (direction.lowercase()) {
            "up" -> listOf(w * 0.5f, h * 0.30f, w * 0.5f, h * 0.78f)
            "left" -> listOf(w * 0.22f, h * 0.50f, w * 0.80f, h * 0.50f)
            "right" -> listOf(w * 0.80f, h * 0.50f, w * 0.22f, h * 0.50f)
            else -> listOf(w * 0.5f, h * 0.78f, w * 0.5f, h * 0.28f) // down
        }
        val path = Path().apply {
            moveTo(sx, sy)
            lineTo(ex, ey)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 320L)
        return dispatchBlocking(GestureDescription.Builder().addStroke(stroke).build())
    }

    fun performNav(action: String): Boolean {
        val code = when (action.lowercase()) {
            "back" -> GLOBAL_ACTION_BACK
            "home" -> GLOBAL_ACTION_HOME
            "recents" -> GLOBAL_ACTION_RECENTS
            "notifications" -> GLOBAL_ACTION_NOTIFICATIONS
            "quick_settings" -> GLOBAL_ACTION_QUICK_SETTINGS
            else -> return false
        }
        return performGlobalAction(code)
    }

    private fun dispatchBlocking(gesture: GestureDescription): Boolean {
        val latch = CountDownLatch(1)
        var succeeded = false
        val started = dispatchGesture(
            gesture,
            object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    succeeded = true
                    latch.countDown()
                }
                override fun onCancelled(gestureDescription: GestureDescription?) {
                    succeeded = false
                    latch.countDown()
                }
            },
            null
        )
        if (!started) return false
        latch.await(2, TimeUnit.SECONDS)
        return succeeded
    }

    companion object {
        @Volatile
        var instance: SkyDiveAccessibilityService? = null
            private set

        val isConnected: Boolean
            get() = instance != null
    }
}
