package com.dontstop.qalarun.ui.leaderboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dontstop.qalarun.R
import com.dontstop.qalarun.model.City
import com.dontstop.qalarun.model.Formatters
import com.dontstop.qalarun.ui.components.ErrorText
import com.dontstop.qalarun.ui.theme.Dimens
import com.dontstop.qalarun.ui.theme.NumberStyle

@Composable
fun LeaderboardRoute(
    viewModel: LeaderboardViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = Dimens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.tab_leaderboard),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .padding(top = 14.dp)
                .semantics { heading() },
        )

        // Solo vs Clan tabs + All-time vs Week toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                label = stringResource(R.string.mode_solo),
                selected = state.tab == "solo",
                onClick = { viewModel.selectTab("solo") },
            )
            FilterChip(
                label = stringResource(R.string.mode_clan),
                selected = state.tab == "clan",
                onClick = { viewModel.selectTab("clan") },
            )
            if (state.tab == "solo") {
                FilterChip(
                    label = stringResource(R.string.period_all),
                    selected = state.period == "all",
                    onClick = { viewModel.selectPeriod("all") },
                )
                FilterChip(
                    label = stringResource(R.string.period_week),
                    selected = state.period == "week",
                    onClick = { viewModel.selectPeriod("week") },
                )
            }
        }

        if (state.tab == "solo") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(City.entries) { city ->
                    FilterChip(
                        label = city.displayName,
                        selected = state.city == city,
                        onClick = { viewModel.selectCity(city) },
                    )
                }
            }
        }

        state.myStanding?.takeIf { state.tab == "solo" }?.let { mine ->
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${stringResource(R.string.leaderboard_your_rank)} #${mine.rank}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = Formatters.area(mine.totalAreaM2),
                        style = NumberStyle.Medium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }

        if (state.error != null) {
            ErrorText(state.error!!)
        }

        if (state.loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (state.tab == "clan") {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 20.dp),
            ) {
                itemsIndexed(state.clans, key = { _, item -> item.id }) { idx, clan ->
                    StandingRow(
                        rank = idx + 1,
                        title = "[${clan.tag}] ${clan.name}",
                        subtitle = "${clan.memberCount} ${stringResource(R.string.clan_members_short)}",
                        colorHex = clan.colorHex,
                        areaM2 = clan.areaM2,
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 20.dp),
            ) {
                itemsIndexed(state.players, key = { _, item -> item.userId }) { idx, player ->
                    StandingRow(
                        rank = idx + 1,
                        title = player.displayName,
                        subtitle = "DS-${player.playerId}",
                        colorHex = player.colorHex,
                        areaM2 = player.totalAreaM2,
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = fg)
    }
}

@Composable
private fun StandingRow(
    rank: Int,
    title: String,
    subtitle: String,
    colorHex: String,
    areaM2: Double,
) {
    val dotColor = runCatching { Color(android.graphics.Color.parseColor(colorHex)) }
        .getOrElse { MaterialTheme.colorScheme.primary }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "#$rank",
                style = NumberStyle.Medium,
                color = if (rank <= 3) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Box(
                Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = NumberStyle.Small,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = Formatters.area(areaM2),
                style = NumberStyle.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
