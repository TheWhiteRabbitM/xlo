package io.paritytech.polkadotapp.feature_posts_impl.data.storage

import io.novasama.substrate_sdk_android.extensions.toHexString
import io.paritytech.polkadotapp.common.data.storage.SingleValueStorage
import io.paritytech.polkadotapp.common.data.storage.SingleValueStorageFactory
import io.paritytech.polkadotapp.common.data.storage.preferences.store.PreferencesSingleValueSerializer
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.hexToDataByteArray

private const val KEY = "XloFollowedAccounts"
private const val SEPARATOR = "\n"

fun SingleValueStorageFactory.followStorage(): SingleValueStorage<Set<AccountId>> {
    return preferences(
        key = KEY,
        default = emptySet(),
        serializer = PreferencesSingleValueSerializer.from(
            toString = { accounts -> accounts.joinToString(SEPARATOR) { it.value.toHexString(withPrefix = true) } },
            fromString = { raw -> raw.split(SEPARATOR).filter { it.isNotBlank() }.map { it.hexToDataByteArray() }.toSet() },
        ),
    )
}
