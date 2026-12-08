package app.slashw.music.utils

import java.io.ByteArrayOutputStream

/**
 * Pure-Kotlin MP4 (M4A) metadata writer.
 *
 * Writes iTunes-style metadata (moov.udta.meta.ilst) with title / artist /
 * album / year / track number / embedded cover art, without any native
 * library. Handles files whose chunk-offset tables (stco/co64) must be
 * patched when the moov box changes size.
 */
object Mp4TagWriter {

    data class Tags(
        val title: String,
        val artist: String,
        val album: String,
        val year: Int? = null,
        val trackNumber: Int? = null,
        val trackTotal: Int? = null,
        val genre: String? = null,
        val coverJpeg: ByteArray? = null,
        val coverPng: ByteArray? = null,
    )

    fun tag(input: ByteArray, tags: Tags): ByteArray {
        val boxes = parseTopLevel(input)
        val moovBox = boxes.firstOrNull { it.type == "moov" }
            ?: error("No moov box found")

        val moovChildren = parseChildren(input, moovBox)
        val newUdta = buildUdta(tags)

        // rebuild moov: old children (minus old udta) + new udta
        val newMoov = ByteArrayOutputStream()
        for (child in moovChildren) {
            if (child.type == "udta") continue
            newMoov.write(child.raw)
        }
        newMoov.write(newUdta)
        val newMoovPayload = newMoov.toByteArray()
        val newMoovBox = box("moov", newMoovPayload)

        // If any top-level box follows moov, chunk offsets pointing past the
        // old moov start must be shifted by the size delta.
        val moovEnd = moovBox.start + moovBox.raw.size
        val delta = (newMoovBox.size - moovBox.raw.size).toLong()
        val hasBoxAfterMoov = boxes.any { it.start >= moovEnd }
        val patchedMoov = if (delta != 0L && hasBoxAfterMoov) {
            box("moov", patchChunkOffsets(newMoovPayload, delta, moovBox.start.toLong()))
        } else {
            newMoovBox
        }

        // assemble output
        val out = ByteArrayOutputStream(input.size + newUdta.size + 1024)
        for (b in boxes) {
            if (b.type == "moov") {
                out.write(patchedMoov)
            } else {
                out.write(b.raw)
            }
        }
        return out.toByteArray()
    }

    private data class Box(val type: String, val start: Int, val raw: ByteArray)

    // ---- parsing ----

    private fun parseTopLevel(data: ByteArray): List<Box> {
        val boxes = ArrayList<Box>()
        var pos = 0
        while (pos + 8 <= data.size) {
            val b = readBox(data, pos) ?: break
            boxes.add(b)
            pos = b.start + b.raw.size
        }
        return boxes
    }

    private fun parseChildren(data: ByteArray, parent: Box): List<Box> {
        val boxes = ArrayList<Box>()
        val payloadStart = parent.start + 8
        var pos = payloadStart
        val end = parent.start + parent.raw.size
        while (pos + 8 <= end) {
            val b = readBox(data, pos) ?: break
            if (b.start + b.raw.size > end) break
            boxes.add(b)
            pos = b.start + b.raw.size
        }
        return boxes
    }

    private fun readBox(data: ByteArray, pos: Int): Box? {
        if (pos + 8 > data.size) return null
        val size = readUInt32(data, pos)
        val type = String(data, pos + 4, 4, Charsets.US_ASCII)
        val boxLength = when {
            size == 1L -> {
                if (pos + 16 > data.size) return null
                readUInt64(data, pos + 8).let { len ->
                    if (len > Int.MAX_VALUE) return null
                    len.toInt()
                }
            }
            size == 0L -> data.size - pos
            else -> {
                if (size > Int.MAX_VALUE) return null
                size.toInt()
            }
        }
        if (boxLength < 8 || pos + boxLength > data.size) return null
        return Box(type, pos, data.copyOfRange(pos, pos + boxLength))
    }

    // ---- offset patching ----

    private fun patchChunkOffsets(moovPayload: ByteArray, delta: Long, moovStart: Long): ByteArray {
        val out = moovPayload.copyOf()
        fun walk(start: Int, end: Int) {
            var pos = start
            while (pos + 8 <= end) {
                val size = readUInt32(out, pos)
                val type = String(out, pos + 4, 4, Charsets.US_ASCII)
                val len = if (size in 1..(end - pos)) size.toInt() else end - pos
                if (type == "stco") {
                    val entryCount = readUInt32(out, pos + 8).toInt()
                    var idx = 0
                    while (idx < entryCount) {
                        val entryPos = pos + 12 + idx * 4
                        if (entryPos + 4 > pos + len) break
                        val value = readUInt32(out, entryPos)
                        if (value > moovStart) writeUInt32(out, entryPos, value + delta)
                        idx++
                    }
                } else if (type == "co64") {
                    val entryCount = readUInt32(out, pos + 8).toInt()
                    var idx = 0
                    while (idx < entryCount) {
                        val entryPos = pos + 12 + idx * 8
                        if (entryPos + 8 > pos + len) break
                        val value = readUInt64(out, entryPos)
                        if (value > moovStart) writeUInt64(out, entryPos, value + delta)
                        idx++
                    }
                } else if (type in CONTAINER_BOXES) {
                    walk(pos + 8, pos + len)
                }
                pos += len
            }
        }
        walk(0, out.size)
        return out
    }

    private val CONTAINER_BOXES =
        setOf("moov", "trak", "mdia", "minf", "stbl", "edts", "udta", "moof", "traf", "mvex")

    // ---- building ----

    private fun buildUdta(tags: Tags): ByteArray {
        val ilst = buildIlst(tags)
        // meta = version/flags (4 zero bytes) + children
        val metaPayload = ByteArray(4) + hdlrAtom() + ilst
        val meta = box("meta", metaPayload)
        return box("udta", meta)
    }

    private fun hdlrAtom(): ByteArray {
        val payload = ByteArray(24)
        // version/flags 0, predefined 0, handler 'mdir', manufacturer 'appl'
        val mdir = "mdir".toByteArray(Charsets.US_ASCII)
        val appl = "appl".toByteArray(Charsets.US_ASCII)
        System.arraycopy(mdir, 0, payload, 8, 4)
        System.arraycopy(appl, 0, payload, 12, 4)
        payload[payload.size - 1] = 0
        return box("hdlr", payload)
    }

    private fun buildIlst(tags: Tags): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(textAtom("\u00A9nam", tags.title))
        out.write(textAtom("\u00A9ART", tags.artist))
        out.write(textAtom("\u00A9alb", tags.album))
        tags.year?.let { out.write(textAtom("\u00A9day", it.toString())) }
        tags.genre?.takeIf { it.isNotBlank() }?.let { out.write(textAtom("\u00A9gen", it)) }
        if (tags.trackNumber != null) {
            out.write(trknAtom(tags.trackNumber, tags.trackTotal))
        }
        tags.coverJpeg?.let { out.write(coverAtom(it, jpeg = true)) }
        tags.coverPng?.let { out.write(coverAtom(it, jpeg = false)) }
        return out.toByteArray()
    }

    private fun textAtom(name: String, value: String): ByteArray {
        val payload = value.toByteArray(Charsets.UTF_8)
        val dataAtom = dataAtom(1, payload) // 1 = UTF-8 text
        return box(name, dataAtom)
    }

    private fun trknAtom(track: Int, total: Int?): ByteArray {
        val payload = ByteArray(8)
        writeUInt16(payload, 2, track)
        writeUInt16(payload, 4, total ?: 0)
        val dataAtom = dataAtom(0, payload) // 0 = binary / implicit
        return box("trkn", dataAtom)
    }

    private fun coverAtom(image: ByteArray, jpeg: Boolean): ByteArray {
        val dataAtom = dataAtom(if (jpeg) 13 else 14, image) // 13 = JPEG, 14 = PNG
        return box("covr", dataAtom)
    }

    private fun dataAtom(typeIndicator: Int, payload: ByteArray): ByteArray {
        val header = ByteArray(8)
        // version(1)=0 + flags(3)=typeIndicator, then locale(4)=0
        header[3] = (typeIndicator and 0xFF).toByte()
        if (typeIndicator > 0xFF) {
            header[2] = ((typeIndicator shr 8) and 0xFF).toByte()
        }
        return box("data", header + payload)
    }

    private fun box(type: String, payload: ByteArray): ByteArray {
        val out = ByteArray(8 + payload.size)
        writeUInt32(out, 0, (8 + payload.size).toLong())
        val t = type.toByteArray(Charsets.US_ASCII)
        System.arraycopy(t, 0, out, 4, 4)
        System.arraycopy(payload, 0, out, 8, payload.size)
        return out
    }

    // ---- little helpers ----

    private fun readUInt32(data: ByteArray, pos: Int): Long {
        return ((data[pos].toLong() and 0xFF) shl 24) or
            ((data[pos + 1].toLong() and 0xFF) shl 16) or
            ((data[pos + 2].toLong() and 0xFF) shl 8) or
            (data[pos + 3].toLong() and 0xFF)
    }

    private fun readUInt64(data: ByteArray, pos: Int): Long {
        return (readUInt32(data, pos) shl 32) or (readUInt32(data, pos + 4) and 0xFFFFFFFFL)
    }

    private fun writeUInt32(data: ByteArray, pos: Int, value: Long) {
        data[pos] = ((value shr 24) and 0xFF).toByte()
        data[pos + 1] = ((value shr 16) and 0xFF).toByte()
        data[pos + 2] = ((value shr 8) and 0xFF).toByte()
        data[pos + 3] = (value and 0xFF).toByte()
    }

    private fun writeUInt64(data: ByteArray, pos: Int, value: Long) {
        writeUInt32(data, pos, (value shr 32) and 0xFFFFFFFFL)
        writeUInt32(data, pos + 4, value and 0xFFFFFFFFL)
    }

    private fun writeUInt16(data: ByteArray, pos: Int, value: Int) {
        data[pos] = ((value shr 8) and 0xFF).toByte()
        data[pos + 1] = (value and 0xFF).toByte()
    }
}
