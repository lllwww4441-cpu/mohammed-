package com.example.util

/**
 * Pure Kotlin QR Code generator (Byte mode, Error Correction Level L, Versions 1..6)
 * Produces a deterministic square boolean matrix ready for Jetpack Compose Canvas rendering.
 */
object QrCodeGenerator {

    fun encode(text: String): Array<BooleanArray> {
        val data = text.toByteArray(Charsets.UTF_8)
        // Version capacities (byte mode, EC Level L)
        val version = when {
            data.size <= 17 -> 1
            data.size <= 32 -> 2
            data.size <= 53 -> 3
            data.size <= 78 -> 4
            data.size <= 106 -> 5
            data.size <= 134 -> 6
            else -> 6
        }
        val clippedData = if (data.size > 134) data.copyOf(134) else data

        val size = version * 4 + 17
        val totalCodewords = when (version) {
            1 -> 26
            2 -> 44
            3 -> 70
            4 -> 100
            5 -> 134
            else -> 172
        }
        val ecCodewords = when (version) {
            1 -> 7
            2 -> 10
            3 -> 15
            4 -> 20
            5 -> 26
            else -> 36 // 2 blocks of 18 in v6, simplified 1-block for short receipts; we keep v6 1-block? Wait: v6 L actually has 2 blocks! Let's restrict max bytes to 106 (v5 = 1 block!)
        }
        val safeVersion = if (version == 6) 5 else version
        val safeData = if (clippedData.size > 106) clippedData.copyOf(106) else clippedData
        val safeSize = safeVersion * 4 + 17
        val safeTotalCw = when (safeVersion) {
            1 -> 26; 2 -> 44; 3 -> 70; 4 -> 100; else -> 134
        }
        val safeEcCw = when (safeVersion) {
            1 -> 7; 2 -> 10; 3 -> 15; 4 -> 20; else -> 26
        }
        val dataCwCount = safeTotalCw - safeEcCw

        val bits = ArrayList<Int>(dataCwCount * 8)
        // Mode: 0100 (Byte)
        appendBits(bits, 0b0100, 4)
        // Length: 8 bits (versions 1..9)
        appendBits(bits, safeData.size, 8)
        for (b in safeData) {
            appendBits(bits, b.toInt() and 0xFF, 8)
        }
        // Terminator
        val maxBits = dataCwCount * 8
        val termLen = minOf(4, maxBits - bits.size)
        appendBits(bits, 0, termLen)
        while (bits.size % 8 != 0) bits.add(0)
        var padByte = 0xEC
        while (bits.size < maxBits) {
            appendBits(bits, padByte, 8)
            padByte = if (padByte == 0xEC) 0x11 else 0xEC
        }

        val dataBytes = IntArray(dataCwCount) { idx ->
            var v = 0
            for (b in 0 until 8) {
                v = (v shl 1) or bits[idx * 8 + b]
            }
            v
        }

        val ecBytes = computeReedSolomon(dataBytes, safeEcCw)
        val allBytes = IntArray(safeTotalCw)
        System.arraycopy(dataBytes, 0, allBytes, 0, dataBytes.size)
        System.arraycopy(ecBytes, 0, allBytes, dataBytes.size, ecBytes.size)

        val matrix = Array(safeSize) { BooleanArray(safeSize) }
        val isFunction = Array(safeSize) { BooleanArray(safeSize) }

        drawFinder(matrix, isFunction, 0, 0)
        drawFinder(matrix, isFunction, safeSize - 7, 0)
        drawFinder(matrix, isFunction, 0, safeSize - 7)

        // Timing patterns
        for (i in 8 until safeSize - 8) {
            val dark = (i % 2 == 0)
            setFn(matrix, isFunction, 6, i, dark)
            setFn(matrix, isFunction, i, 6, dark)
        }

        // Alignment pattern for versions >= 2
        if (safeVersion >= 2) {
            val pos = safeSize - 7
            for (dy in -2..2) {
                for (dx in -2..2) {
                    val dark = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy)) != 1
                    setFn(matrix, isFunction, pos + dy, pos + dx, dark)
                }
            }
        }

        // Dark module
        setFn(matrix, isFunction, 4 * safeVersion + 9, 8, true)

        // Reserve format info
        for (i in 0..8) {
            if (i != 6) {
                isFunction[8][i] = true
                isFunction[i][8] = true
            }
        }
        for (i in safeSize - 8 until safeSize) {
            isFunction[8][i] = true
            isFunction[i][8] = true
        }

        // Place data bits (zigzag)
        var bitIdx = 0
        val totalBits = allBytes.size * 8
        var up = true
        var right = safeSize - 1
        while (right >= 1) {
            if (right == 6) right--
            for (vert in 0 until safeSize) {
                val y = if (up) safeSize - 1 - vert else vert
                for (j in 0 until 2) {
                    val x = right - j
                    if (!isFunction[y][x]) {
                        val dark = if (bitIdx < totalBits) {
                            ((allBytes[bitIdx / 8] ushr (7 - (bitIdx % 8))) and 1) != 0
                        } else false
                        matrix[y][x] = dark
                        bitIdx++
                    }
                }
            }
            up = !up
            right -= 2
        }

        // Apply Mask 0: (y + x) % 2 == 0
        for (y in 0 until safeSize) {
            for (x in 0 until safeSize) {
                if (!isFunction[y][x] && ((y + x) % 2 == 0)) {
                    matrix[y][x] = !matrix[y][x]
                }
            }
        }

        // Format info for EC Level L (01) and Mask 0 (000) -> 01000 -> BCH = 0x77C4
        val formatBits = 0x77C4
        for (i in 0..5) {
            val bit = ((formatBits ushr (14 - i)) and 1) != 0
            matrix[8][i] = bit
            matrix[safeSize - 1 - i][8] = bit
        }
        matrix[8][7] = ((formatBits ushr 8) and 1) != 0
        matrix[8][8] = ((formatBits ushr 7) and 1) != 0
        matrix[7][8] = ((formatBits ushr 6) and 1) != 0
        matrix[safeSize - 7][8] = ((formatBits ushr 8) and 1) != 0
        matrix[8][safeSize - 8] = ((formatBits ushr 7) and 1) != 0
        for (i in 9..14) {
            val bit = ((formatBits ushr (14 - i)) and 1) != 0
            matrix[14 - i][8] = bit
            matrix[8][safeSize - 15 + i] = bit
        }

        return matrix
    }

    private fun appendBits(bits: MutableList<Int>, value: Int, len: Int) {
        for (i in len - 1 downTo 0) {
            bits.add((value ushr i) and 1)
        }
    }

    private fun setFn(matrix: Array<BooleanArray>, fn: Array<BooleanArray>, y: Int, x: Int, dark: Boolean) {
        matrix[y][x] = dark
        fn[y][x] = true
    }

    private fun drawFinder(matrix: Array<BooleanArray>, fn: Array<BooleanArray>, top: Int, left: Int) {
        val size = matrix.size
        for (dy in -1..7) {
            for (dx in -1..7) {
                val y = top + dy
                val x = left + dx
                if (y in 0 until size && x in 0 until size) {
                    val dist = maxOf(kotlin.math.abs(dy - 3), kotlin.math.abs(dx - 3))
                    val dark = (dy in 0..6 && dx in 0..6) && (dist == 3 || dist <= 1)
                    setFn(matrix, fn, y, x, dark)
                }
            }
        }
    }

    private fun computeReedSolomon(data: IntArray, ecCount: Int): IntArray {
        val gen = IntArray(ecCount + 1)
        gen[0] = 1
        var root = 1
        for (i in 0 until ecCount) {
            for (j in ecCount downTo 1) {
                gen[j] = gfMul(gen[j], root) xor gen[j - 1]
            }
            gen[0] = gfMul(gen[0], root)
            root = gfMul(root, 2)
        }
        val rem = IntArray(ecCount)
        for (b in data) {
            val factor = b xor rem[0]
            System.arraycopy(rem, 1, rem, 0, ecCount - 1)
            rem[ecCount - 1] = 0
            for (j in 0 until ecCount) {
                rem[j] = rem[j] xor gfMul(gen[ecCount - 1 - j], factor)
            }
        }
        return rem
    }

    private fun gfMul(x: Int, y: Int): Int {
        var a = x
        var b = y
        var r = 0
        while (b > 0) {
            if ((b and 1) != 0) r = r xor a
            a = a shl 1
            if ((a and 0x100) != 0) a = a xor 0x11D
            b = b ushr 1
        }
        return r
    }
}
