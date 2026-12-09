package com.example.automation

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

enum class AutomationStatus(val label: String) {
  READY("Ready"),
  RUNNING("Active"),
  PAUSED("Paused"),
  COMPLETED("Completed"),
}

data class AutomationSnapshot(
  val numbers: List<String> = DEFAULT_SAMPLE_NUMBERS,
  val currentIndex: Int = 0,
  val status: AutomationStatus = AutomationStatus.READY,
  val autoAdvanceSeconds: Int = 0,
  val loopQueue: Boolean = false,
  val isOverlayRunning: Boolean = false,
  val isOverlayCollapsed: Boolean = false,
  val overlayX: Int = 48,
  val overlayY: Int = 260,
  val lastCopiedNumber: String? = null,
  val lastCopiedTimestamp: Long = 0L,
  val copiedCount: Int = 0,
) {
  val currentNumber: String?
    get() = numbers.getOrNull(currentIndex)

  val nextNumber: String?
    get() =
      when {
        numbers.isEmpty() -> null
        currentIndex + 1 < numbers.size -> numbers[currentIndex + 1]
        loopQueue -> numbers.firstOrNull()
        else -> null
      }

  val progressFraction: Float
    get() =
      when {
        numbers.isEmpty() -> 0f
        status == AutomationStatus.COMPLETED -> 1f
        else -> ((currentIndex + if (copiedCount > 0) 1 else 0).coerceAtMost(numbers.size)).toFloat() /
          numbers.size.toFloat()
      }
}

private val DEFAULT_SAMPLE_NUMBERS =
  listOf("1001", "1002", "1003", "1004", "1005")

object AutomationState {
  private const val PREFS_NAME = "number_helper_prefs"
  private const val KEY_NUMBERS = "numbers_json"
  private const val KEY_INDEX = "current_index"
  private const val KEY_STATUS = "status"
  private const val KEY_AUTO_SECONDS = "auto_advance_seconds"
  private const val KEY_LOOP = "loop_queue"
  private const val KEY_COLLAPSED = "overlay_collapsed"
  private const val KEY_OVERLAY_X = "overlay_x"
  private const val KEY_OVERLAY_Y = "overlay_y"
  private const val KEY_LAST_COPIED = "last_copied"
  private const val KEY_LAST_COPIED_AT = "last_copied_at"
  private const val KEY_COPIED_COUNT = "copied_count"

  private val lock = Any()
  private var loaded = false

  private val _state = MutableStateFlow(AutomationSnapshot())
  val stateFlow: StateFlow<AutomationSnapshot> = _state.asStateFlow()

  val snapshot: AutomationSnapshot
    get() = _state.value

  private fun prefs(context: Context): SharedPreferences =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun load(context: Context, forceReload: Boolean = false): AutomationSnapshot {
    synchronized(lock) {
      if (loaded && !forceReload) return _state.value
      val sp = prefs(context)
      val numbers =
        if (sp.contains(KEY_NUMBERS)) {
          decodeNumbers(sp.getString(KEY_NUMBERS, "[]") ?: "[]")
        } else {
          DEFAULT_SAMPLE_NUMBERS
        }
      val rawIndex = sp.getInt(KEY_INDEX, 0)
      val clampedIndex =
        if (numbers.isEmpty()) 0 else rawIndex.coerceIn(0, numbers.lastIndex)
      val status =
        runCatching {
            AutomationStatus.valueOf(
              sp.getString(KEY_STATUS, AutomationStatus.READY.name) ?: AutomationStatus.READY.name
            )
          }
          .getOrDefault(AutomationStatus.READY)
      val resolvedStatus =
        if (numbers.isEmpty()) AutomationStatus.READY else status

      val loadedSnapshot =
        _state.value.copy(
          numbers = numbers,
          currentIndex = clampedIndex,
          status = resolvedStatus,
          autoAdvanceSeconds = sp.getInt(KEY_AUTO_SECONDS, 0).coerceAtLeast(0),
          loopQueue = sp.getBoolean(KEY_LOOP, false),
          isOverlayCollapsed = sp.getBoolean(KEY_COLLAPSED, false),
          overlayX = sp.getInt(KEY_OVERLAY_X, 48),
          overlayY = sp.getInt(KEY_OVERLAY_Y, 260),
          lastCopiedNumber = sp.getString(KEY_LAST_COPIED, null),
          lastCopiedTimestamp = sp.getLong(KEY_LAST_COPIED_AT, 0L),
          copiedCount = sp.getInt(KEY_COPIED_COUNT, 0).coerceAtLeast(0),
        )
      _state.value = loadedSnapshot
      loaded = true
      return loadedSnapshot
    }
  }

  private fun saveLocked(context: Context, snapshot: AutomationSnapshot) {
    _state.value = snapshot
    loaded = true
    prefs(context)
      .edit()
      .putString(KEY_NUMBERS, encodeNumbers(snapshot.numbers))
      .putInt(KEY_INDEX, snapshot.currentIndex)
      .putString(KEY_STATUS, snapshot.status.name)
      .putInt(KEY_AUTO_SECONDS, snapshot.autoAdvanceSeconds)
      .putBoolean(KEY_LOOP, snapshot.loopQueue)
      .putBoolean(KEY_COLLAPSED, snapshot.isOverlayCollapsed)
      .putInt(KEY_OVERLAY_X, snapshot.overlayX)
      .putInt(KEY_OVERLAY_Y, snapshot.overlayY)
      .putString(KEY_LAST_COPIED, snapshot.lastCopiedNumber)
      .putLong(KEY_LAST_COPIED_AT, snapshot.lastCopiedTimestamp)
      .putInt(KEY_COPIED_COUNT, snapshot.copiedCount)
      .apply()
  }

  fun setOverlayRunning(running: Boolean) {
    synchronized(lock) {
      _state.value = _state.value.copy(isOverlayRunning = running)
    }
  }

  fun setOverlayCollapsed(context: Context, collapsed: Boolean) {
    synchronized(lock) {
      val current = load(context)
      saveLocked(context, current.copy(isOverlayCollapsed = collapsed))
    }
    FloatingOverlayService.refreshIfRunning()
  }

  fun saveOverlayPosition(context: Context, x: Int, y: Int) {
    synchronized(lock) {
      val current = load(context)
      saveLocked(context, current.copy(overlayX = x, overlayY = y))
    }
  }

  fun setAutoAdvanceSeconds(context: Context, seconds: Int) {
    synchronized(lock) {
      val current = load(context)
      saveLocked(context, current.copy(autoAdvanceSeconds = seconds.coerceAtLeast(0)))
    }
    FloatingOverlayService.refreshIfRunning()
  }

  fun setLoopQueue(context: Context, loop: Boolean) {
    synchronized(lock) {
      val current = load(context)
      saveLocked(context, current.copy(loopQueue = loop))
    }
    FloatingOverlayService.refreshIfRunning()
  }

  fun startOrNext(context: Context): String? {
    val copied: String?
    synchronized(lock) {
      val current = load(context)
      if (current.numbers.isEmpty()) return null

      val updated: AutomationSnapshot =
        when (current.status) {
          AutomationStatus.READY,
          AutomationStatus.PAUSED -> {
            val idx = current.currentIndex.coerceIn(0, current.numbers.lastIndex)
            val value = current.numbers[idx]
            copied = value
            current.copy(
              currentIndex = idx,
              status = AutomationStatus.RUNNING,
              lastCopiedNumber = value,
              lastCopiedTimestamp = System.currentTimeMillis(),
              copiedCount = current.copiedCount + 1,
            )
          }

          AutomationStatus.COMPLETED -> {
            val value = current.numbers.first()
            copied = value
            current.copy(
              currentIndex = 0,
              status = AutomationStatus.RUNNING,
              lastCopiedNumber = value,
              lastCopiedTimestamp = System.currentTimeMillis(),
              copiedCount = 1,
            )
          }

          AutomationStatus.RUNNING -> {
            val nextIdx = current.currentIndex + 1
            if (nextIdx < current.numbers.size) {
              val value = current.numbers[nextIdx]
              copied = value
              current.copy(
                currentIndex = nextIdx,
                status = AutomationStatus.RUNNING,
                lastCopiedNumber = value,
                lastCopiedTimestamp = System.currentTimeMillis(),
                copiedCount = current.copiedCount + 1,
              )
            } else if (current.loopQueue) {
              val value = current.numbers.first()
              copied = value
              current.copy(
                currentIndex = 0,
                status = AutomationStatus.RUNNING,
                lastCopiedNumber = value,
                lastCopiedTimestamp = System.currentTimeMillis(),
                copiedCount = current.copiedCount + 1,
              )
            } else {
              copied = null
              current.copy(status = AutomationStatus.COMPLETED)
            }
          }
        }
      saveLocked(context, updated)
    }
    if (copied != null) {
      copyToClipboard(context, copied)
    }
    FloatingOverlayService.refreshIfRunning()
    return copied
  }

  fun previous(context: Context): String? {
    val copied: String
    synchronized(lock) {
      val current = load(context)
      if (current.numbers.isEmpty()) return null
      val prevIdx =
        when {
          current.currentIndex > 0 -> current.currentIndex - 1
          current.loopQueue -> current.numbers.lastIndex
          else -> 0
        }
      val value = current.numbers[prevIdx]
      copied = value
      saveLocked(
        context,
        current.copy(
          currentIndex = prevIdx,
          status = AutomationStatus.RUNNING,
          lastCopiedNumber = value,
          lastCopiedTimestamp = System.currentTimeMillis(),
          copiedCount = current.copiedCount + 1,
        ),
      )
    }
    copyToClipboard(context, copied)
    FloatingOverlayService.refreshIfRunning()
    return copied
  }

  fun copyCurrent(context: Context): String? {
    val copied: String
    synchronized(lock) {
      val current = load(context)
      val value = current.currentNumber ?: return null
      copied = value
      saveLocked(
        context,
        current.copy(
          lastCopiedNumber = value,
          lastCopiedTimestamp = System.currentTimeMillis(),
        ),
      )
    }
    copyToClipboard(context, copied)
    FloatingOverlayService.refreshIfRunning()
    return copied
  }

  fun pause(context: Context) {
    synchronized(lock) {
      val current = load(context)
      if (current.status == AutomationStatus.RUNNING) {
        saveLocked(context, current.copy(status = AutomationStatus.PAUSED))
      }
    }
    FloatingOverlayService.refreshIfRunning()
  }

  fun resetProgress(context: Context) {
    synchronized(lock) {
      val current = load(context)
      saveLocked(
        context,
        current.copy(
          currentIndex = 0,
          status = AutomationStatus.READY,
          copiedCount = 0,
        ),
      )
    }
    FloatingOverlayService.refreshIfRunning()
  }

  fun jumpToIndex(context: Context, index: Int, copyImmediately: Boolean = true): String? {
    val copied: String?
    synchronized(lock) {
      val current = load(context)
      if (current.numbers.isEmpty()) return null
      val targetIndex = index.coerceIn(0, current.numbers.lastIndex)
      val value = current.numbers[targetIndex]
      copied = if (copyImmediately) value else null
      saveLocked(
        context,
        current.copy(
          currentIndex = targetIndex,
          status = if (copyImmediately) AutomationStatus.RUNNING else current.status,
          lastCopiedNumber = if (copyImmediately) value else current.lastCopiedNumber,
          lastCopiedTimestamp =
            if (copyImmediately) System.currentTimeMillis() else current.lastCopiedTimestamp,
        ),
      )
    }
    if (copied != null) {
      copyToClipboard(context, copied)
    }
    FloatingOverlayService.refreshIfRunning()
    return copied
  }

  fun replaceNumbers(context: Context, numbers: List<String>) {
    val cleaned = numbers.map { it.trim() }.filter { it.isNotEmpty() }
    synchronized(lock) {
      val current = load(context)
      saveLocked(
        context,
        current.copy(
          numbers = cleaned,
          currentIndex = 0,
          status = AutomationStatus.READY,
          copiedCount = 0,
        ),
      )
    }
    FloatingOverlayService.refreshIfRunning()
  }

  fun appendNumbers(context: Context, numbers: List<String>) {
    val cleaned = numbers.map { it.trim() }.filter { it.isNotEmpty() }
    if (cleaned.isEmpty()) return
    synchronized(lock) {
      val current = load(context)
      val updatedList = current.numbers + cleaned
      val updatedStatus =
        if (current.status == AutomationStatus.COMPLETED) AutomationStatus.PAUSED else current.status
      saveLocked(
        context,
        current.copy(
          numbers = updatedList,
          status = updatedStatus,
        ),
      )
    }
    FloatingOverlayService.refreshIfRunning()
  }

  fun removeNumberAt(context: Context, index: Int) {
    synchronized(lock) {
      val current = load(context)
      if (index !in current.numbers.indices) return
      val updatedList = current.numbers.toMutableList().apply { removeAt(index) }
      val nextIndex =
        when {
          updatedList.isEmpty() -> 0
          index < current.currentIndex -> (current.currentIndex - 1).coerceAtLeast(0)
          current.currentIndex >= updatedList.size -> updatedList.lastIndex
          else -> current.currentIndex
        }
      val nextStatus =
        if (updatedList.isEmpty()) AutomationStatus.READY else current.status
      saveLocked(
        context,
        current.copy(
          numbers = updatedList,
          currentIndex = nextIndex,
          status = nextStatus,
        ),
      )
    }
    FloatingOverlayService.refreshIfRunning()
  }

  fun moveNumber(context: Context, fromIndex: Int, toIndex: Int) {
    synchronized(lock) {
      val current = load(context)
      if (fromIndex !in current.numbers.indices || toIndex !in current.numbers.indices || fromIndex == toIndex) {
        return
      }
      val mutable = current.numbers.toMutableList()
      val moved = mutable.removeAt(fromIndex)
      mutable.add(toIndex, moved)
      val newCurrentIndex =
        when (current.currentIndex) {
          fromIndex -> toIndex
          in (fromIndex + 1)..toIndex -> current.currentIndex - 1
          in toIndex until fromIndex -> current.currentIndex + 1
          else -> current.currentIndex
        }
      saveLocked(
        context,
        current.copy(
          numbers = mutable,
          currentIndex = newCurrentIndex.coerceIn(0, mutable.lastIndex),
        ),
      )
    }
    FloatingOverlayService.refreshIfRunning()
  }

  fun clearNumbers(context: Context) {
    replaceNumbers(context, emptyList())
  }

  fun parseNumbersInput(raw: String): List<String> =
    raw
      .split('\n', '\r', ',', ';', '\t')
      .map { it.trim() }
      .filter { it.isNotEmpty() }

  fun generateSequence(
    start: Long,
    count: Int,
    step: Long,
    padLength: Int,
    prefix: String = "",
    suffix: String = "",
  ): List<String> {
    val safeCount = count.coerceIn(1, 500)
    val safePad = padLength.coerceIn(0, 16)
    return List(safeCount) { i ->
      val value = start + (i.toLong() * step)
      val formattedNumber =
        if (safePad > 0) {
          if (value < 0) {
            "-" + (-value).toString().padStart(safePad, '0')
          } else {
            value.toString().padStart(safePad, '0')
          }
        } else {
          value.toString()
        }
      "$prefix$formattedNumber$suffix"
    }
  }

  fun copyToClipboard(context: Context, text: String): Boolean {
    return runCatching {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Number Helper", text))
        true
      }
      .getOrDefault(false)
  }

  private fun encodeNumbers(numbers: List<String>): String {
    val array = JSONArray()
    numbers.forEach { array.put(it) }
    return array.toString()
  }

  private fun decodeNumbers(json: String): List<String> {
    return runCatching {
        val array = JSONArray(json)
        List(array.length()) { idx -> array.optString(idx, "") }.filter { it.isNotEmpty() }
      }
      .getOrDefault(emptyList())
  }
}
