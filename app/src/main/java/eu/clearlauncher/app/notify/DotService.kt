package eu.clearlauncher.app.notify

import android.app.Notification
import android.app.NotificationManager
import android.os.UserManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import eu.clearlauncher.app.ClearLauncherApp

/**
 * Tells which apps have a notification. Reads only what [NoteInfo] holds, never a title or text, and
 * keeps it in memory only. All calls come on the main thread.
 */
class DotService : NotificationListenerService() {
    private val access get() = (application as ClearLauncherApp).model.notifications
    private val users by lazy { getSystemService(UserManager::class.java) }
    /** As posted, by key; how Android ranks and groups them is added in [publish]. */
    private val notes = LinkedHashMap<String, NoteInfo>()
    private var reading = false

    override fun onListenerConnected() {
        // Android connects on its own after allowing it, a restart or an update.
        if (!access.wanted) return release()
        access.connected(this)
        reading = true
        notes.clear()
        val active = try {
            activeNotifications.orEmpty()
        } catch (e: SecurityException) {
            Log.w(TAG, "Not allowed to look at the notifications", e)
            emptyArray()
        }
        active.forEach { notes[it.key] = it.info() }
        publish(currentRanking)
    }

    override fun onListenerDisconnected() = stopReading()

    override fun onDestroy() {
        stopReading()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification, rankingMap: RankingMap) {
        if (!reading) return
        notes[sbn.key] = sbn.info()
        publish(rankingMap)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification, rankingMap: RankingMap) {
        if (!reading) return
        notes.remove(sbn.key)
        publish(rankingMap)
    }

    override fun onNotificationRankingUpdate(rankingMap: RankingMap) {
        if (!reading) return
        publish(rankingMap)
    }

    /** Lets go of the notifications until they are wanted again. */
    fun release() {
        stopReading()
        try {
            requestUnbind()
        } catch (e: SecurityException) {
            // The access was taken away in this moment: Android disconnects anyway.
            Log.w(TAG, "Already disconnected", e)
        }
    }

    private fun stopReading() {
        // An old service that ends late must not clear the dots of the new one.
        if (!reading) return
        reading = false
        notes.clear()
        access.disconnected()
    }

    private fun publish(ranking: RankingMap?) =
        access.show(dotApps(notes.map { (key, note) -> note.ranked(key, ranking) }, packageName))

    private fun StatusBarNotification.info(): NoteInfo = NoteInfo(
        app = DotKey(packageName, users.getSerialNumberForUser(user)),
        group = groupKey.takeIf { isGroup },
        groupSummary = notification.flags and Notification.FLAG_GROUP_SUMMARY != 0,
        ongoing = isOngoing,
        category = notification.category,
        badge = true,
        badgeSuppressed = false,
        suspended = false,
    )

    private fun NoteInfo.ranked(key: String, map: RankingMap?): NoteInfo {
        val ranking = Ranking()
        if (map == null || !map.getRanking(key, ranking)) return this
        return copy(
            // Android puts single notifications of an app into a group of its own.
            group = ranking.overrideGroupKey ?: group,
            badge = ranking.canShowBadge(),
            badgeSuppressed = ranking.suppressedVisualEffects and NotificationManager.Policy.SUPPRESSED_EFFECT_BADGE != 0,
            suspended = ranking.isSuspended,
        )
    }

    private companion object {
        const val TAG = "DotService"
    }
}
