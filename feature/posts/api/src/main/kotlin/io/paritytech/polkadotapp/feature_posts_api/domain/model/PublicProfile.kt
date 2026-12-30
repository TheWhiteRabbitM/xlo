package io.paritytech.polkadotapp.feature_posts_api.domain.model

import io.paritytech.polkadotapp.common.domain.model.DataByteArray

const val MAX_PROFILE_NAME_CHARS = 50
const val MAX_PROFILE_BIO_CHARS = 160
const val MAX_AVATAR_BYTES = 2_000
const val PROFILE_COVERS = 6

/**
 * Written freely by its author: only the username proves who somebody is. An empty [name] means none was chosen.
 * [coverPhoto] is the hash of a file that the network forgets after about two weeks: without it [cover] is shown.
 */
data class PublicProfile(
    val name: String,
    val bio: String,
    val avatar: DataByteArray?,
    val cover: Int,
    val coverPhoto: DataByteArray?,
) {
    companion object {
        val EMPTY = PublicProfile(name = "", bio = "", avatar = null, cover = 0, coverPhoto = null)
    }
}

class Changed<out T>(val value: T)

/** What the user changed of their profile: null for what they left alone. */
data class ProfileChanges(
    val name: String?,
    val bio: String?,
    val avatar: Changed<DataByteArray?>?,
    val cover: Int?,
    val coverPhoto: Changed<DataByteArray?>?,
) {
    fun appliedTo(profile: PublicProfile) = PublicProfile(
        name = name ?: profile.name,
        bio = bio ?: profile.bio,
        avatar = if (avatar == null) profile.avatar else avatar.value,
        cover = cover ?: profile.cover,
        coverPhoto = if (coverPhoto == null) profile.coverPhoto else coverPhoto.value,
    )

    companion object {
        val NONE = ProfileChanges(name = null, bio = null, avatar = null, cover = null, coverPhoto = null)
    }
}
