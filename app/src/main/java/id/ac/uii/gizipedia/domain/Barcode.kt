package id.ac.uii.gizipedia.domain

/** Validates retail barcodes before they leave the device. */
object Barcode {

    /** Returns the code to look up (UPC-E expanded to UPC-A), or null when it is not a valid EAN/UPC. */
    fun normalize(raw: String): String? {
        val d = raw.trim()
        if (d.isEmpty() || !d.all { it in '0'..'9' }) return null
        return when (d.length) {
            13, 12 -> d.takeIf(::checksumOk)
            8 -> when {
                checksumOk(d) -> d
                else -> expandUpcE(d)?.takeIf(::checksumOk)
            }
            else -> null
        }
    }

    private fun checksumOk(d: String): Boolean {
        val body = d.dropLast(1)
        var sum = 0
        body.reversed().forEachIndexed { i, c -> sum += (c - '0') * if (i % 2 == 0) 3 else 1 }
        return (10 - sum % 10) % 10 == d.last() - '0'
    }

    private fun expandUpcE(e: String): String? {
        if (e[0] != '0' && e[0] != '1') return null
        val (d1, d2, d3, d4, d5) = e.substring(1, 6).toList()
        val d6 = e[6]
        val core = when (d6) {
            '0', '1', '2' -> "$d1$d2${d6}0000$d3$d4$d5"
            '3' -> "$d1$d2${d3}00000$d4$d5"
            '4' -> "$d1$d2$d3${d4}00000$d5"
            else -> "$d1$d2$d3$d4${d5}0000$d6"
        }
        return "${e[0]}$core${e[7]}"
    }
}
