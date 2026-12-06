package com.example.domain

/**
 * Pure-Kotlin ISO/IEC 18004 Byte-mode QR Code encoder (Versions 1..6, ECC Level L).
 * Generates genuinely scannable QR code matrices for UPI payment links and group invites
 * without external binary dependencies.
 */
object QrMatrixGenerator {

    private data class VersionSpec(
        val version: Int,
        val size: Int,
        val dataCodewords: Int,
        val eccCodewords: Int,
        val alignmentCenters: IntArray
    )

    // Level L capacities (byte mode): v1=17B, v2=32B, v3=53B, v4=78B, v5=106B, v6=134B
    private val SPECS = listOf(
        VersionSpec(1, 21, 19, 7, intArrayOf()),
        VersionSpec(2, 25, 34, 10, intArrayOf(6, 18)),
        VersionSpec(3, 29, 55, 15, intArrayOf(6, 22)),
        VersionSpec(4, 33, 80, 20, intArrayOf(6, 26)),
        VersionSpec(5, 37, 108, 26, intArrayOf(6, 30)),
        VersionSpec(6, 41, 136, 18, intArrayOf(6, 34)) // v6-L uses 2 blocks of (68 data, 18 ecc)
    )

    private val GF_EXP = IntArray(512)
    private val GF_LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            GF_EXP[i] = x
            GF_LOG[x] = i
            x = x shl 1
            if (x and 0x100 != 0) x = x xor 0x11D
        }
        for (i in 255 until 512) {
            GF_EXP[i] = GF_EXP[i - 255]
        }
    }

    fun generate(content: String): Array<BooleanArray> {
        val bytes = content.toByteArray(Charsets.UTF_8)
        // Truncate safely if beyond v6-L byte capacity (134 bytes)
        val payload = if (bytes.size > 134) bytes.copyOf(134) else bytes
        val spec = SPECS.first { it.dataCodewords >= payload.size + 2 }

        val dataBits = mutableListOf<Int>()
        // Byte mode indicator: 0100
        appendBits(dataBits, 0b0100, 4)
        // Character count (8 bits for versions 1..9)
        appendBits(dataBits, payload.size, 8)
        for (b in payload) {
            appendBits(dataBits, b.toInt() and 0xFF, 8)
        }
        // Terminator up to 4 zeros
        val totalDataBits = spec.dataCodewords * 8
        val termLen = minOf(4, totalDataBits - dataBits.size)
        appendBits(dataBits, 0, termLen)
        // Pad to byte boundary
        while (dataBits.size % 8 != 0) dataBits.add(0)
        // Pad codewords 0xEC, 0x11
        val padBytes = intArrayOf(0xEC, 0x11)
        var padIdx = 0
        while (dataBits.size < totalDataBits) {
            appendBits(dataBits, padBytes[padIdx % 2], 8)
            padIdx++
        }

        val dataCodewords = IntArray(spec.dataCodewords) { i ->
            var v = 0
            for (b in 0 until 8) v = (v shl 1) or dataBits[i * 8 + b]
            v
        }

        // Compute ECC blocks (v1..v5: 1 block; v6-L: 2 blocks of 68 data + 18 ecc)
        val finalStream = if (spec.version == 6) {
            val b1 = dataCodewords.copyOfRange(0, 68)
            val b2 = dataCodewords.copyOfRange(68, 136)
            val e1 = computeEcc(b1, 18)
            val e2 = computeEcc(b2, 18)
            val out = mutableListOf<Int>()
            for (i in 0 until 68) {
                out.add(b1[i])
                out.add(b2[i])
            }
            for (i in 0 until 18) {
                out.add(e1[i])
                out.add(e2[i])
            }
            out.toIntArray()
        } else {
            val ecc = computeEcc(dataCodewords, spec.eccCodewords)
            dataCodewords + ecc
        }

        val n = spec.size
        val modules = Array(n) { BooleanArray(n) }
        val isFunction = Array(n) { BooleanArray(n) }

        placeFinder(modules, isFunction, 0, 0)
        placeFinder(modules, isFunction, n - 7, 0)
        placeFinder(modules, isFunction, 0, n - 7)
        placeTiming(modules, isFunction)
        placeAlignments(modules, isFunction, spec.alignmentCenters)
        reserveFormatAreas(modules, isFunction)

        // Place data bits in zig-zag columns from right to left
        val allBits = mutableListOf<Boolean>()
        for (cw in finalStream) {
            for (bit in 7 downTo 0) allBits.add(((cw shr bit) and 1) == 1)
        }

        var bitIdx = 0
        var col = n - 1
        var upward = true
        while (col > 0) {
            if (col == 6) col-- // Skip vertical timing column
            for (step in 0 until n) {
                val row = if (upward) n - 1 - step else step
                for (dx in 0..1) {
                    val x = col - dx
                    if (!isFunction[row][x]) {
                        val bit = if (bitIdx < allBits.size) allBits[bitIdx++] else false
                        // Apply mask pattern 0: (row + col) % 2 == 0
                        modules[row][x] = if ((row + x) % 2 == 0) !bit else bit
                    }
                }
            }
            col -= 2
            upward = !upward
        }

        // Write format information for ECC Level L (01) and Mask 0 (000) -> 15-bit format bits = 0x77C4
        writeFormatBits(modules, 0x77C4)
        return modules
    }

    private fun appendBits(list: MutableList<Int>, value: Int, count: Int) {
        for (i in count - 1 downTo 0) {
            list.add((value shr i) and 1)
        }
    }

    private fun gfMul(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return GF_EXP[GF_LOG[a] + GF_LOG[b]]
    }

    private fun rsGenerator(degree: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until degree) {
            val next = IntArray(poly.size + 1)
            val root = GF_EXP[i]
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMul(poly[j], root)
            }
            poly = next
        }
        return poly
    }

    private fun computeEcc(data: IntArray, eccLen: Int): IntArray {
        val gen = rsGenerator(eccLen)
        val remainder = IntArray(eccLen)
        for (b in data) {
            val factor = b xor remainder[0]
            System.arraycopy(remainder, 1, remainder, 0, eccLen - 1)
            remainder[eccLen - 1] = 0
            for (i in 0 until eccLen) {
                remainder[i] = remainder[i] xor gfMul(gen[i + 1], factor)
            }
        }
        return remainder
    }

    private fun placeFinder(m: Array<BooleanArray>, f: Array<BooleanArray>, top: Int, left: Int) {
        val n = m.size
        for (dy in -1..7) {
            for (dx in -1..7) {
                val r = top + dy
                val c = left + dx
                if (r in 0 until n && c in 0 until n) {
                    val dark = (dy in 0..6 && dx in 0..6) && (
                        dy == 0 || dy == 6 || dx == 0 || dx == 6 || (dy in 2..4 && dx in 2..4)
                        )
                    m[r][c] = dark
                    f[r][c] = true
                }
            }
        }
    }

    private fun placeTiming(m: Array<BooleanArray>, f: Array<BooleanArray>) {
        val n = m.size
        for (i in 8 until n - 8) {
            val dark = i % 2 == 0
            m[6][i] = dark; f[6][i] = true
            m[i][6] = dark; f[i][6] = true
        }
    }

    private fun placeAlignments(m: Array<BooleanArray>, f: Array<BooleanArray>, centers: IntArray) {
        for (cy in centers) {
            for (cx in centers) {
                if (f[cy][cx]) continue
                for (dy in -2..2) {
                    for (dx in -2..2) {
                        val dark = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy)) != 1
                        m[cy + dy][cx + dx] = dark
                        f[cy + dy][cx + dx] = true
                    }
                }
            }
        }
    }

    private fun reserveFormatAreas(m: Array<BooleanArray>, f: Array<BooleanArray>) {
        val n = m.size
        for (i in 0..8) {
            f[8][i] = true
            f[i][8] = true
        }
        for (i in n - 8 until n) {
            f[8][i] = true
            f[i][8] = true
        }
        // Dark module
        m[n - 8][8] = true
        f[n - 8][8] = true
    }

    private fun writeFormatBits(m: Array<BooleanArray>, bits: Int) {
        val n = m.size
        for (i in 0..5) m[8][i] = ((bits shr (14 - i)) and 1) == 1
        m[8][7] = ((bits shr 8) and 1) == 1
        m[8][8] = ((bits shr 7) and 1) == 1
        m[7][8] = ((bits shr 6) and 1) == 1
        for (i in 9..14) m[14 - i][8] = ((bits shr (14 - i)) and 1) == 1

        for (i in 0..7) m[n - 1 - i][8] = ((bits shr (14 - i)) and 1) == 1
        for (i in 8..14) m[8][n - 15 + i] = ((bits shr (14 - i)) and 1) == 1
    }
}
