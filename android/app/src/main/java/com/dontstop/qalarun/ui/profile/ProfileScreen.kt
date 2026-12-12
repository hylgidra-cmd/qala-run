package com.dontstop.qalarun.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.dontstop.qalarun.data.auth.SessionState
import com.dontstop.qalarun.model.City
import com.dontstop.qalarun.model.Formatters
import com.dontstop.qalarun.model.Nickname
import com.dontstop.qalarun.model.TerritoryColor
import com.dontstop.qalarun.ui.AppLanguage
import com.dontstop.qalarun.ui.components.ErrorText
import com.dontstop.qalarun.ui.components.PrimaryButton
import com.dontstop.qalarun.ui.components.SecondaryButton
import com.dontstop.qalarun.ui.theme.Dimens
import com.dontstop.qalarun.ui.theme.NumberStyle

@Composable
fun ProfileRoute(
    session: SessionState,
    openSubscriptionSignal: Int,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(session) {
        if (session is SessionState.SignedIn) {
            viewModel.load()
        }
    }

    LaunchedEffect(openSubscriptionSignal) {
        if (openSubscriptionSignal > 0 && session is SessionState.SignedIn) {
            viewModel.openSubscription()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = Dimens.ScreenPadding)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = stringResource(R.string.tab_profile),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .padding(top = 14.dp)
                .semantics { heading() },
        )

        if (session !is SessionState.SignedIn) {
            Text(
                text = stringResource(R.string.guest_prompt),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PrimaryButton(stringResource(R.string.action_sign_in), onClick = onSignIn)
            return
        }

        val player = session.player
        val stats = state.me?.stats
        val sub = state.me?.subscription

        // Identity + Stats summary card
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = player.displayName,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "DS-${player.playerId}",
                    style = NumberStyle.Small,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    StatTile(
                        label = stringResource(R.string.stat_rank),
                        value = "#${stats?.cityRank ?: 1}",
                    )
                    StatTile(
                        label = stringResource(R.string.stat_streak),
                        value = "${stats?.streakDays ?: 0}d",
                    )
                    StatTile(
                        label = stringResource(R.string.run_area_label),
                        value = Formatters.area(stats?.soloAreaM2 ?: 0.0),
                    )
                    StatTile(
                        label = stringResource(R.string.run_distance_label),
                        value = Formatters.distance(stats?.totalDistanceM ?: 0.0),
                    )
                }
            }
        }

        // Subscription card (3-day trial / 5,000 daily / 15,999 weekly / 30,999 monthly)
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.sub_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    val statusText = when (sub?.status) {
                        "active" -> "${stringResource(R.string.sub_active)} (${sub.daysLeft}d)"
                        "expired" -> stringResource(R.string.sub_expired)
                        else -> "${stringResource(R.string.sub_trial)} (${sub?.daysLeft ?: 3}d)"
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                TextButton(onClick = viewModel::openSubscription) {
                    Text(stringResource(R.string.sub_manage))
                }
            }
        }

        if (state.error != null) {
            ErrorText(state.error!!)
        }

        // Profile settings: nickname, color, city
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = state.nickname,
                    onValueChange = viewModel::onNickname,
                    label = { Text(stringResource(R.string.nickname_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = stringResource(R.string.territory_color_label),
                    style = MaterialTheme.typography.labelLarge,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(TerritoryColor.entries) { color ->
                        val selected = state.color == color
                        val parsed = Color(android.graphics.Color.parseColor(color.hex))
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(parsed)
                                .then(
                                    if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    else Modifier,
                                )
                                .clickable { viewModel.onColor(color) },
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.city_label),
                    style = MaterialTheme.typography.labelLarge,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(City.entries) { city ->
                        val selected = state.city == city
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                )
                                .clickable { viewModel.onCity(city) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = city.displayName,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                PrimaryButton(
                    text = stringResource(if (state.saving) R.string.saving else R.string.action_save),
                    onClick = viewModel::saveProfile,
                    enabled = Nickname.isValid(state.nickname) && !state.saving,
                )
            }
        }

        // Language switcher (6 languages)
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.language_label),
                    style = MaterialTheme.typography.labelLarge,
                )
                val currentLang = AppLanguage.current()
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AppLanguage.entries) { lang ->
                        val selected = lang == currentLang
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                )
                                .clickable { AppLanguage.select(lang) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = lang.nativeName,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        SecondaryButton(
            text = stringResource(R.string.action_sign_out),
            onClick = onSignOut,
            modifier = Modifier.padding(bottom = 24.dp),
        )
    }

    if (state.showSubscription) {
        SubscriptionDialog(
            activating = state.activatingPlan,
            onActivate = viewModel::activatePlan,
            onDismiss = viewModel::closeSubscription,
        )
    }
}

@Composable
private fun StatTile(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = NumberStyle.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SubscriptionDialog(
    activating: Boolean,
    onActivate: (days: Int, provider: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedDays by remember { mutableIntStateOf(7) }
    var selectedProvider by remember { mutableStateOf("click") }
    val plans = listOf(
        Triple(1, stringResource(R.string.sub_plan_daily), "5 000 UZS"),
        Triple(7, stringResource(R.string.sub_plan_weekly), "15 999 UZS"),
        Triple(30, stringResource(R.string.sub_plan_monthly), "30 999 UZS"),
    )
    val providers = listOf("click" to "Click", "payme" to "Payme", "uzum" to "Uzum")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sub_title), style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                plans.forEach { (days, title, price) ->
                    val selected = selectedDays == days
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedDays = days },
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(title, style = MaterialTheme.typography.titleSmall)
                            Text(price, style = NumberStyle.Medium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    providers.forEach { (id, name) ->
                        val selected = selectedProvider == id
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                )
                                .clickable { selectedProvider = id }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onActivate(selectedDays, selectedProvider) },
                enabled = !activating,
            ) {
                Text(stringResource(if (activating) R.string.saving else R.string.sub_activate))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        },
    )
}
