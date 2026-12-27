package io.github.mikk3722.rejser

import com.thelightphone.sdk.callRemoteServiceMethod
import com.thelightphone.sdk.checkPermission
import com.thelightphone.sdk.shared.LightServiceMethod
import com.thelightphone.sdk.shared.getOrNull
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

const val LOCATION_PERMISSION = "android.permission.ACCESS_FINE_LOCATION"

data class Position(val latitude: Double, val longitude: Double) {
    /** What Transitous takes as a place. Four decimals are about ten metres. */
    val id: String get() = String.format(Locale.ROOT, "%.4f,%.4f", latitude, longitude)
}

/** Finds where the phone is. Fails with a [TravelException]. */
interface Locator {
    suspend fun isAllowed(): Boolean

    suspend fun locate(): Position
}

/** The locator in use. */
val locator: Locator by lazy { LightLocator() }

/** Asks LightOS, which only looks for the position while a tool wants it. */
class LightLocator : Locator {
    override suspend fun isAllowed(): Boolean =
        checkPermission(LOCATION_PERMISSION).getOrNull()?.permissionResult ==
            LightServiceMethod.GetPermission.Result.Granted

    override suspend fun locate(): Position {
        if (!isAllowed()) throw TravelException(texts.locationNotAllowed)
        try {
            callRemoteServiceMethod(LightServiceMethod.RequestLocationUpdates, Unit)
            repeat(TRIES) { attempt ->
                // A position from a while ago will do if a new one doesn't come.
                val maxAge = if (attempt < TRIES - 1) FRESH else USABLE
                current(maxAge.inWholeMilliseconds)?.let { return it }
                delay(1.seconds)
            }
        } finally {
            withContext(NonCancellable) {
                callRemoteServiceMethod(LightServiceMethod.ReleaseLocationUpdates, Unit)
            }
        }
        throw TravelException(texts.locationNotFound)
    }

    private suspend fun current(maxAgeMs: Long): Position? {
        val found = callRemoteServiceMethod(LightServiceMethod.GetCurrentLocation, Unit).getOrNull()
        val latitude = found?.latitude ?: return null
        val longitude = found.longitude ?: return null
        val foundAt = found.timestampMs ?: return null
        return Position(latitude, longitude).takeIf { System.currentTimeMillis() - foundAt <= maxAgeMs }
    }

    private companion object {
        // Within the 30 seconds that LightOS keeps looking
        const val TRIES = 20
        val FRESH = 1.minutes
        val USABLE = 10.minutes
    }
}
