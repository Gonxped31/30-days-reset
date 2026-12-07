package com.thirtydayreset.core.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals

class ProgramDayTest {
    private val zone = ZoneId.of("America/Toronto")

    private fun at(text: String) = LocalDateTime.parse(text).atZone(zone).toInstant()

    @Test
    fun `before the boundary counts for the previous day`() {
        assertEquals(LocalDate.parse("2027-01-04"), ProgramDay.dateOf(at("2027-01-05T01:30"), zone, boundaryHour = 4))
    }

    @Test
    fun `at the boundary a new day starts`() {
        assertEquals(LocalDate.parse("2027-01-05"), ProgramDay.dateOf(at("2027-01-05T04:00"), zone, boundaryHour = 4))
    }

    @Test
    fun `midnight boundary is the plain local date`() {
        assertEquals(LocalDate.parse("2027-01-05"), ProgramDay.dateOf(at("2027-01-05T00:10"), zone, boundaryHour = 0))
    }

    @Test
    fun `DST spring-forward night still maps to the evening before`() {
        // 2027-03-14 02:00 does not exist in Toronto; 03:30 is still before a 4 a.m. boundary.
        assertEquals(LocalDate.parse("2027-03-13"), ProgramDay.dateOf(at("2027-03-14T03:30"), zone, boundaryHour = 4))
    }
}
