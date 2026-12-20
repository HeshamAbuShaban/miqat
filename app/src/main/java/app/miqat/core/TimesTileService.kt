package app.miqat.core

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * The Quick Settings tile «مواقيت الصلاة»: one tap from the shade posts the
 * all-times card and never opens the app. Its subtitle shows the next prayer
 * and its clock while the shade is open.
 */
class TimesTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val post = {
            TimesCard.publish(this)
            refreshTile()
        }
        if (isLocked) unlockAndRun(post) else post()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val state = AppStateHolder.state(this)
        val now = System.currentTimeMillis()
        val (y, m, d) = state.cityDate(now)
        val times = state.times(y, m, d)
        val (ty, tm, td) = state.cityTomorrow(now)
        val tomorrow = state.times(ty, tm, td)
        val timers = Timers.of(
            prayerPoints(times, tomorrow.fajr, Prayers.NAMES),
            state.cityHourOfDay(now),
            state.notifications.iqamaMinutes,
            iqamaFor = { state.iqamaMinutesFor(it) },
        )
        tile.label = "مواقيت الصلاة"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val next = timers.nextPrayer
            tile.subtitle = if (next != null) {
                val hour = if (timers.nextIsTomorrow) timers.nextAt - 24.0 else timers.nextAt
                "$next " + NumFmt.hhmm(
                    Prayers.minutesOf(hour),
                    state.display.arabicIndicDigits,
                    state.display.use12h,
                )
            } else {
                "اضغط لعرض مواقيت اليوم"
            }
        }
        tile.state = Tile.STATE_INACTIVE
        tile.updateTile()
    }
}
