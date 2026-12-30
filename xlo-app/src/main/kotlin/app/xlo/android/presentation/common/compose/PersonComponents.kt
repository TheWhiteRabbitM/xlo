package app.xlo.android.presentation.common.compose

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.xlo.android.presentation.common.AuthorUiModel
import io.paritytech.polkadotapp.design.components.avatar.PolkadotAvatar
import io.paritytech.polkadotapp.design.components.spacer.HorizontalSpacer
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.common.R as RCommon

@Immutable
data class PersonUiModel(val author: AuthorUiModel, val isFollowed: Boolean)

@Composable
fun PersonRow(person: PersonUiModel, onClick: () -> Unit, onFollowToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = PolkadotTheme.spacings.mediumIncreased, vertical = PolkadotTheme.spacings.medium)
    ) {
        PolkadotAvatar(model = person.author.avatar, modifier = Modifier.size(40.dp).silent())
        HorizontalSpacer { small }
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    NovaText(
                        text = person.author.name,
                        style = PolkadotTheme.typography.body.large.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                    )
                    NovaText(
                        text = person.author.handle,
                        style = PolkadotTheme.typography.body.medium,
                        color = PolkadotTheme.colors.fg.secondary,
                        maxLines = 1,
                    )
                }
                FollowButton(person.isFollowed, onFollowToggle)
            }
        }
    }
}

@Composable
fun FollowButton(isFollowed: Boolean, onClick: () -> Unit) {
    if (isFollowed) {
        XloOutlinedButton(stringResource(RCommon.string.xlo_unfollow), onClick)
    } else {
        XloButton(stringResource(RCommon.string.xlo_follow), enabled = true, loading = false, onClick)
    }
}

@Composable
fun FollowingCount(count: Int) {
    Row {
        NovaText(text = count.toString(), style = PolkadotTheme.typography.body.medium.copy(fontWeight = FontWeight.Bold))
        HorizontalSpacer { extraSmall }
        NovaText(
            text = stringResource(RCommon.string.xlo_following_count),
            style = PolkadotTheme.typography.body.medium,
            color = PolkadotTheme.colors.fg.secondary,
        )
    }
}
