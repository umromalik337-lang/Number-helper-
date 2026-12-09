package com.example.automation

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import kotlin.math.abs

class FloatingOverlayService : Service() {

  private lateinit var windowManager: WindowManager
  private var overlayView: LinearLayout? = null
  private var layoutParams: WindowManager.LayoutParams? = null

  private var expandedContainer: LinearLayout? = null
  private var collapsedContainer: LinearLayout? = null

  private var statusDot: View? = null
  private var statusText: TextView? = null
  private var counterBadge: TextView? = null
  private var numberText: TextView? = null
  private var hintText: TextView? = null
  private var startButton: Button? = null
  private var prevButton: Button? = null
  private var copyButton: Button? = null
  private var pauseButton: Button? = null

  private var collapsedLabel: TextView? = null
  private var collapsedNextButton: Button? = null

  private val handler = Handler(Looper.getMainLooper())
  private var countdownSecondsRemaining: Int = 0

  private val autoTickRunnable =
    object : Runnable {
      override fun run() {
        val snap = AutomationState.load(this@FloatingOverlayService)
        if (snap.status != AutomationStatus.RUNNING || snap.autoAdvanceSeconds <= 0) {
          countdownSecondsRemaining = 0
          updateUi()
          return
        }
        if (countdownSecondsRemaining > 1) {
          countdownSecondsRemaining -= 1
          updateUi()
          handler.postDelayed(this, 1000L)
        } else {
          AutomationState.startOrNext(this@FloatingOverlayService)
          val updated = AutomationState.snapshot
          countdownSecondsRemaining =
            if (updated.status == AutomationStatus.RUNNING && updated.autoAdvanceSeconds > 0) {
              updated.autoAdvanceSeconds
            } else {
              0
            }
          updateUi()
          if (countdownSecondsRemaining > 0) {
            handler.postDelayed(this, 1000L)
          }
        }
      }
    }

  override fun onCreate() {
    super.onCreate()
    instance = this
    AutomationState.load(this)
    AutomationState.setOverlayRunning(true)
    startForegroundNotification()
    windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
    ensureFloatingWidget()
    updateUi()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    AutomationState.load(this)
    AutomationState.setOverlayRunning(true)
    when (intent?.action) {
      ACTION_START_NEXT -> handleStartOrNext()
      ACTION_PREVIOUS -> handlePrevious()
      ACTION_COPY_CURRENT -> handleCopyCurrent()
      ACTION_PAUSE -> {
        AutomationState.pause(this)
        stopAutoTicker()
      }
      ACTION_STOP_SERVICE -> {
        stopSelf()
        return START_NOT_STICKY
      }
      ACTION_REFRESH -> {
        ensureFloatingWidget()
        syncAutoTickerWithState()
      }
    }
    updateUi()
    return START_STICKY
  }

  override fun onTaskRemoved(rootIntent: Intent?) {
    // Keep floating Start / Next controls alive even when the main app is closed
    super.onTaskRemoved(rootIntent)
  }

  override fun onDestroy() {
    super.onDestroy()
    stopAutoTicker()
    removeFloatingWidget()
    AutomationState.setOverlayRunning(false)
    if (instance === this) {
      instance = null
    }
  }

  override fun onBind(intent: Intent?): IBinder? = null

  private fun startForegroundNotification() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channel =
        NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
          )
          .apply {
            description = getString(R.string.notification_channel_description)
            setShowBadge(false)
          }
      val manager = getSystemService(NotificationManager::class.java)
      manager.createNotificationChannel(channel)
    }

    val notification = buildNotification()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      startForeground(
        NOTIFICATION_ID,
        notification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
      )
    } else {
      startForeground(NOTIFICATION_ID, notification)
    }
  }

  private fun updateNotification() {
    val manager = getSystemService(NotificationManager::class.java)
    manager.notify(NOTIFICATION_ID, buildNotification())
  }

  private fun buildNotification(): Notification {
    val snap = AutomationState.snapshot
    val openAppIntent =
      PendingIntent.getActivity(
        this,
        10,
        Intent(this, MainActivity::class.java).apply {
          flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val nextActionTitle =
      when (snap.status) {
        AutomationStatus.READY,
        AutomationStatus.PAUSED -> getString(R.string.action_start)
        AutomationStatus.RUNNING -> getString(R.string.action_next)
        AutomationStatus.COMPLETED -> getString(R.string.action_restart)
      }

    val nextPending = servicePendingIntent(ACTION_START_NEXT, 11)
    val copyPending = servicePendingIntent(ACTION_COPY_CURRENT, 12)
    val stopPending = servicePendingIntent(ACTION_STOP_SERVICE, 13)

    val title =
      if (snap.numbers.isEmpty()) {
        getString(R.string.notification_title_empty)
      } else {
        "${snap.status.label} • ${snap.currentIndex + 1}/${snap.numbers.size}"
      }
    val content =
      snap.currentNumber?.let { "Current: $it" } ?: getString(R.string.notification_content_empty)

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_overlay_badge)
      .setContentTitle(title)
      .setContentText(content)
      .setContentIntent(openAppIntent)
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .addAction(0, nextActionTitle, nextPending)
      .addAction(0, getString(R.string.action_copy), copyPending)
      .addAction(0, getString(R.string.action_stop), stopPending)
      .build()
  }

  private fun servicePendingIntent(action: String, requestCode: Int): PendingIntent {
    val intent = Intent(this, FloatingOverlayService::class.java).apply { this.action = action }
    return PendingIntent.getService(
      this,
      requestCode,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  private fun ensureFloatingWidget() {
    if (!Settings.canDrawOverlays(this)) return
    if (overlayView != null) return
    createFloatingWidget()
  }

  private fun removeFloatingWidget() {
    overlayView?.let { view ->
      runCatching { windowManager.removeViewImmediate(view) }
    }
    overlayView = null
    layoutParams = null
  }

  @SuppressLint("ClickableViewAccessibility")
  private fun createFloatingWidget() {
    val snap = AutomationState.snapshot
    val windowType =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
      } else {
        @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
      }

    val params =
      WindowManager.LayoutParams(
          WindowManager.LayoutParams.WRAP_CONTENT,
          WindowManager.LayoutParams.WRAP_CONTENT,
          windowType,
          WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
          PixelFormat.TRANSLUCENT,
        )
        .apply {
          gravity = Gravity.TOP or Gravity.START
          x = snap.overlayX
          y = snap.overlayY
        }
    layoutParams = params

    val root =
      LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background =
          roundedRect(
            fillColor = Color.parseColor("#EE0F172A"),
            strokeColor = Color.parseColor("#4022D3EE"),
            strokeWidthPx = dp(1.5f),
            radiusPx = dp(20f).toFloat(),
          )
        elevation = dp(12f).toFloat()
      }

    // Expanded panel
    val expanded =
      LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(12f), dp(10f), dp(12f), dp(12f))
        layoutParams = LinearLayout.LayoutParams(dp(236f), LinearLayout.LayoutParams.WRAP_CONTENT)
      }

    // Header row (draggable)
    val headerRow =
      LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, 0, 0, dp(8f))
      }

    val dot =
      View(this).apply {
        layoutParams =
          LinearLayout.LayoutParams(dp(9f), dp(9f)).apply { marginEnd = dp(7f) }
        background = roundedRect(Color.parseColor("#22D3EE"), 0, 0, dp(5f).toFloat())
      }
    statusDot = dot

    val titleTv =
      TextView(this).apply {
        text = getString(R.string.app_name)
        setTextColor(Color.parseColor("#E2E8F0"))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        layoutParams =
          LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
      }
    statusText = titleTv

    val badgeTv =
      TextView(this).apply {
        setTextColor(Color.parseColor("#22D3EE"))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        typeface = Typeface.MONOSPACE
        setPadding(dp(7f), dp(2f), dp(7f), dp(2f))
        background = roundedRect(Color.parseColor("#1E293B"), 0, 0, dp(8f).toFloat())
      }
    counterBadge = badgeTv

    val minimizeBtn =
      createHeaderIconButton("—", "#94A3B8") {
        AutomationState.setOverlayCollapsed(this, true)
      }
    val closeBtn =
      createHeaderIconButton("✕", "#FCA5A5") {
        stopSelf()
      }

    headerRow.addView(dot)
    headerRow.addView(titleTv)
    headerRow.addView(badgeTv)
    headerRow.addView(minimizeBtn)
    headerRow.addView(closeBtn)

    // Number display card
    val numberCard =
      LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
        background =
          roundedRect(
            fillColor = Color.parseColor("#172036"),
            strokeColor = Color.parseColor("#3338BDF8"),
            strokeWidthPx = dp(1f),
            radiusPx = dp(14f).toFloat(),
          )
        setOnClickListener { handleCopyCurrent() }
      }

    val numTv =
      TextView(this).apply {
        setTextColor(Color.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        maxLines = 2
        ellipsize = TextUtils.TruncateAt.END
      }
    numberText = numTv

    val hintTv =
      TextView(this).apply {
        setTextColor(Color.parseColor("#94A3B8"))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        setPadding(0, dp(3f), 0, 0)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
      }
    hintText = hintTv

    numberCard.addView(numTv)
    numberCard.addView(hintTv)

    // Primary Start / Next button
    val primaryBtn =
      Button(this).apply {
        isAllCaps = false
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        minimumHeight = 0
        minHeight = dp(44f)
        setPadding(dp(12f), dp(8f), dp(12f), dp(8f))
        layoutParams =
          LinearLayout.LayoutParams(
              LinearLayout.LayoutParams.MATCH_PARENT,
              LinearLayout.LayoutParams.WRAP_CONTENT,
            )
            .apply { topMargin = dp(10f) }
        setOnClickListener { handleStartOrNext() }
      }
    startButton = primaryBtn

    // Secondary controls row
    val secondaryRow =
      LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutParams =
          LinearLayout.LayoutParams(
              LinearLayout.LayoutParams.MATCH_PARENT,
              LinearLayout.LayoutParams.WRAP_CONTENT,
            )
            .apply { topMargin = dp(8f) }
      }

    val prevBtn =
      createSecondaryButton("◀ Prev") { handlePrevious() }.apply {
        layoutParams =
          LinearLayout.LayoutParams(0, dp(38f), 1f).apply { marginEnd = dp(6f) }
      }
    prevButton = prevBtn

    val copyBtn =
      createSecondaryButton("Copy") { handleCopyCurrent() }.apply {
        layoutParams =
          LinearLayout.LayoutParams(0, dp(38f), 1f).apply { marginEnd = dp(6f) }
      }
    copyButton = copyBtn

    val pauseBtn =
      createSecondaryButton("Pause") {
        val current = AutomationState.snapshot
        if (current.status == AutomationStatus.RUNNING) {
          AutomationState.pause(this)
          stopAutoTicker()
        } else {
          AutomationState.resetProgress(this)
          stopAutoTicker()
        }
        updateUi()
      }.apply {
        layoutParams = LinearLayout.LayoutParams(0, dp(38f), 1f)
      }
    pauseButton = pauseBtn

    secondaryRow.addView(prevBtn)
    secondaryRow.addView(copyBtn)
    secondaryRow.addView(pauseBtn)

    expanded.addView(headerRow)
    expanded.addView(numberCard)
    expanded.addView(primaryBtn)
    expanded.addView(secondaryRow)

    // Collapsed compact pill
    val collapsed =
      LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(10f), dp(7f), dp(8f), dp(7f))
        visibility = View.GONE
      }

    val collapsedText =
      TextView(this).apply {
        setTextColor(Color.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        typeface = Typeface.MONOSPACE
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        setPadding(0, 0, dp(8f), 0)
        setOnClickListener { AutomationState.setOverlayCollapsed(this@FloatingOverlayService, false) }
      }
    collapsedLabel = collapsedText

    val collapsedNext =
      Button(this).apply {
        isAllCaps = false
        setTextColor(Color.parseColor("#081121"))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        minimumWidth = 0
        minWidth = dp(64f)
        minimumHeight = 0
        minHeight = dp(34f)
        setPadding(dp(10f), dp(4f), dp(10f), dp(4f))
        background = roundedRect(Color.parseColor("#22D3EE"), 0, 0, dp(12f).toFloat())
        setOnClickListener { handleStartOrNext() }
      }
    collapsedNextButton = collapsedNext

    val expandBtn =
      createHeaderIconButton("⤢", "#94A3B8") {
        AutomationState.setOverlayCollapsed(this, false)
      }

    collapsed.addView(collapsedText)
    collapsed.addView(collapsedNext)
    collapsed.addView(expandBtn)

    expandedContainer = expanded
    collapsedContainer = collapsed
    root.addView(expanded)
    root.addView(collapsed)

    attachDragListener(headerRow, params, root)
    attachDragListener(collapsed, params, root)

    overlayView = root
    windowManager.addView(root, params)
  }

  private fun createHeaderIconButton(
    symbol: String,
    textColorHex: String,
    onClick: () -> Unit,
  ): TextView {
    return TextView(this).apply {
      text = symbol
      setTextColor(Color.parseColor(textColorHex))
      setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
      gravity = Gravity.CENTER
      setPadding(dp(7f), dp(4f), dp(7f), dp(4f))
      layoutParams =
        LinearLayout.LayoutParams(dp(28f), dp(28f)).apply { marginStart = dp(4f) }
      background = roundedRect(Color.parseColor("#1E293B"), 0, 0, dp(8f).toFloat())
      setOnClickListener { onClick() }
    }
  }

  private fun createSecondaryButton(label: String, onClick: () -> Unit): Button {
    return Button(this).apply {
      text = label
      isAllCaps = false
      setTextColor(Color.parseColor("#CBD5E1"))
      setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
      minimumHeight = 0
      minHeight = dp(36f)
      minimumWidth = 0
      setPadding(dp(6f), dp(4f), dp(6f), dp(4f))
      background =
        roundedRect(
          fillColor = Color.parseColor("#1E293B"),
          strokeColor = Color.parseColor("#334155"),
          strokeWidthPx = dp(1f),
          radiusPx = dp(10f).toFloat(),
        )
      setOnClickListener { onClick() }
    }
  }

  @SuppressLint("ClickableViewAccessibility")
  private fun attachDragListener(
    dragHandle: View,
    params: WindowManager.LayoutParams,
    root: View,
  ) {
    val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
    var initialX = 0
    var initialY = 0
    var touchStartX = 0f
    var touchStartY = 0f
    var isDragging = false

    dragHandle.setOnTouchListener { _, event ->
      when (event.actionMasked) {
        MotionEvent.ACTION_DOWN -> {
          initialX = params.x
          initialY = params.y
          touchStartX = event.rawX
          touchStartY = event.rawY
          isDragging = false
          true
        }
        MotionEvent.ACTION_MOVE -> {
          val dx = (event.rawX - touchStartX).toInt()
          val dy = (event.rawY - touchStartY).toInt()
          if (!isDragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
            isDragging = true
          }
          if (isDragging) {
            params.x = (initialX + dx).coerceAtLeast(0)
            params.y = (initialY + dy).coerceAtLeast(0)
            runCatching { windowManager.updateViewLayout(root, params) }
          }
          true
        }
        MotionEvent.ACTION_UP -> {
          if (isDragging) {
            AutomationState.saveOverlayPosition(this, params.x, params.y)
            true
          } else {
            false
          }
        }
        else -> false
      }
    }
  }

  private fun handleStartOrNext() {
    val copied = AutomationState.startOrNext(this)
    val snap = AutomationState.snapshot
    if (copied != null && snap.autoAdvanceSeconds > 0 && snap.status == AutomationStatus.RUNNING) {
      startAutoTicker(snap.autoAdvanceSeconds)
    } else if (snap.status != AutomationStatus.RUNNING) {
      stopAutoTicker()
    }
    if (snap.numbers.isEmpty()) {
      Toast.makeText(this, getString(R.string.queue_empty_toast), Toast.LENGTH_SHORT).show()
    }
    updateUi()
  }

  private fun handlePrevious() {
    AutomationState.previous(this)
    val snap = AutomationState.snapshot
    if (snap.autoAdvanceSeconds > 0 && snap.status == AutomationStatus.RUNNING) {
      startAutoTicker(snap.autoAdvanceSeconds)
    }
    updateUi()
  }

  private fun handleCopyCurrent() {
    val copied = AutomationState.copyCurrent(this)
    if (copied == null) {
      Toast.makeText(this, getString(R.string.queue_empty_toast), Toast.LENGTH_SHORT).show()
    }
    updateUi()
  }

  private fun syncAutoTickerWithState() {
    val snap = AutomationState.snapshot
    if (snap.status == AutomationStatus.RUNNING && snap.autoAdvanceSeconds > 0) {
      if (countdownSecondsRemaining <= 0) {
        startAutoTicker(snap.autoAdvanceSeconds)
      }
    } else {
      stopAutoTicker()
    }
  }

  private fun startAutoTicker(seconds: Int) {
    handler.removeCallbacks(autoTickRunnable)
    countdownSecondsRemaining = seconds
    handler.postDelayed(autoTickRunnable, 1000L)
  }

  private fun stopAutoTicker() {
    handler.removeCallbacks(autoTickRunnable)
    countdownSecondsRemaining = 0
  }

  private fun updateUi() {
    val snap = AutomationState.snapshot
    updateNotification()

    if (overlayView == null) return

    expandedContainer?.visibility = if (snap.isOverlayCollapsed) View.GONE else View.VISIBLE
    collapsedContainer?.visibility = if (snap.isOverlayCollapsed) View.VISIBLE else View.GONE

    val dotColor =
      when (snap.status) {
        AutomationStatus.READY -> Color.parseColor("#38BDF8")
        AutomationStatus.RUNNING -> Color.parseColor("#34D399")
        AutomationStatus.PAUSED -> Color.parseColor("#FBBF24")
        AutomationStatus.COMPLETED -> Color.parseColor("#A78BFA")
      }
    statusDot?.background = roundedRect(dotColor, 0, 0, dp(5f).toFloat())

    statusText?.text =
      if (snap.status == AutomationStatus.RUNNING && countdownSecondsRemaining > 0) {
        "Active • ${countdownSecondsRemaining}s"
      } else {
        snap.status.label
      }

    counterBadge?.text =
      if (snap.numbers.isEmpty()) "0 / 0" else "${snap.currentIndex + 1} / ${snap.numbers.size}"

    numberText?.text = snap.currentNumber ?: getString(R.string.no_numbers_label)

    hintText?.text =
      when {
        snap.numbers.isEmpty() -> getString(R.string.overlay_hint_open_app)
        snap.status == AutomationStatus.COMPLETED -> getString(R.string.overlay_hint_completed)
        snap.lastCopiedNumber == snap.currentNumber && snap.status == AutomationStatus.RUNNING ->
          "Copied • Tap Next for ${snap.nextNumber ?: "finish"}"
        snap.lastCopiedNumber != null -> "Last copied: ${snap.lastCopiedNumber}"
        else -> getString(R.string.overlay_hint_tap_start)
      }

    val primaryColor: Int
    val primaryLabel: String
    when (snap.status) {
      AutomationStatus.READY,
      AutomationStatus.PAUSED -> {
        primaryColor = Color.parseColor("#22D3EE")
        primaryLabel = "▶  Start"
      }
      AutomationStatus.RUNNING -> {
        primaryColor = Color.parseColor("#34D399")
        primaryLabel = if (snap.nextNumber != null) "Next  ▶" else "Finish  ✓"
      }
      AutomationStatus.COMPLETED -> {
        primaryColor = Color.parseColor("#F59E0B")
        primaryLabel = "↻  Restart"
      }
    }

    startButton?.apply {
      text = primaryLabel
      setTextColor(Color.parseColor("#081121"))
      background = roundedRect(primaryColor, 0, 0, dp(12f).toFloat())
      isEnabled = snap.numbers.isNotEmpty()
      alpha = if (snap.numbers.isNotEmpty()) 1f else 0.45f
    }

    prevButton?.isEnabled = snap.numbers.isNotEmpty()
    copyButton?.isEnabled = snap.numbers.isNotEmpty()
    pauseButton?.apply {
      text = if (snap.status == AutomationStatus.RUNNING) "Pause" else "Reset"
      isEnabled = snap.numbers.isNotEmpty()
    }

    val compactValue = snap.currentNumber ?: "Empty"
    collapsedLabel?.text =
      if (snap.numbers.isEmpty()) "Empty" else "#${snap.currentIndex + 1} $compactValue"
    collapsedNextButton?.apply {
      text =
        when (snap.status) {
          AutomationStatus.READY,
          AutomationStatus.PAUSED -> "Start"
          AutomationStatus.RUNNING -> "Next ▶"
          AutomationStatus.COMPLETED -> "Restart"
        }
      background = roundedRect(primaryColor, 0, 0, dp(12f).toFloat())
      isEnabled = snap.numbers.isNotEmpty()
    }
  }

  private fun roundedRect(
    fillColor: Int,
    strokeColor: Int,
    strokeWidthPx: Int,
    radiusPx: Float,
  ): GradientDrawable {
    return GradientDrawable().apply {
      shape = GradientDrawable.RECTANGLE
      setColor(fillColor)
      cornerRadius = radiusPx
      if (strokeWidthPx > 0 && strokeColor != 0) {
        setStroke(strokeWidthPx, strokeColor)
      }
    }
  }

  private fun dp(value: Float): Int {
    return TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value,
        resources.displayMetrics,
      )
      .toInt()
  }

  companion object {
    const val CHANNEL_ID = "floating_controls_channel"
    const val NOTIFICATION_ID = 4041

    const val ACTION_START_NEXT = "com.example.automation.ACTION_START_NEXT"
    const val ACTION_PREVIOUS = "com.example.automation.ACTION_PREVIOUS"
    const val ACTION_COPY_CURRENT = "com.example.automation.ACTION_COPY_CURRENT"
    const val ACTION_PAUSE = "com.example.automation.ACTION_PAUSE"
    const val ACTION_STOP_SERVICE = "com.example.automation.ACTION_STOP_SERVICE"
    const val ACTION_REFRESH = "com.example.automation.ACTION_REFRESH"

    @Volatile private var instance: FloatingOverlayService? = null

    fun isRunning(): Boolean = instance != null

    fun refreshIfRunning() {
      instance?.let { service ->
        Handler(Looper.getMainLooper()).post {
          service.ensureFloatingWidget()
          service.syncAutoTickerWithState()
          service.updateUi()
        }
      }
    }

    fun startOrUpdate(context: Context) {
      val intent = Intent(context, FloatingOverlayService::class.java).apply {
        action = ACTION_REFRESH
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.startForegroundService(intent)
      } else {
        context.startService(intent)
      }
    }

    fun stop(context: Context) {
      context.stopService(Intent(context, FloatingOverlayService::class.java))
    }
  }
}
