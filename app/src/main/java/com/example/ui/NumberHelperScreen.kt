package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.automation.AutomationSnapshot
import com.example.automation.AutomationStatus
import com.example.ui.components.AutomationSettingsSheet
import com.example.ui.components.BatchAddNumbersSheet
import com.example.ui.components.HeroControllerCard
import com.example.ui.components.PermissionBannerCard
import com.example.ui.components.SequenceGeneratorSheet
import com.example.ui.theme.NumberItemStyle
import com.example.ui.theme.StatusActiveGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NumberHelperScreen(
  viewModel: MainViewModel,
  onRequestOverlayPermission: () -> Unit,
  onRequestNotificationPermission: () -> Unit,
) {
  val snapshot by viewModel.automationState.collectAsStateWithLifecycle()
  val permissions by viewModel.permissions.collectAsStateWithLifecycle()
  val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

  val snackbarHostState = remember { SnackbarHostState() }
  var showBatchSheet by remember { mutableStateOf(false) }
  var showSequenceSheet by remember { mutableStateOf(false) }
  var showSettingsSheet by remember { mutableStateOf(false) }

  LaunchedEffect(snackbarMessage) {
    val msg = snackbarMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    viewModel.clearSnackbar()
  }

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    topBar = {
      TopAppBar(
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background
          ),
        title = {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.size(38.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Rounded.Tag,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
            }
            Column {
              Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Box(
                  modifier =
                    Modifier.size(7.dp)
                      .clip(CircleShape)
                      .background(
                        if (snapshot.isOverlayRunning) StatusActiveGreen
                        else MaterialTheme.colorScheme.outline
                      )
                )
                Text(
                  text =
                    if (snapshot.isOverlayRunning) "Floating controls active"
                    else "Floating controls idle",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        },
        actions = {
          IconButton(
            onClick = { showSettingsSheet = true },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("open_settings_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Tune,
              contentDescription = stringResource(R.string.automation_settings_title),
            )
          }
        },
      )
    },
  ) { innerPadding ->
    BoxWithConstraints(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
    ) {
      val isWideLayout = maxWidth >= 720.dp

      val handleToggleOverlay = {
        val toggled = viewModel.toggleOverlayService()
        if (!toggled) {
          onRequestOverlayPermission()
        }
      }

      val handlePauseOrReset = {
        if (snapshot.status == AutomationStatus.RUNNING) {
          viewModel.pause()
        } else {
          viewModel.resetProgress()
        }
      }

      if (isWideLayout) {
        Row(
          modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
          Column(
            modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            PermissionBannerCard(
              needsOverlay = !permissions.canDrawOverlays,
              needsNotifications = !permissions.notificationsGranted,
              onRequestOverlay = onRequestOverlayPermission,
              onRequestNotifications = onRequestNotificationPermission,
            )
            HeroControllerCard(
              snapshot = snapshot,
              onToggleOverlay = handleToggleOverlay,
              onStartOrNext = { viewModel.startOrNext() },
              onPrevious = { viewModel.previous() },
              onCopyCurrent = { viewModel.copyCurrent() },
              onPauseOrReset = handlePauseOrReset,
            )
          }

          Column(modifier = Modifier.weight(1.15f).fillMaxHeight()) {
            QueueHeaderBar(
              count = snapshot.numbers.size,
              onAddBatch = { showBatchSheet = true },
              onOpenSequence = { showSequenceSheet = true },
              onClear = { viewModel.clearQueue() },
            )
            Spacer(Modifier.height(10.dp))
            LazyColumn(
              modifier = Modifier.fillMaxSize(),
              verticalArrangement = Arrangement.spacedBy(8.dp),
              contentPadding = PaddingValues(bottom = 24.dp),
            ) {
              if (snapshot.numbers.isEmpty()) {
                item {
                  EmptyQueueCard(
                    onAddBatch = { showBatchSheet = true },
                    onQuickSequence = {
                      viewModel.generateSequence(
                        start = 1L,
                        count = 20,
                        step = 1L,
                        padLength = 0,
                        prefix = "",
                        suffix = "",
                        replaceExisting = true,
                      )
                    },
                  )
                }
              } else {
                itemsIndexed(
                  items = snapshot.numbers,
                  key = { idx, item -> "$idx-$item" },
                ) { index, number ->
                  QueueNumberRow(
                    index = index,
                    totalCount = snapshot.numbers.size,
                    number = number,
                    snapshot = snapshot,
                    onClick = { viewModel.jumpAndCopy(index) },
                    onMoveUp = { viewModel.moveNumberUp(index) },
                    onMoveDown = { viewModel.moveNumberDown(index) },
                    onDelete = { viewModel.removeNumberAt(index) },
                  )
                }
              }
            }
          }
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          if (!permissions.canDrawOverlays || !permissions.notificationsGranted) {
            item(key = "permissions_banner") {
              PermissionBannerCard(
                needsOverlay = !permissions.canDrawOverlays,
                needsNotifications = !permissions.notificationsGranted,
                onRequestOverlay = onRequestOverlayPermission,
                onRequestNotifications = onRequestNotificationPermission,
                modifier = Modifier.widthIn(max = 600.dp),
              )
            }
          }

          item(key = "hero_controller") {
            HeroControllerCard(
              snapshot = snapshot,
              onToggleOverlay = handleToggleOverlay,
              onStartOrNext = { viewModel.startOrNext() },
              onPrevious = { viewModel.previous() },
              onCopyCurrent = { viewModel.copyCurrent() },
              onPauseOrReset = handlePauseOrReset,
              modifier = Modifier.widthIn(max = 600.dp),
            )
          }

          item(key = "queue_header") {
            QueueHeaderBar(
              count = snapshot.numbers.size,
              onAddBatch = { showBatchSheet = true },
              onOpenSequence = { showSequenceSheet = true },
              onClear = { viewModel.clearQueue() },
              modifier = Modifier.widthIn(max = 600.dp),
            )
          }

          if (snapshot.numbers.isEmpty()) {
            item(key = "empty_queue") {
              EmptyQueueCard(
                onAddBatch = { showBatchSheet = true },
                onQuickSequence = {
                  viewModel.generateSequence(
                    start = 1L,
                    count = 20,
                    step = 1L,
                    padLength = 0,
                    prefix = "",
                    suffix = "",
                    replaceExisting = true,
                  )
                },
                modifier = Modifier.widthIn(max = 600.dp),
              )
            }
          } else {
            itemsIndexed(
              items = snapshot.numbers,
              key = { idx, item -> "$idx-$item" },
            ) { index, number ->
              QueueNumberRow(
                index = index,
                totalCount = snapshot.numbers.size,
                number = number,
                snapshot = snapshot,
                onClick = { viewModel.jumpAndCopy(index) },
                onMoveUp = { viewModel.moveNumberUp(index) },
                onMoveDown = { viewModel.moveNumberDown(index) },
                onDelete = { viewModel.removeNumberAt(index) },
                modifier = Modifier.widthIn(max = 600.dp),
              )
            }
          }

          item(key = "bottom_spacer") {
            Spacer(Modifier.height(16.dp))
          }
        }
      }
    }
  }

  if (showBatchSheet) {
    BatchAddNumbersSheet(
      onDismiss = { showBatchSheet = false },
      onConfirm = { raw, replace -> viewModel.addBatchNumbers(raw, replace) },
    )
  }

  if (showSequenceSheet) {
    SequenceGeneratorSheet(
      onDismiss = { showSequenceSheet = false },
      onGenerate = { start, count, step, pad, prefix, suffix, replace ->
        viewModel.generateSequence(
          start = start,
          count = count,
          step = step,
          padLength = pad,
          prefix = prefix,
          suffix = suffix,
          replaceExisting = replace,
        )
      },
    )
  }

  if (showSettingsSheet) {
    AutomationSettingsSheet(
      snapshot = snapshot,
      onDismiss = { showSettingsSheet = false },
      onSelectAutoAdvance = { viewModel.setAutoAdvanceSeconds(it) },
      onToggleLoop = { viewModel.setLoopQueue(it) },
      onToggleCollapsedOverlay = { viewModel.setOverlayCollapsed(it) },
    )
  }
}

@Composable
private fun QueueHeaderBar(
  count: Int,
  onAddBatch: () -> Unit,
  onOpenSequence: () -> Unit,
  onClear: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.FormatListNumbered,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = "Number Queue ($count)",
          style = MaterialTheme.typography.titleLarge,
        )
      }

      AnimatedVisibility(visible = count > 0, enter = fadeIn(), exit = fadeOut()) {
        TextButton(
          onClick = onClear,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("clear_queue_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.DeleteSweep,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(4.dp))
          Text("Clear")
        }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      FilledTonalButton(
        onClick = onAddBatch,
        modifier = Modifier.weight(1f).height(48.dp).testTag("add_numbers_button"),
        shape = RoundedCornerShape(14.dp),
      ) {
        Icon(imageVector = Icons.Rounded.Add, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text("Add / Paste")
      }
      OutlinedButton(
        onClick = onOpenSequence,
        modifier = Modifier.weight(1f).height(48.dp).testTag("open_sequence_button"),
        shape = RoundedCornerShape(14.dp),
      ) {
        Icon(imageVector = Icons.Rounded.AutoAwesome, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text("Sequence")
      }
    }
  }
}

@Composable
private fun QueueNumberRow(
  index: Int,
  totalCount: Int,
  number: String,
  snapshot: AutomationSnapshot,
  onClick: () -> Unit,
  onMoveUp: () -> Unit,
  onMoveDown: () -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isCurrent = index == snapshot.currentIndex
  val isCompletedItem =
    snapshot.status == AutomationStatus.COMPLETED ||
      (snapshot.copiedCount > 0 && index < snapshot.currentIndex)

  val containerColor =
    if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
    else MaterialTheme.colorScheme.surfaceContainer

  val border =
    if (isCurrent) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
    else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))

  Surface(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(16.dp))
        .clickable(onClick = onClick)
        .testTag("queue_item_$index"),
    color = containerColor,
    shape = RoundedCornerShape(16.dp),
    border = border,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Surface(
        color =
          if (isCurrent) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.widthIn(min = 38.dp),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
          Text(
            text = "#${index + 1}",
            style = MaterialTheme.typography.labelSmall,
            color =
              if (isCurrent) MaterialTheme.colorScheme.onPrimary
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = number,
          style = NumberItemStyle,
          color =
            if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (isCurrent) {
          Text(
            text = "Current • Tap to copy",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }

      if (isCompletedItem && !isCurrent) {
        Icon(
          imageVector = Icons.Rounded.CheckCircle,
          contentDescription = "Already processed",
          tint = StatusActiveGreen,
          modifier = Modifier.size(18.dp),
        )
      }

      IconButton(
        onClick = onMoveUp,
        enabled = index > 0,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("move_up_$index"),
      ) {
        Icon(
          imageVector = Icons.Rounded.ArrowUpward,
          contentDescription = "Move number up",
          modifier = Modifier.size(18.dp),
        )
      }

      IconButton(
        onClick = onMoveDown,
        enabled = index < totalCount - 1,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("move_down_$index"),
      ) {
        Icon(
          imageVector = Icons.Rounded.ArrowDownward,
          contentDescription = "Move number down",
          modifier = Modifier.size(18.dp),
        )
      }

      IconButton(
        onClick = onDelete,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("delete_item_$index"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Close,
          contentDescription = "Remove number",
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@Composable
private fun EmptyQueueCard(
  onAddBatch: () -> Unit,
  onQuickSequence: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = CircleShape,
        modifier = Modifier.size(56.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Rounded.FormatListNumbered,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(28.dp),
          )
        }
      }

      Text(
        text = "Your Number Queue is Empty",
        style = MaterialTheme.typography.titleMedium,
      )
      Text(
        text = "Paste a batch of numbers or generate a numbered sequence to start floating copy automation.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
          onClick = onQuickSequence,
          modifier = Modifier.weight(1f).height(48.dp).testTag("empty_quick_sequence_button"),
        ) {
          Text("Generate 1–20")
        }
        OutlinedButton(
          onClick = onAddBatch,
          modifier = Modifier.weight(1f).height(48.dp).testTag("empty_paste_button"),
        ) {
          Text("Paste List")
        }
      }
    }
  }
}
