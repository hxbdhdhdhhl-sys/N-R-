package com.example.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class CompassReading(
  val azimuthDegrees: Float,
  val hasHardwareSensor: Boolean,
  val accuracyLevel: Int,
)

class CompassSensorManager(context: Context) {
  private val sensorManager =
    context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager

  fun observeAzimuth(): Flow<CompassReading> = callbackFlow {
    val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    val accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    val magSensor = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    if (rotationSensor == null && (accelSensor == null || magSensor == null)) {
      trySend(CompassReading(0f, hasHardwareSensor = false, accuracyLevel = 0))
      awaitClose {}
      return@callbackFlow
    }

    var smoothedAzimuth = 0f
    var hasInitial = false
    val gravity = FloatArray(3)
    val geomagnetic = FloatArray(3)
    var hasGravity = false
    var hasMag = false
    var currentAccuracy = SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM

    fun emitSmoothed(rawDeg: Float) {
      val normalized = ((rawDeg % 360f) + 360f) % 360f
      if (!hasInitial) {
        smoothedAzimuth = normalized
        hasInitial = true
      } else {
        var delta = normalized - smoothedAzimuth
        if (delta > 180f) delta -= 360f
        if (delta < -180f) delta += 360f
        smoothedAzimuth = ((smoothedAzimuth + 0.15f * delta) % 360f + 360f) % 360f
      }
      trySend(CompassReading(smoothedAzimuth, hasHardwareSensor = true, accuracyLevel = currentAccuracy))
    }

    val listener =
      object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
          when (event.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> {
              val rotMatrix = FloatArray(9)
              val orientation = FloatArray(3)
              SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
              SensorManager.getOrientation(rotMatrix, orientation)
              val azDeg = Math.toDegrees(orientation[0].toDouble()).toFloat()
              emitSmoothed(azDeg)
            }
            Sensor.TYPE_ACCELEROMETER -> {
              System.arraycopy(event.values, 0, gravity, 0, 3)
              hasGravity = true
            }
            Sensor.TYPE_MAGNETIC_FIELD -> {
              System.arraycopy(event.values, 0, geomagnetic, 0, 3)
              hasMag = true
            }
          }
          if (rotationSensor == null && hasGravity && hasMag) {
            val r = FloatArray(9)
            val i = FloatArray(9)
            if (SensorManager.getRotationMatrix(r, i, gravity, geomagnetic)) {
              val orientation = FloatArray(3)
              SensorManager.getOrientation(r, orientation)
              val azDeg = Math.toDegrees(orientation[0].toDouble()).toFloat()
              emitSmoothed(azDeg)
            }
          }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
          currentAccuracy = accuracy
        }
      }

    if (rotationSensor != null) {
      sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
    } else {
      sensorManager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_UI)
      sensorManager.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_UI)
    }

    awaitClose { sensorManager.unregisterListener(listener) }
  }
}
