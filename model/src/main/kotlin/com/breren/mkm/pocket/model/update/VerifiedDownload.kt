/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 11:18:07.478164
+ Revised: 	2026/12/14 23:00:39.534438
*/

/*
 * Receives an update's APK and proves it before anything installs it: the
 * bytes stream into a `mkm-pocket-update-*` file in the update folder,
 * hashed as they arrive (BLAKE3 and BLAKE2b-512), within the size and time
 * limits; then the BLAKE3 hash must equal the `.b3` and minisign's first
 * signature must hold for the bytes. Any failure deletes the file. The
 * signature statement was already checked before the download started
 * (Updater.kt); the HTTP part is :platform's (ForgeUpdateSource).
 */
package com.breren.mkm.pocket.model.update

import com.breren.mkm.pocket.model.logging.Logger
import com.breren.mkm.pocket.model.time.Clock
import com.breren.mkm.pocket.model.update.signature.FileHashes
import com.breren.mkm.pocket.model.update.signature.Minisig
import com.breren.mkm.pocket.model.update.signature.Minisign
import com.breren.mkm.pocket.model.update.signature.ReleaseKey
import com.breren.mkm.pocket.model.update.signature.SignatureException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.SocketTimeoutException
import java.time.Duration
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

/** The download limits: size, and total time (a stalled read is the HTTP client's 60 s read timeout). */
data class DownloadLimits(
    val maxBytes: Long = MAX_DOWNLOAD_BYTES,
    val maxTime: Duration = MAX_DOWNLOAD_TIME,
) {
    companion object {
        /** 200 MiB. */
        const val MAX_DOWNLOAD_BYTES: Long = 200L * 1024 * 1024
        val MAX_DOWNLOAD_TIME: Duration = Duration.ofMinutes(30)
    }
}

/** What the received bytes must match: the `.b3` hash and the signature (already checked for its statement). */
class DownloadProof(
    val blake3Hex: String,
    val signature: Minisig,
    val key: ReleaseKey,
)

/** Set to stop a download; what is waiting on the network is stopped at once ([onCancel]). A fresh one per download. */
class CancelFlag {
    private val cancelled = AtomicBoolean(false)
    private val actions = CopyOnWriteArrayList<() -> Unit>()

    val isCancelled: Boolean
        get() = cancelled.get()

    fun cancel() {
        if (cancelled.compareAndSet(false, true)) actions.forEach { it() }
    }

    /** Runs [action] when cancelled, at once if already (it may run twice: keep it idempotent); returns its removal. */
    fun onCancel(action: () -> Unit): () -> Unit {
        actions += action
        if (isCancelled) action()
        return { actions -= action }
    }
}

/** Download progress, reported once per whole percent (or per MiB when the size is unknown). */
fun interface DownloadProgress {
    fun report(
        received: Long,
        total: Long?,
    )
}

/** Streams, hashes and verifies one download into [folder], on [io] (reading blocks: never the screen's thread). */
class VerifiedDownload(
    private val folder: File,
    private val clock: Clock,
    private val log: Logger,
    private val limits: DownloadLimits = DownloadLimits(),
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    /** Opens the download with [open] and [receive]s it, both on [io]. */
    suspend fun fetch(
        open: suspend () -> DownloadBody,
        proof: DownloadProof,
        cancel: CancelFlag,
        progress: DownloadProgress,
    ): File = withContext(io) { receive(opened(open, cancel), proof, cancel, progress) }

    // A Cancel while the server hasn't answered yet stops the request at once, not at its timeout.
    private suspend fun opened(
        open: suspend () -> DownloadBody,
        cancel: CancelFlag,
    ): DownloadBody =
        coroutineScope {
            val opening = async { open() }
            val remove = cancel.onCancel { opening.cancel() }
            try {
                opening.await()
            } catch (error: CancellationException) {
                if (cancel.isCancelled) throw UpdateException(UpdateFailure.Cancelled, error)
                throw error
            } finally {
                remove()
            }
        }

    /** The verified file, or [UpdateException]; nothing is left behind on failure. */
    fun receive(
        body: DownloadBody,
        proof: DownloadProof,
        cancel: CancelFlag,
        progress: DownloadProgress,
    ): File {
        // A Cancel during a stalled read aborts the request, so the read fails at once instead of at its timeout.
        val remove = cancel.onCancel(body::abort)
        try {
            return save(body, proof, cancel, progress)
        } finally {
            remove()
            // Closed on every path, the early refusals included, so no connection is left open. A body that fails
            // to close changes nothing about the file (its signature and hash are checked): logged, never the
            // download's failure, so a verified file isn't reported as an unexpected error.
            runCatching { body.close() }
                .onFailure { log.warn("download_not_closed", "error" to it.javaClass.simpleName) }
        }
    }

    private fun save(
        body: DownloadBody,
        proof: DownloadProof,
        cancel: CancelFlag,
        progress: DownloadProgress,
    ): File {
        val declared = body.declaredLength
        if (declared != null && declared > limits.maxBytes) fail(NetworkReason.TooLarge)
        val file = newFile()
        // Deleted on every failure, unexpected ones (a cancellation, a runtime error) included.
        var verified = false
        try {
            val hashes = stream(body, file, cancel, progress)
            verify(hashes, proof)
            stopIfCancelled(cancel)
            log.info("download_verified", "bytes" to file.length())
            verified = true
            return file
        } catch (error: IOException) {
            throw notSaved(error)
        } finally {
            if (!verified) deleteQuietly(file)
        }
    }

    /** The file the download goes to; a full or unwritable folder is a Storage failure, never a crash. */
    private fun newFile(): File =
        try {
            folder.mkdirs()
            File.createTempFile(UpdateFolder.PREFIX, ".apk", folder)
        } catch (error: IOException) {
            throw notSaved(error)
        }

    private fun notSaved(error: IOException): UpdateException {
        log.error("download_not_saved", error)
        return UpdateException(UpdateFailure.Storage(error.message.orEmpty()), error)
    }

    private fun stream(
        body: DownloadBody,
        file: File,
        cancel: CancelFlag,
        progress: DownloadProgress,
    ): FileHashes {
        val hashes = FileHashes()
        val meter = ProgressMeter(body.declaredLength, progress)
        val deadline = clock.now().plus(limits.maxTime)
        val buffer = ByteArray(FileHashes.CHUNK)
        FileOutputStream(file).use { out ->
            var received = 0L
            while (true) {
                stopIfCancelled(cancel)
                if (clock.now().isAfter(deadline)) fail(NetworkReason.TimedOut)
                val read = readChunk(body, buffer, cancel)
                if (read < 0) break
                received += read
                if (received > limits.maxBytes) fail(NetworkReason.TooLarge)
                out.write(buffer, 0, read)
                hashes.update(buffer, read)
                meter.advance(received)
            }
            out.fd.sync()
            if (body.declaredLength != null && received != body.declaredLength) fail(NetworkReason.CutShort)
        }
        return hashes
    }

    private fun readChunk(
        body: DownloadBody,
        buffer: ByteArray,
        cancel: CancelFlag,
    ): Int =
        try {
            body.stream.read(buffer)
        } catch (error: SocketTimeoutException) {
            throw readFailure(cancel, NetworkReason.TimedOut, error)
        } catch (error: IOException) {
            throw readFailure(cancel, NetworkReason.ConnectionFailed, error)
        }

    // A read the Cancel aborted is a cancel, not a network problem.
    private fun readFailure(
        cancel: CancelFlag,
        reason: NetworkReason,
        error: IOException,
    ): UpdateException =
        UpdateException(if (cancel.isCancelled) UpdateFailure.Cancelled else UpdateFailure.Network(reason), error)

    private fun verify(
        hashes: FileHashes,
        proof: DownloadProof,
    ) {
        val digests = hashes.finish()
        if (!digests.blake3Hex.equals(proof.blake3Hex, ignoreCase = true)) {
            log.error("checksum_mismatch", null)
            throw UpdateException(UpdateFailure.ChecksumMismatch)
        }
        try {
            Minisign.checkFile(proof.signature, proof.key, digests.blake2b512)
        } catch (error: SignatureException) {
            log.error("signature_refused", error)
            throw UpdateException(UpdateFailure.NotSigned, error)
        }
    }

    private fun deleteQuietly(file: File) {
        if (file.exists() && !file.delete()) log.warn("leftover_not_deleted", "file" to file.name)
    }

    private fun stopIfCancelled(cancel: CancelFlag) {
        if (cancel.isCancelled) throw UpdateException(UpdateFailure.Cancelled)
    }

    private fun fail(reason: NetworkReason): Nothing = throw UpdateException(UpdateFailure.Network(reason))

    private class ProgressMeter(
        private val total: Long?,
        private val progress: DownloadProgress,
    ) {
        private var lastStep = -1L

        fun advance(received: Long) {
            val step = if (total != null && total > 0) received * PERCENT / total else received / MIB
            if (step != lastStep) {
                lastStep = step
                progress.report(received, total)
            }
        }
    }

    private companion object {
        const val PERCENT = 100L
        const val MIB = 1024L * 1024
    }
}

/** The folder downloads go to, and its cleanup at start. */
object UpdateFolder {
    const val PREFIX = "mkm-pocket-update-"

    /** Leftover downloads older than this are deleted at start; a younger one may be a live download. */
    val LEFTOVER_AGE: Duration = Duration.ofMinutes(40)

    /** Deletes this app's downloads in [folder] older than [LEFTOVER_AGE]; other files stay. Returns how many went. */
    fun sweep(
        folder: File,
        clock: Clock,
        log: Logger,
    ): Int {
        val cutoff = clock.now().minus(LEFTOVER_AGE).toEpochMilli()
        val old =
            folder.listFiles().orEmpty().filter {
                it.isFile &&
                    it.name.startsWith(
                        PREFIX,
                    ) && it.lastModified() < cutoff
            }
        return old.count { file ->
            file.delete().also { deleted -> if (!deleted) log.warn("leftover_not_deleted", "file" to file.name) }
        }
    }
}
