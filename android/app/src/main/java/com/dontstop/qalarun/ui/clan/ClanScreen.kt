package com.dontstop.qalarun.ui.clan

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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dontstop.qalarun.R
import com.dontstop.qalarun.data.auth.SessionState
import com.dontstop.qalarun.model.Formatters
import com.dontstop.qalarun.ui.components.ErrorText
import com.dontstop.qalarun.ui.components.PrimaryButton
import com.dontstop.qalarun.ui.components.SecondaryButton
import com.dontstop.qalarun.ui.theme.Dimens
import com.dontstop.qalarun.ui.theme.NumberStyle

@Composable
fun ClanRoute(
    session: SessionState,
    onSignIn: () -> Unit,
    viewModel: ClanViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(session) {
        if (session is SessionState.SignedIn) {
            viewModel.load()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = Dimens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.tab_clan),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
            if (session is SessionState.SignedIn) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TabPill(
                        label = stringResource(R.string.tab_clan),
                        selected = state.subTab == "clan",
                        onClick = { viewModel.selectSubTab("clan") },
                    )
                    TabPill(
                        label = stringResource(R.string.chat_title),
                        selected = state.subTab == "chat",
                        onClick = { viewModel.selectSubTab("chat") },
                    )
                }
            }
        }

        if (session !is SessionState.SignedIn) {
            Column(
                modifier = Modifier.padding(top = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.guest_prompt),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PrimaryButton(stringResource(R.string.action_sign_in), onClick = onSignIn)
            }
            return
        }

        if (state.error != null) {
            ErrorText(state.error!!)
        }

        if (state.subTab == "chat") {
            ChatSection(state = state, viewModel = viewModel)
        } else if (state.loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (state.clan != null) {
            val clan = state.clan!!
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "[${clan.tag}] ${clan.name}",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "#${clan.rank} • ${Formatters.area(clan.areaM2)}",
                                style = NumberStyle.Medium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            clan.inviteCode?.let { code ->
                                Text(
                                    text = "${stringResource(R.string.clan_code_label)}: $code",
                                    style = NumberStyle.Small,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                clan.members.forEach { member ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(member.displayName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "DS-${member.playerId} • ${member.role}",
                                    style = NumberStyle.Small,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = Formatters.area(member.weekAreaM2),
                                style = NumberStyle.Small,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                SecondaryButton(
                    text = stringResource(R.string.clan_leave),
                    onClick = viewModel::leaveClan,
                    enabled = !state.busy,
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(R.string.clan_join_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        OutlinedTextField(
                            value = state.joinCode,
                            onValueChange = viewModel::onJoinCode,
                            label = { Text(stringResource(R.string.clan_code_label)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        PrimaryButton(
                            text = stringResource(R.string.clan_join_action),
                            onClick = viewModel::joinClan,
                            enabled = state.joinCode.length == 6 && !state.busy,
                        )
                    }
                }

                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(R.string.clan_create_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        OutlinedTextField(
                            value = state.createName,
                            onValueChange = viewModel::onCreateName,
                            label = { Text(stringResource(R.string.clan_name_label)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = state.createTag,
                            onValueChange = viewModel::onCreateTag,
                            label = { Text(stringResource(R.string.clan_tag_label)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        SecondaryButton(
                            text = stringResource(R.string.clan_create_action),
                            onClick = viewModel::createClan,
                            enabled = state.createName.trim().length >= 3 && state.createTag.length >= 2 && !state.busy,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatSection(state: ClanUiState, viewModel: ClanViewModel) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TabPill(
                    label = stringResource(R.string.chat_city),
                    selected = state.chatChannel == "global",
                    onClick = { viewModel.selectChatChannel("global") },
                )
                if (state.clan != null) {
                    TabPill(
                        label = state.clan.tag,
                        selected = state.chatChannel == "clan",
                        onClick = { viewModel.selectChatChannel("clan") },
                    )
                }
            }
            TextButton(onClick = viewModel::loadChat) {
                Text(stringResource(R.string.action_refresh))
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 4.dp),
        ) {
            items(state.messages, key = { it.id }) { msg ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = msg.sender.displayName,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = msg.content,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = state.draftMessage,
                onValueChange = viewModel::onDraftMessage,
                placeholder = { Text(stringResource(R.string.chat_placeholder)) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = viewModel::sendMessage,
                enabled = state.draftMessage.isNotBlank() && !state.busy,
            ) {
                Text(stringResource(R.string.chat_send))
            }
        }
    }
}

@Composable
private fun TabPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = fg)
    }
}
