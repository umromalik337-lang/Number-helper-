package com.example.ui

import android.app.Application
import android.content.Intent
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import com.example.automation.AutomationSnapshot
import com.example.automation.AutomationState
import com.example.automation.FloatingOverlayService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PermissionUiState(
  val canDrawOverlays: Boolean = false,
  val notificationsGranted: Boolean = true,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
  private val appContext = application.applicationContext

  val automationState: StateFlow<AutomationSnapshot> = AutomationState.stateFlow

  private val _permissions = MutableStateFlow(PermissionUiState())
  val permissions: StateFlow<PermissionUiState> = _permissions.asStateFlow()

  private val _snackbarMessage = MutableStateFlow<String?>(null)
  val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

  init {
    AutomationState.load(appContext)
    AutomationState.setOverlayRunning(FloatingOverlayService.isRunning())
    refreshPermissions(notificationsGranted = true)
  }

  fun refreshPermissions(notificationsGranted: Boolean) {
    _permissions.value =
      PermissionUiState(
        canDrawOverlays = Settings.canDrawOverlays(appContext),
        notificationsGranted = notificationsGranted,
      )
    AutomationState.setOverlayRunning(FloatingOverlayService.isRunning())
  }

  fun startOrNext(): String? {
    val copied = AutomationState.startOrNext(appContext)
    if (copied != null) {
      _snackbarMessage.value = "Copied $copied"
    } else if (AutomationState.snapshot.numbers.isEmpty()) {
      _snackbarMessage.value = "Add numbers to the queue first"
    } else {
      _snackbarMessage.value = "Reached end of queue"
    }
    return copied
  }

  fun previous(): String? {
    val copied = AutomationState.previous(appContext)
    if (copied != null) {
      _snackbarMessage.value = "Copied $copied"
    }
    return copied
  }

  fun copyCurrent(): String? {
    val copied = AutomationState.copyCurrent(appContext)
    if (copied != null) {
      _snackbarMessage.value = "Copied $copied"
    }
    return copied
  }

  fun pause() {
    AutomationState.pause(appContext)
  }

  fun resetProgress() {
    AutomationState.resetProgress(appContext)
    _snackbarMessage.value = "Queue reset to #1"
  }

  fun jumpAndCopy(index: Int) {
    val copied = AutomationState.jumpToIndex(appContext, index, copyImmediately = true)
    if (copied != null) {
      _snackbarMessage.value = "Copied #${index + 1}: $copied"
    }
  }

  fun toggleOverlayService(): Boolean {
    if (FloatingOverlayService.isRunning()) {
      FloatingOverlayService.stop(appContext)
      AutomationState.setOverlayRunning(false)
      _snackbarMessage.value = "Floating controls stopped"
      return true
    }

    if (!Settings.canDrawOverlays(appContext)) {
      _snackbarMessage.value = "Enable Display over other apps first"
      return false
    }

    FloatingOverlayService.startOrUpdate(appContext)
    AutomationState.setOverlayRunning(true)
    _snackbarMessage.value = "Floating controls active"
    return true
  }

  fun addBatchNumbers(rawInput: String, replaceExisting: Boolean) {
    val parsed = AutomationState.parseNumbersInput(rawInput)
    if (parsed.isEmpty()) {
      _snackbarMessage.value = "No valid numbers found"
      return
    }
    if (replaceExisting) {
      AutomationState.replaceNumbers(appContext, parsed)
      _snackbarMessage.value = "Loaded ${parsed.size} numbers"
    } else {
      AutomationState.appendNumbers(appContext, parsed)
      _snackbarMessage.value = "Added ${parsed.size} numbers"
    }
  }

  fun generateSequence(
    start: Long,
    count: Int,
    step: Long,
    padLength: Int,
    prefix: String,
    suffix: String,
    replaceExisting: Boolean,
  ) {
    val generated =
      AutomationState.generateSequence(
        start = start,
        count = count,
        step = step,
        padLength = padLength,
        prefix = prefix,
        suffix = suffix,
      )
    if (replaceExisting) {
      AutomationState.replaceNumbers(appContext, generated)
      _snackbarMessage.value = "Generated ${generated.size} numbers"
    } else {
      AutomationState.appendNumbers(appContext, generated)
      _snackbarMessage.value = "Appended ${generated.size} numbers"
    }
  }

  fun removeNumberAt(index: Int) {
    AutomationState.removeNumberAt(appContext, index)
  }

  fun moveNumberUp(index: Int) {
    if (index > 0) AutomationState.moveNumber(appContext, index, index - 1)
  }

  fun moveNumberDown(index: Int) {
    val size = AutomationState.snapshot.numbers.size
    if (index < size - 1) AutomationState.moveNumber(appContext, index, index + 1)
  }

  fun clearQueue() {
    AutomationState.clearNumbers(appContext)
    _snackbarMessage.value = "Queue cleared"
  }

  fun setAutoAdvanceSeconds(seconds: Int) {
    AutomationState.setAutoAdvanceSeconds(appContext, seconds)
  }

  fun setLoopQueue(loop: Boolean) {
    AutomationState.setLoopQueue(appContext, loop)
  }

  fun setOverlayCollapsed(collapsed: Boolean) {
    AutomationState.setOverlayCollapsed(appContext, collapsed)
  }

  fun clearSnackbar() {
    _snackbarMessage.value = null
  }

  fun buildOverlayPermissionIntent(): Intent =
    Intent(
      Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
      android.net.Uri.parse("package:${appContext.packageName}"),
    )
}
