package io.paritytech.polkadotapp.feature_posts_impl.data

import io.paritytech.polkadotapp.common.domain.model.DataByteArray
import io.paritytech.polkadotapp.feature_posts_api.domain.model.MAX_AVATAR_BYTES
import io.paritytech.polkadotapp.feature_posts_api.domain.model.MAX_PROFILE_BIO_CHARS
import io.paritytech.polkadotapp.feature_posts_api.domain.model.MAX_PROFILE_NAME_CHARS
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PROFILE_COVERS
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicProfile
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.FeedProfile

private const val MEDIA_HASH_BYTES = 32

fun PublicProfile.toFeedProfile() = FeedProfile(name.toSafeName(MAX_PROFILE_NAME_CHARS), bio.toSafeLine(MAX_PROFILE_BIO_CHARS), avatar, cover)

// Written by strangers, who could otherwise break the screens or make a name look like somebody else's username.
fun FeedProfile.toProfile(coverPhoto: DataByteArray?) = PublicProfile(
    name = name.toSafeName(MAX_PROFILE_NAME_CHARS),
    bio = bio.toSafeLine(MAX_PROFILE_BIO_CHARS),
    avatar = avatar?.takeIf { it.value.size in 1..MAX_AVATAR_BYTES },
    cover = cover.takeIf { it in 0 until PROFILE_COVERS } ?: 0,
    coverPhoto = coverPhoto?.takeIf { it.value.size == MEDIA_HASH_BYTES },
)
