package com.starrynight.app
import org.junit.Test
import org.junit.Assert.assertEquals
import java.time.LocalDateTime
import java.util.TimeZone
class AstronomyTest {
 @Test fun moonMatchesWebAstronomyEngine() {
  val before=TimeZone.getDefault()
  try { TimeZone.setDefault(TimeZone.getTimeZone("Asia/Shanghai")); val m=moon(LocalDateTime.of(2026,12,1,20,0),Shanghai)
   assertEquals(273.0349495698425,m.phase,0.00001)
   assertEquals(0.4748190497751186,m.illumination,0.00001)
   assertEquals(-44.554854160799096,m.altitude,0.0001)
  } finally { TimeZone.setDefault(before) }
 }
 @Test fun scoreMatchesWebFormula() {
  val before=TimeZone.getDefault()
  try { TimeZone.setDefault(TimeZone.getTimeZone("Asia/Shanghai"))
   val h=Hour(LocalDateTime.of(2026,12,1,20,0),42.0,30.0,20.0,10.0,15.0,10.0,70.0,18.0,17000.0,3,63.0,28.0)
   assertEquals(63,score(h,Shanghai,5))
  } finally { TimeZone.setDefault(before) }
 }
 @Test fun cachedAstronomyRespectsDeviceTimeZone() {
  val before=TimeZone.getDefault()
  try {
   val date=LocalDateTime.of(2026,12,1,20,0)
   TimeZone.setDefault(TimeZone.getTimeZone("Asia/Shanghai"));val first=moon(date,Shanghai)
   TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tokyo"));val second=moon(date,Shanghai)
   org.junit.Assert.assertTrue(kotlin.math.abs(first.phase-second.phase)>0.1)
  } finally { TimeZone.setDefault(before) }
 }

}
