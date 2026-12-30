package app.xlo.android.domain.saylo

interface SayLoGateway {
    /** Reads package data from the system: call it off the main thread. */
    fun availability(): SayLoAvailability

    /** Whether SayLo still lists XLo as connected; null when it could not answer. Call it off the main thread. */
    fun isStillConnected(sayLoPackage: String): Boolean?

    /** Asks SayLo to sign and send the feed. Call it off the main thread. */
    fun publishFeed(sayLoPackage: String, feed: ByteArray, current: ByteArray?, photo: ByteArray): Result<Unit>

    /** Whether this SayLo knows how to store the files of public posts. Call it off the main thread. */
    fun canStoreMedia(sayLoPackage: String): Boolean

    /** Asks SayLo to make a file public. It can take minutes: call it off the main thread. */
    fun storeMedia(sayLoPackage: String, media: ByteArray): Result<Unit>

    /** Returns false when Android could not open it. */
    fun open(sayLoPackage: String): Boolean
}

sealed interface SayLoAvailability {
    data object NotInstalled : SayLoAvailability

    /** Another app is using SayLo's package name. */
    data object NotGenuine : SayLoAvailability

    /** Installed, but older than "Sign in with SayLo". */
    data object Outdated : SayLoAvailability

    data class Ready(val sayLoPackage: String) : SayLoAvailability
}
