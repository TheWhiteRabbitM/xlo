package app.xlo.android

import app.xlo.android.domain.saylo.SayLoAvailability
import app.xlo.android.domain.saylo.SayLoGateway

/** A SayLo that says yes to everything. */
open class DemoSayLoGateway : SayLoGateway {
    override fun availability(): SayLoAvailability = SayLoAvailability.Ready("app.saylo.test")

    override fun isStillConnected(sayLoPackage: String) = true

    override fun publishFeed(sayLoPackage: String, feed: ByteArray, current: ByteArray?, photo: ByteArray) = Result.success(Unit)

    override fun canStoreMedia(sayLoPackage: String) = true

    override fun storeMedia(sayLoPackage: String, media: ByteArray) = Result.success(Unit)

    override fun open(sayLoPackage: String) = true
}
