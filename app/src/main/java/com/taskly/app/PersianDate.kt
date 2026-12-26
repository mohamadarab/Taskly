package com.taskly.app

import java.time.LocalDate

/** Gregorian/Jalali conversion using the 2820-year arithmetic calendar. */
object PersianDate {
    private const val PERSIAN_EPOCH = 1948320.5
    private fun div(a: Int, b: Int) = a / b
    private fun mod(a: Int, b: Int) = a - div(a, b) * b
    private fun jalCal(jy: Int): IntArray {
        val breaks = intArrayOf(-61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181, 1210, 1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178)
        var jp = breaks[0]; var jump = 0; var leapJ = -14
        for (i in 1 until breaks.size) {
            val jm = breaks[i]; jump = jm - jp
            if (jy < jm) break
            leapJ += div(jump, 33) * 8 + div(mod(jump, 33), 4); jp = jm
        }
        var n = jy - jp
        leapJ += div(n, 33) * 8 + div(mod(n, 33) + 3, 4)
        if (mod(jump, 33) == 4 && jump - n == 4) leapJ++
        val leapG = div(jy, 4) - div((div(jy, 100) + 1) * 3, 4) - 150
        val march = 20 + leapJ - leapG
        return intArrayOf(march, 0, 0)
    }
    private fun g2d(y: Int, m: Int, d: Int): Double {
        val a = div(14 - m, 12); val yy = y + 4800 - a; val mm = m + 12 * a - 3
        var jd = (d + div(153 * mm + 2, 5) + 365 * yy + div(yy, 4) - div(yy, 100) + div(yy, 400) - 32045).toDouble()
        return jd
    }
    private fun d2g(jdn: Int): IntArray {
        val a = jdn + 32044; val b = div(4 * a + 3, 146097); val c = a - div(146097 * b, 4)
        val d = div(4 * c + 3, 1461); val e = c - div(1461 * d, 4); val m = div(5 * e + 2, 153)
        return intArrayOf(100 * b + d - 4800 + div(m, 10), m + 3 - 12 * div(m, 10), e - div(153 * m + 2, 5) + 1)
    }
    fun fromGregorian(date: LocalDate): String {
        var jy = date.year - 621
        val march = jalCal(jy)[0]
        val gy = date.year
        val start = LocalDate.of(gy, 3, march)
        val day = date.toEpochDay() - start.toEpochDay()
        var jm: Int; var jd: Long
        if (day >= 0) {
            if (day <= 185) { jm = 1 + (day / 31).toInt(); jd = day % 31 + 1 }
            else { val x = day - 186; jm = 7 + (x / 30).toInt(); jd = x % 30 + 1 }
        } else {
            jy--; val prevMarch = jalCal(jy)[0]
            val prevStart = LocalDate.of(gy - 1, 3, prevMarch)
            val x = date.toEpochDay() - prevStart.toEpochDay()
            if (x <= 185) { jm = 1 + (x / 31).toInt(); jd = x % 31 + 1 }
            else { val z = x - 186; jm = 7 + (z / 30).toInt(); jd = z % 30 + 1 }
        }
        return "%04d/%02d/%02d".format(jy, jm, jd)
    }
}
