package app.xlo.android.domain

/** The alerts in the status bar of the phone. */
interface AlertPublisher {
    /** Whether Android lets the app show them. */
    fun isAllowed(): Boolean

    fun show(news: List<XloNotification>)

    fun clear()
}
