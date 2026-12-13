package streetlight.web.utility

/** A file named [name] holding [bytes], to be bundled by [zipOf]. */
class ZipContent(val name: String, val bytes: ByteArray)

/** A zip archive of [contents], each stored as it is, without compression. */
fun zipOf(contents: List<ZipContent>): ByteArray {
    val files = mutableListOf<ByteArray>()
    val directory = mutableListOf<ByteArray>()
    var offset = 0
    for (content in contents) {
        val name = content.name.encodeToByteArray()
        val crc = crc32Of(content.bytes)
        val local = ZipWriter(LOCAL_HEADER_SIZE + name.size).apply {
            int(LOCAL_SIGNATURE); short(ZIP_VERSION); short(0); short(0); short(0); short(DOS_DATE)
            int(crc); int(content.bytes.size); int(content.bytes.size); short(name.size); short(0); bytes(name)
        }.array
        directory += ZipWriter(CENTRAL_HEADER_SIZE + name.size).apply {
            int(CENTRAL_SIGNATURE); short(ZIP_VERSION); short(ZIP_VERSION); short(0); short(0); short(0)
            short(DOS_DATE); int(crc); int(content.bytes.size); int(content.bytes.size); short(name.size)
            short(0); short(0); short(0); short(0); int(0); int(offset); bytes(name)
        }.array
        files += local
        files += content.bytes
        offset += local.size + content.bytes.size
    }
    val directorySize = directory.sumOf { it.size }
    val end = ZipWriter(END_SIZE).apply {
        int(END_SIGNATURE); short(0); short(0); short(contents.size); short(contents.size)
        int(directorySize); int(offset); short(0)
    }.array
    return (files + directory + end).reduce { all, part -> all + part }
}

/** Writes little-endian values into an array of [size] bytes. */
private class ZipWriter(size: Int) {
    val array = ByteArray(size)
    private var at = 0

    fun short(value: Int) = repeat(2) { array[at++] = (value shr (8 * it)).toByte() }
    fun int(value: Int) = repeat(4) { array[at++] = (value shr (8 * it)).toByte() }
    fun bytes(value: ByteArray) = value.forEach { array[at++] = it }
}

/** The CRC-32 a zip records for [bytes]. */
private fun crc32Of(bytes: ByteArray): Int {
    var crc = -1
    for (byte in bytes) {
        crc = crc xor (byte.toInt() and 0xFF)
        repeat(8) { crc = if (crc and 1 != 0) (crc ushr 1) xor CRC_POLYNOMIAL else crc ushr 1 }
    }
    return crc.inv()
}

private const val LOCAL_SIGNATURE = 0x04034b50
private const val CENTRAL_SIGNATURE = 0x02014b50
private const val END_SIGNATURE = 0x06054b50
private const val LOCAL_HEADER_SIZE = 30
private const val CENTRAL_HEADER_SIZE = 46
private const val END_SIZE = 22
private const val ZIP_VERSION = 20
// the first of January 1980, the earliest date a zip can record
private const val DOS_DATE = 0x21
private const val CRC_POLYNOMIAL = 0xEDB88320.toInt()
