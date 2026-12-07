package app.unlimitedmessaging.android.ui.screens

import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.unlimitedmessaging.android.R
import app.unlimitedmessaging.android.data.ActivityEntry
import app.unlimitedmessaging.android.data.Direction
import app.unlimitedmessaging.android.data.EntryStatus
import app.unlimitedmessaging.android.sim.SimCard
import app.unlimitedmessaging.android.ui.components.UmCard
import app.unlimitedmessaging.android.ui.theme.LocalUmColors

/**
 * Every message the phone keeps in its local activity list (the last 200),
 * newest first, rendered like the home screen's card. Back returns home.
 */
@Composable
fun ActivityScreen(activity: List<ActivityEntry>, sims: List<SimCard>, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val back = stringResource(R.string.action_back)
                Surface(
                    onClick = onBack,
                    color = Color.Transparent,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.size(48.dp).semantics { contentDescription = back },
                ) {
                    Text(
                        "←",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.wrapContentSize(Alignment.Center),
                    )
                }
                SectionTitle(stringResource(R.string.activity_title), Modifier.weight(1f))
                if (activity.isNotEmpty()) {
                    Text(
                        activity.size.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        color = LocalUmColors.current.muted,
                    )
                }
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.Top,
            ) {
                if (activity.isEmpty()) {
                    item {
                        UmCard {
                            Text(
                                stringResource(R.string.activity_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = LocalUmColors.current.muted,
                            )
                        }
                    }
                }
                itemsIndexed(activity, key = { _, entry -> entry.id }) { index, entry ->
                    Column(Modifier.padding(horizontal = 4.dp)) {
                        if (index > 0) HorizontalDivider(Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.outline)
                        ActivityRow(entry, sims)
                    }
                }
            }
        }
    }
}

@Composable
internal fun ActivityRow(entry: ActivityEntry, sims: List<SimCard>) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val arrow = if (entry.direction == Direction.OUTGOING) "↑" else "↓"
            Text(
                "$arrow ${entry.address}",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Pill(stringResource(entry.status.labelRes()), entry.status.color())
        }
        Spacer(Modifier.height(4.dp))
        Text(
            entry.preview,
            style = MaterialTheme.typography.bodyMedium,
            color = LocalUmColors.current.textSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        val sim = sims.firstOrNull { it.subscriptionId == entry.subscriptionId }
        val details = listOfNotNull(
            DateUtils.getRelativeTimeSpanString(entry.updatedAt).toString(),
            sim?.let { simLabel(it) },
            entry.errorCode,
        ).joinToString(" · ")
        Spacer(Modifier.height(4.dp))
        Text(details, style = MaterialTheme.typography.labelSmall, color = LocalUmColors.current.muted)
    }
}

private fun EntryStatus.labelRes(): Int = when (this) {
    EntryStatus.SENDING -> R.string.status_sending
    EntryStatus.SENT -> R.string.status_sent
    EntryStatus.DELIVERED -> R.string.status_delivered
    EntryStatus.UNDELIVERABLE -> R.string.status_undeliverable
    EntryStatus.FAILED -> R.string.status_failed
    EntryStatus.RECEIVED -> R.string.status_received
    EntryStatus.FORWARDED -> R.string.status_forwarded
}

@Composable
private fun EntryStatus.color(): Color = when (this) {
    EntryStatus.FAILED, EntryStatus.UNDELIVERABLE -> MaterialTheme.colorScheme.error
    EntryStatus.DELIVERED, EntryStatus.FORWARDED, EntryStatus.SENT -> LocalUmColors.current.success
    else -> LocalUmColors.current.muted
}
