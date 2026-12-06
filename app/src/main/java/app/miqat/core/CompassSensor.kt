package app.miqat.core

import android.content.Context
import android.hardware.GeomagneticField
import android.view.Surface
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The compass (S4) — a REAL heading, not a number.
 *
 * The screen's job is to point: the phone's own magnetometer gives the
 * magnetic heading, the local magnetic declination turns it into a TRUE north
 * heading (the qibla bearing is a true-north bearing), and the qibla needle is
 * the difference between the two. A low-pass filter keeps it steady, and a
 * three-degree lock is the moment of alignment the user feels.
 *
 * On a device without a magnetometer (or an emulator) the compass says so
 * plainly instead of pretending — the qibla bearing and the distance are still
 * exact.
 */
class CompassSensor(private val context: Context) : SensorEventListener {

    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val accelerometer: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val magnetometer: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    /** True when the device can actually sense a heading. */
    val available: Boolean
        get() = sensorManager != null && accelerometer != null && magnetometer != null

    private val gravity = FloatArray(3)
    private val geomagnetic = FloatArray(3)
    private var hasGravity = false
    private var hasGeomagnetic = false

    /** The smoothed true-north heading, in degrees (0 = north). */
    var heading: Float = 0f
        private set

    /**
     * The magnetometer's accuracy, straight from the platform
     * ([SensorManager.SENSOR_STATUS_*]). The UI owes the user a calibration
     * notice when this is LOW/UNRELIABLE instead of a confident needle.
     */
    var accuracy: Int = SensorManager.SENSOR_STATUS_UNRELIABLE
        private set

    private var hasAccuracyEvent = false
    private var hasHeading = false
    private var declinationFix: Fix? = null
    private var declinationValue: Float = 0f

    private var started = false

    /** Called with the new true-north heading whenever it changes. */
    var onHeading: ((Float) -> Unit)? = null

    fun start() {
        if (started || !available) return
        started = true
        sensorManager?.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI)
        sensorManager?.registerListener(this, magnetometer, SensorManager.SENSOR_DELAY_UI)
    }

    fun stop() {
        if (!started) return
        started = false
        sensorManager?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null) return
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                System.arraycopy(event.values, 0, gravity, 0, 3)
                hasGravity = true
            }
            Sensor.TYPE_MAGNETIC_FIELD -> {
                System.arraycopy(event.values, 0, geomagnetic, 0, 3)
                hasGeomagnetic = true
            }
        }
        if (!hasGravity || !hasGeomagnetic) return

        val rotation = FloatArray(9)
        if (!SensorManager.getRotationMatrix(rotation, null, gravity, geomagnetic)) return
        // remap the device frame to the SCREEN frame: in landscape a raw
        // orientation is 90°/180° off and the needle points confidently wrong
        val (ax, ay) = when (displayRotation()) {
            Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
            Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
            Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
            else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
        }
        val screen = FloatArray(9)
        if (!SensorManager.remapCoordinateSystem(rotation, ax, ay, screen)) return
        val orientation = FloatArray(3)
        SensorManager.getOrientation(screen, orientation)

        // the magnetic azimuth, then the local declination → true north
        val magnetic = Math.toDegrees(orientation[0].toDouble()).toFloat()
        val declination = declinationDegrees()
        val trueNorth = (magnetic + declination + 360f) % 360f

        // an unreliable magnetometer (metal nearby, uncalibrated) is not a
        // heading; keep the last good one rather than pointing confidently
        if (hasHeading && hasAccuracyEvent &&
            accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE
        ) return

        heading = smooth(heading, trueNorth)
        onHeading?.invoke(heading)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        if (sensor?.type == Sensor.TYPE_MAGNETIC_FIELD) {
            this.accuracy = accuracy
            hasAccuracyEvent = true
        }
    }

    /** The display's rotation (the sensor frame follows the screen). */
    @Suppress("DEPRECATION")
    private fun displayRotation(): Int =
        (context.getSystemService(Context.WINDOW_SERVICE) as? android.view.WindowManager)
            ?.defaultDisplay?.rotation ?: Surface.ROTATION_0

    /** The local magnetic declination (true north − magnetic north). */
    fun declinationDegrees(): Float {
        val fix = lastFix ?: return 0f
        // GeomagneticField is expensive; cache it per fix (not per sensor event)
        if (fix == declinationFix) return declinationValue
        val field = GeomagneticField(
            fix.latitude.toFloat(), fix.longitude.toFloat(), fix.altitude.toFloat(),
            System.currentTimeMillis(),
        )
        declinationFix = fix
        declinationValue = field.declination
        return declinationValue
    }

    /** The city the fix belongs to (set by the caller). */
    data class Fix(val latitude: Double, val longitude: Double, val altitude: Double = 0.0)
    var lastFix: Fix? = null

    /**
     * Low-pass the heading, taking the short way round the circle. The first
     * reading SNAPS (easing from 0 made the needle spin from north); after
     * that the gain grows with the error so a fast turn is not laggy while a
     * resting phone is steady.
     */
    private fun smooth(current: Float, target: Float): Float {
        if (!hasHeading) {
            hasHeading = true
            return target
        }
        var delta = (target - current) % 360f
        if (delta > 180f) delta -= 360f
        if (delta < -180f) delta += 360f
        val gain = 0.10f + 0.25f * (abs(delta) / 45f).coerceAtMost(1f)
        return (current + delta * gain + 360f) % 360f
    }

    companion object {
        /** The angle of the qibla needle relative to the phone's heading. */
        fun needleAngle(qiblaBearing: Float, heading: Float): Float =
            ((qiblaBearing - heading) % 360f + 360f) % 360f

        /** Is the needle aligned (the lock)? */
        fun aligned(angle: Float, tolerance: Float = 3f): Boolean =
            abs(((angle + 180f) % 360f) - 180f) <= tolerance

    }
}
