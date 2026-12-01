package com.example.audiomix.data

import kotlin.math.roundToInt

/** Rechnet Audio frameweise auf eine andere Abtastrate um (lineare Interpolation). */
class StreamResampler(inRate: Int, outRate: Int) {
    private var ratio = inRate.toDouble() / outRate
    private var inIndex = 0L
    private var outCount = 0L
    private var prevL = 0
    private var prevR = 0

    fun setInRate(inRate: Int, outRate: Int) {
        ratio = inRate.toDouble() / outRate
    }

    /** Wie [feed], aber für einen ganzen Block (links/rechts abwechselnd) und ohne Umwege: viel schneller. */
    fun process(src: ShortArray, n: Int, w: PcmWriter) {
        var i = 0
        while (i < n) {
            val l = src[i * 2].toInt()
            val r = src[i * 2 + 1].toInt()
            i++
            if (ratio == 1.0) {
                w.write16(l)
                w.write16(r)
                continue
            }
            if (inIndex == 0L) {
                prevL = l
                prevR = r
            }
            var outT = outCount * ratio
            while (outT <= inIndex) {
                val frac = outT - (inIndex - 1)
                val ol = Math.round(prevL + (l - prevL) * frac).toInt().coerceIn(-32768, 32767)
                val orr = Math.round(prevR + (r - prevR) * frac).toInt().coerceIn(-32768, 32767)
                w.write16(ol)
                w.write16(orr)
                outCount++
                outT = outCount * ratio
            }
            prevL = l
            prevR = r
            inIndex++
        }
    }

    fun feed(l: Int, r: Int, out: (Int, Int) -> Unit) {
        // Gleiche Abtastrate: einfach durchreichen (viel schneller)
        if (ratio == 1.0) {
            out(l, r)
            return
        }
        if (inIndex == 0L) {
            prevL = l
            prevR = r
        }
        var outT = outCount * ratio
        while (outT <= inIndex) {
            val frac = outT - (inIndex - 1)
            val ol = (prevL + (l - prevL) * frac).roundToInt().coerceIn(-32768, 32767)
            val orr = (prevR + (r - prevR) * frac).roundToInt().coerceIn(-32768, 32767)
            out(ol, orr)
            outCount++
            outT = outCount * ratio
        }
        prevL = l
        prevR = r
        inIndex++
    }
}
