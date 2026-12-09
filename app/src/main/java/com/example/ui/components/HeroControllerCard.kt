package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.automation.AutomationSnapshot
import com.example.automation.AutomationStatus
import com.example.ui.theme.CyanPrimaryDark
import com.example.ui.theme.HudNavyCard
import com.example.ui.theme.HudNavySurface
import com.example.ui.theme.NumberHeroStyle
import com.example.ui.theme.StatusActiveGreen
import com.example.ui.theme.StatusDoneViolet
import com.example.ui.theme.StatusPausedAmber

@Composable
fun PermissionBannerCard(
  needsOverlay: Boolean,
  needsNotifications: Boolean,
  onRequestOverlay: () -> Unit,
  onRequestNotifications: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (!needsOverlay && !needsNotifications) return

  Card(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    colors =
      CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
      ),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (needsOverlay) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Layers,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.tertiary,
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.overlay_permission_title),
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = stringResource(R.string.overlay_permission_desc),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Button(
            onClick = onRequestOverlay,
            modifier = Modifier.height(48.dp).testTag("grant_overlay_button"),
          ) {
            Text(stringResource(R.string.overlay_permission_cta))
          }
        }
      }

      if (needsNotifications) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.NotificationsActive,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.tertiary,
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.notif_permission_title),
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = stringResource(R.string.notif_permission_desc),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          FilledTonalButton(
            onClick = onRequestNotifications,
            modifier = Modifier.height(48.dp).testTag("grant_notifications_button"),
          ) {
            Text(stringResource(R.string.notif_permission_cta))
          }
        }
      }
    }
  }
}

@Composable
fun HeroControllerCard(
  snapshot: AutomationSnapshot,
  onToggleOverlay: () -> Unit,
  onStartOrNext: () -> Unit,
  onPrevious: () -> Unit,
  onCopyCurrent: () -> Unit,
  onPauseOrReset: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val statusColor by
    animateColorAsState(
      targetValue =
        when (snapshot.status) {
          AutomationStatus.READY -> CyanPrimaryDark
          AutomationStatus.RUNNING -> StatusActiveGreen
          AutomationStatus.PAUSED -> StatusPausedAmber
          AutomationStatus.COMPLETED -> StatusDoneViolet
        },
      label = "status_color",
    )

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(24.dp),
    tonalElevation = 6.dp,
    border = BorderStroke(1.dp, CyanPrimaryDark.copy(alpha = 0.28f)),
  ) {
    Column(
      modifier =
        Modifier.background(
            Brush.linearGradient(
              colors = listOf(HudNavySurface, HudNavyCard, Color(0xFF0E2942))
            )
          )
          .padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Status header row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          color = statusColor.copy(alpha = 0.16f),
          shape = RoundedCornerShape(999.dp),
          border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f)),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Box(
              modifier = Modifier.size(8.dp).clip(CircleShape).background(statusColor)
            )
            Text(
              text =
                if (snapshot.autoAdvanceSeconds > 0) {
                  "${snapshot.status.label} • Auto ${snapshot.autoAdvanceSeconds}s"
                } else {
                  snapshot.status.label
                },
              style = MaterialTheme.typography.labelSmall,
              color = Color.White,
            )
          }
        }

        Text(
          text =
            if (snapshot.numbers.isEmpty()) "0 / 0"
            else "${snapshot.currentIndex + 1} of ${snapshot.numbers.size}  •  Copied ${snapshot.copiedCount}",
          style = MaterialTheme.typography.labelSmall,
          color = Color(0xFF9FB3C8),
        )
      }

      // Current number display box
      Surface(
        color = Color(0xFF0A1324),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Color(0xFF233554)),
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = snapshot.currentNumber != null, onClick = onCopyCurrent)
            .testTag("hero_current_number_box"),
      ) {
        Column(
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text =
                when {
                  snapshot.numbers.isEmpty() -> "QUEUE EMPTY"
                  snapshot.status == AutomationStatus.COMPLETED -> "FINISHED QUEUE"
                  else -> "CURRENT NUMBER"
                },
              style = MaterialTheme.typography.labelSmall,
              color = CyanPrimaryDark,
            )
            if (snapshot.currentNumber != null) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.ContentCopy,
                  contentDescription = "Copy current number",
                  tint = Color(0xFF9FB3C8),
                  modifier = Modifier.size(14.dp),
                )
                Text(
                  text = "Tap to copy",
                  style = MaterialTheme.typography.labelSmall,
                  color = Color(0xFF9FB3C8),
                )
              }
            }
          }

          Text(
            text = snapshot.currentNumber ?: "—",
            style = NumberHeroStyle,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text =
                snapshot.nextNumber?.let { "Next up: $it" }
                  ?: if (snapshot.numbers.isEmpty()) "Add numbers below to begin"
                  else "Last item in queue",
              style = MaterialTheme.typography.bodyMedium,
              color = Color(0xFF9FB3C8),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (snapshot.lastCopiedNumber != null) {
              Text(
                text = "Clipboard: ${snapshot.lastCopiedNumber}",
                style = MaterialTheme.typography.labelSmall,
                color = StatusActiveGreen,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      LinearProgressIndicator(
        progress = { snapshot.progressFraction },
        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp)),
        color = statusColor,
        trackColor = Color(0xFF1E293B),
        strokeCap = StrokeCap.Round,
      )

      // Floating overlay launch / stop button
      Button(
        onClick = onToggleOverlay,
        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("toggle_floating_overlay_button"),
        shape = RoundedCornerShape(16.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor =
              if (snapshot.isOverlayRunning) Color(0xFFEF4444) else CyanPrimaryDark,
            contentColor =
              if (snapshot.isOverlayRunning) Color.White else Color(0xFF06131F),
          ),
      ) {
        Icon(
          imageVector =
            if (snapshot.isOverlayRunning) Icons.Rounded.StopCircle else Icons.Rounded.Layers,
          contentDescription = null,
        )
        Spacer(Modifier.width(8.dp))
        Text(
          text =
            if (snapshot.isOverlayRunning) stringResource(R.string.stop_overlay_cta)
            else stringResource(R.string.launch_overlay_cta),
          style = MaterialTheme.typography.labelLarge,
        )
      }

      // Direct in-app Start / Next / Prev / Copy / Pause controls
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedButton(
          onClick = onPrevious,
          enabled = snapshot.numbers.isNotEmpty(),
          modifier = Modifier.height(48.dp).testTag("in_app_prev_button"),
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, Color(0xFF334155)),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.NavigateBefore,
            contentDescription = stringResource(R.string.action_prev),
          )
        }

        Button(
          onClick = onStartOrNext,
          enabled = snapshot.numbers.isNotEmpty(),
          modifier = Modifier.weight(1f).height(48.dp).testTag("in_app_start_next_button"),
          shape = RoundedCornerShape(14.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor =
                when (snapshot.status) {
                  AutomationStatus.RUNNING -> StatusActiveGreen
                  AutomationStatus.COMPLETED -> StatusPausedAmber
                  else -> Color(0xFFE2E8F0)
                },
              contentColor = Color(0xFF081121),
            ),
        ) {
          Icon(
            imageVector =
              when (snapshot.status) {
                AutomationStatus.RUNNING -> Icons.AutoMirrored.Rounded.NavigateNext
                AutomationStatus.COMPLETED -> Icons.Rounded.Refresh
                else -> Icons.Rounded.PlayArrow
              },
            contentDescription = null,
          )
          Spacer(Modifier.width(6.dp))
          Text(
            text =
              when (snapshot.status) {
                AutomationStatus.READY,
                AutomationStatus.PAUSED -> stringResource(R.string.action_start)
                AutomationStatus.RUNNING -> stringResource(R.string.action_next)
                AutomationStatus.COMPLETED -> stringResource(R.string.action_restart)
              },
            style = MaterialTheme.typography.labelLarge,
          )
        }

        OutlinedButton(
          onClick = onPauseOrReset,
          enabled = snapshot.numbers.isNotEmpty(),
          modifier = Modifier.height(48.dp).testTag("in_app_pause_reset_button"),
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, Color(0xFF334155)),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
        ) {
          Icon(
            imageVector =
              if (snapshot.status == AutomationStatus.RUNNING) Icons.Rounded.Pause
              else Icons.Rounded.RestartAlt,
            contentDescription =
              if (snapshot.status == AutomationStatus.RUNNING) stringResource(R.string.action_pause)
              else stringResource(R.string.action_reset),
          )
        }
      }
    }
  }
}
