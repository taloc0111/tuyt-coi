package com.tuytcoi.tv

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.widget.ImageView
import android.widget.LinearLayout
import kotlin.math.abs

// A small QR encoder: byte mode, low error correction, versions 1 to 5. Enough for one link of up to 106 bytes.
object Qr {
    private val DATA = intArrayOf(19, 34, 55, 80, 108)
    private val CHECK = intArrayOf(7, 10, 15, 20, 26)

    fun encode(text: String, mask: Int? = null): Array<BooleanArray> {
        val bytes = text.toByteArray()
        val at = DATA.indexOfFirst { bytes.size + 2 <= it }
        require(at >= 0) { "Text is too long for a small QR code" }
        val words = data(bytes, DATA[at]).let { it + check(it, CHECK[at]) }
        val masks = if (mask == null) (0..7).toList() else listOf(mask)
        return masks.map { draw(at + 1, words, it) }.minByOrNull(::penalty)!!
    }

    private fun data(bytes: ByteArray, size: Int): IntArray {
        // Mode 0100, the length, the text and the end mark all straddle bytes by four bits.
        val nibbles = listOf(4, bytes.size shr 4, bytes.size and 15) +
            bytes.flatMap { listOf((it.toInt() shr 4) and 15, it.toInt() and 15) } + 0
        val words = nibbles.chunked(2).map { it[0] * 16 + it[1] }
        return IntArray(size) { if (it < words.size) words[it] else if ((it - words.size) % 2 == 0) 0xEC else 0x11 }
    }

    private fun times(x: Int, y: Int): Int {
        var z = 0
        for (i in 7 downTo 0) {
            z = (z shl 1) xor ((z shr 7) * 0x11D)
            z = z xor (((y shr i) and 1) * x)
        }
        return z
    }

    private fun check(data: IntArray, size: Int): IntArray {
        val divisor = IntArray(size).also { it[size - 1] = 1 }
        var root = 1
        repeat(size) {
            for (j in divisor.indices) {
                divisor[j] = times(divisor[j], root)
                if (j + 1 < size) divisor[j] = divisor[j] xor divisor[j + 1]
            }
            root = times(root, 2)
        }
        val rest = IntArray(size)
        for (word in data) {
            val factor = word xor rest[0]
            rest.copyInto(rest, 0, 1)
            rest[size - 1] = 0
            for (i in rest.indices) rest[i] = rest[i] xor times(divisor[i], factor)
        }
        return rest
    }

    private fun draw(version: Int, words: IntArray, mask: Int): Array<BooleanArray> {
        val size = 17 + 4 * version
        val dark = Array(size) { BooleanArray(size) }
        val fixed = Array(size) { BooleanArray(size) }
        fun set(x: Int, y: Int, on: Boolean) {
            if (x !in 0 until size || y !in 0 until size) return
            dark[y][x] = on
            fixed[y][x] = true
        }
        for (i in 0 until size) {
            set(6, i, i % 2 == 0)
            set(i, 6, i % 2 == 0)
        }
        for ((cx, cy) in listOf(3 to 3, size - 4 to 3, 3 to size - 4)) for (dy in -4..4) for (dx in -4..4)
            set(cx + dx, cy + dy, maxOf(abs(dx), abs(dy)).let { it != 2 && it != 4 })
        if (version > 1) for (dy in -2..2) for (dx in -2..2)
            set(size - 7 + dx, size - 7 + dy, maxOf(abs(dx), abs(dy)) != 1)

        val format = (1 shl 3) or mask
        var rest = format
        repeat(10) { rest = (rest shl 1) xor ((rest shr 9) * 0x537) }
        val bits = ((format shl 10) or rest) xor 0x5412
        fun bit(i: Int) = (bits shr i) and 1 == 1
        for (i in 0..5) set(8, i, bit(i))
        set(8, 7, bit(6))
        set(8, 8, bit(7))
        set(7, 8, bit(8))
        for (i in 9..14) set(14 - i, 8, bit(i))
        for (i in 0..7) set(size - 1 - i, 8, bit(i))
        for (i in 8..14) set(8, size - 15 + i, bit(i))
        set(8, size - 8, true)

        var next = 0
        for (right in listOf(size - 1 downTo 8 step 2, 5 downTo 1 step 2).flatten()) for (vert in 0 until size) {
            val up = ((right + 1) and 2) == 0
            val y = if (up) size - 1 - vert else vert
            for (x in listOf(right, right - 1)) if (!fixed[y][x]) {
                val on = next < words.size * 8 && (words[next / 8] shr (7 - next % 8)) and 1 == 1
                next++
                dark[y][x] = on != when (mask) {
                    0 -> (x + y) % 2 == 0
                    1 -> y % 2 == 0
                    2 -> x % 3 == 0
                    3 -> (x + y) % 3 == 0
                    4 -> (x / 3 + y / 2) % 2 == 0
                    5 -> x * y % 2 + x * y % 3 == 0
                    6 -> (x * y % 2 + x * y % 3) % 2 == 0
                    else -> ((x + y) % 2 + x * y % 3) % 2 == 0
                }
            }
        }
        return dark
    }

    // Prefer the pattern that is easiest for a camera: no long runs, blocks or lookalike corners.
    private fun penalty(m: Array<BooleanArray>): Int {
        val size = m.size
        var score = 0
        for (turned in listOf(false, true)) for (a in 0 until size) {
            val line = String(CharArray(size) { b -> if (if (turned) m[b][a] else m[a][b]) '1' else '0' })
            Regex("0{5,}|1{5,}").findAll(line).forEach { score += it.value.length - 2 }
            for (b in 0..size - 11) if (line.startsWith("10111010000", b) || line.startsWith("00001011101", b)) score += 40
        }
        for (y in 0 until size - 1) for (x in 0 until size - 1)
            if (m[y][x] == m[y][x + 1] && m[y][x] == m[y + 1][x] && m[y][x] == m[y + 1][x + 1]) score += 3
        val percent = m.sumOf { row -> row.count { it } } * 100 / (size * size)
        return score + abs(percent - 50) / 5 * 10
    }
}

fun LinearLayout.qr(text: String, side: Int): ImageView {
    val code = Qr.encode(text)
    val margin = 4
    val n = code.size + 2 * margin
    val image = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
    for (y in 0 until n) for (x in 0 until n) {
        val dark = code.getOrNull(y - margin)?.getOrNull(x - margin) == true
        image.setPixel(x, y, if (dark) 0xff000000.toInt() else -1)
    }
    // Whole pixels per square keep the edges sharp.
    val pixels = (context.dp(side) / n).coerceAtLeast(1) * n
    val view = ImageView(context).apply {
        setImageDrawable(BitmapDrawable(resources, image).apply { isFilterBitmap = false })
        scaleType = ImageView.ScaleType.FIT_XY
        contentDescription = "QR"
    }
    addView(view, LinearLayout.LayoutParams(pixels, pixels))
    return view
}
