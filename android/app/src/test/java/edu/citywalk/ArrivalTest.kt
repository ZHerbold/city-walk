package edu.citywalk

import org.junit.Assert.*
import org.junit.Test

class ArrivalTest {
    private val dock=Stop("dock",1,"Dock","Story","Pier",Point(0f,0f,0f),Point(1f,0f,0f),40.7,-74.0,40.0,null)
    private val time=20_000_000_000L
    private val fix=Fix(dock.lat,dock.lng,40.0,time)
    @Test fun thresholdIncludesExactlyFifteenSecondsAndFortyMetresAccuracy() {
        assertTrue(fix.arrives(dock,time+15_000_000_000L))
        assertFalse(fix.arrives(dock,time+15_000_000_001L))
        assertFalse(fix.arrives(dock,time-1))
        assertFalse(fix.copy(accuracy=40.01).arrives(dock,time))
        assertFalse(fix.copy(accuracy=Double.NaN).arrives(dock,time))
    }
    @Test fun outsideStopAndOutsideSmallerConfiguredRadiusAreIgnored() {
        assertFalse(fix.copy(lat=dock.lat+.00037).arrives(dock,time))
        assertTrue(fix.copy(lat=dock.lat+.00035).arrives(dock,time))
        assertFalse(fix.copy(lat=dock.lat+.00035).arrives(dock.copy(radius=30.0),time))
        assertFalse(fix.copy(lat=dock.lat+.00037).arrives(dock.copy(radius=90.0),time))
    }
}
