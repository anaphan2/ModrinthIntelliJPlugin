package dev.remotezip

/** Base class for every error raised by this library. Transport errors from Ktor itself propagate unwrapped. */
open class RemoteZipException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** The server answered a range request without a `Content-Range` header (it ignores `Range`). */
class RangeNotSupportedException(
    message: String = "The server doesn't support range requests",
) : RemoteZipException(message)

/** The server answered with a non-2xx status or an unusable range response. */
class RemoteIOException(
    message: String,
    val statusCode: Int? = null,
    cause: Throwable? = null,
) : RemoteZipException(message, cause)

/** The archive (or a compressed stream inside it) is malformed. */
class CorruptZipException(message: String) : RemoteZipException(message)

/** The archive uses a feature this library doesn't implement (encryption, exotic compression, ...). */
class UnsupportedZipException(message: String) : RemoteZipException(message)

class EntryNotFoundException(val entryName: String) :
    RemoteZipException("There is no entry named '$entryName' in the archive")

class ChecksumException(val entryName: String, val expected: Long, val actual: Long) :
    RemoteZipException("CRC-32 mismatch for '$entryName': expected $expected, got $actual")
