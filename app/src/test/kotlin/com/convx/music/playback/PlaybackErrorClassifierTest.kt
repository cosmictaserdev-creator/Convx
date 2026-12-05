/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.playback

import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.upstream.Loader
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@androidx.annotation.OptIn(UnstableApi::class)
class PlaybackErrorClassifierTest {

    private fun errorOf(code: Int, cause: Throwable? = null, message: String = "") =
        PlaybackException(message, cause, code)

    @Test
    fun `classifies decoder reclaim before generic decoder init failure`() {
        val reclaim = errorOf(
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            cause = RuntimeException("codec reclaimed by resource manager")
        )
        assertEquals(PlaybackErrorType.DecoderReclaim, PlaybackErrorClassifier.classify(reclaim, isNetworkConnected = true))

        val ordinaryInitFailure = errorOf(PlaybackException.ERROR_CODE_DECODER_INIT_FAILED, cause = RuntimeException("no codec found"))
        assertEquals(PlaybackErrorType.Other, PlaybackErrorClassifier.classify(ordinaryInitFailure, isNetworkConnected = true))
    }

    @Test
    fun `classifies audio renderer before network when both could apply`() {
        val audioTrack = errorOf(PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED)
        assertEquals(PlaybackErrorType.AudioRenderer, PlaybackErrorClassifier.classify(audioTrack, isNetworkConnected = false))
    }

    @Test
    fun `falls back to network type when offline regardless of error code`() {
        val unrelated = errorOf(PlaybackException.ERROR_CODE_REMOTE_ERROR)
        assertEquals(PlaybackErrorType.Network, PlaybackErrorClassifier.classify(unrelated, isNetworkConnected = false))
        assertEquals(PlaybackErrorType.Other, PlaybackErrorClassifier.classify(unrelated, isNetworkConnected = true))
    }

    @Test
    fun `detects page reload error via message keyword across languages`() {
        val reload = errorOf(PlaybackException.ERROR_CODE_REMOTE_ERROR, message = "The page needs to be reloaded")
        assertEquals(PlaybackErrorType.PageReload, PlaybackErrorClassifier.classify(reload, isNetworkConnected = true))
    }

    @Test
    fun `classifies Matroska varint error as parsing both online and offline`() {
        val loaderWrapped = errorOf(
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            cause = Loader.UnexpectedLoaderException(
                IllegalStateException("No valid varint length mask found"),
            ),
        )
        assertTrue(PlaybackErrorClassifier.isMatroskaVarintError(loaderWrapped))
        assertTrue(PlaybackErrorClassifier.isParsingError(loaderWrapped))
        assertEquals(PlaybackErrorType.Parsing, PlaybackErrorClassifier.classify(loaderWrapped, isNetworkConnected = true))
        assertEquals(PlaybackErrorType.Parsing, PlaybackErrorClassifier.classify(loaderWrapped, isNetworkConnected = false))

        val ioWrapped = errorOf(
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            cause = IOException("load failed", IllegalStateException("no valid varint length mask found")),
        )
        assertTrue(PlaybackErrorClassifier.isMatroskaVarintError(ioWrapped))
        assertTrue(PlaybackErrorClassifier.isParsingError(ioWrapped))
        assertEquals(PlaybackErrorType.Parsing, PlaybackErrorClassifier.classify(ioWrapped, isNetworkConnected = true))
        assertEquals(PlaybackErrorType.Parsing, PlaybackErrorClassifier.classify(ioWrapped, isNetworkConnected = false))
    }

    @Test
    fun `falls back to AAC on Matroska varint error with Opus WebM or null format metadata`() {
        val varintError = errorOf(
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            cause = Loader.UnexpectedLoaderException(
                IllegalStateException("No valid varint length mask found"),
            ),
        )

        assertTrue(
            PlaybackErrorClassifier.shouldFallbackToAac(
                error = varintError,
                sampleMimeType = MimeTypes.AUDIO_OPUS,
                containerMimeType = MimeTypes.AUDIO_WEBM,
                codecs = "opus",
                isDirectMedia = false,
                isDownloaded = false,
            ),
        )
        assertTrue(
            PlaybackErrorClassifier.shouldFallbackToAac(
                error = varintError,
                sampleMimeType = null,
                containerMimeType = null,
                codecs = null,
                isDirectMedia = false,
                isDownloaded = false,
            ),
        )
    }

    @Test
    fun `falls back to AAC on WebM Opus parsing and decoder errors`() {
        val malformed = errorOf(PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED)

        assertTrue(
            PlaybackErrorClassifier.shouldFallbackToAac(
                error = malformed,
                sampleMimeType = MimeTypes.AUDIO_OPUS,
                containerMimeType = null,
                codecs = null,
                isDirectMedia = false,
                isDownloaded = false,
            ),
        )
        assertTrue(
            PlaybackErrorClassifier.shouldFallbackToAac(
                error = malformed,
                sampleMimeType = null,
                containerMimeType = MimeTypes.AUDIO_WEBM,
                codecs = null,
                isDirectMedia = false,
                isDownloaded = false,
            ),
        )
        assertTrue(
            PlaybackErrorClassifier.shouldFallbackToAac(
                error = malformed,
                sampleMimeType = null,
                containerMimeType = MimeTypes.VIDEO_WEBM,
                codecs = null,
                isDirectMedia = false,
                isDownloaded = false,
            ),
        )
        assertTrue(
            PlaybackErrorClassifier.shouldFallbackToAac(
                error = malformed,
                sampleMimeType = null,
                containerMimeType = "application/x-matroska",
                codecs = null,
                isDirectMedia = false,
                isDownloaded = false,
            ),
        )
        assertTrue(
            PlaybackErrorClassifier.shouldFallbackToAac(
                error = malformed,
                sampleMimeType = null,
                containerMimeType = null,
                codecs = "opus",
                isDirectMedia = false,
                isDownloaded = false,
            ),
        )

        for (code in PlaybackErrorClassifier.DECODER_FAILURE_CODES) {
            assertTrue(
                "Expected AAC fallback for decoder error code $code",
                PlaybackErrorClassifier.shouldFallbackToAac(
                    error = errorOf(code),
                    sampleMimeType = MimeTypes.AUDIO_OPUS,
                    containerMimeType = MimeTypes.AUDIO_WEBM,
                    codecs = "opus",
                    isDirectMedia = false,
                    isDownloaded = false,
                ),
            )
        }
    }

    @Test
    fun `does not fall back to AAC for unrelated IO errors non-Opus formats direct media or downloads`() {
        val genericIo = errorOf(
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            cause = IOException("Connection reset"),
        )
        assertFalse(PlaybackErrorClassifier.isMatroskaVarintError(genericIo))
        assertFalse(
            PlaybackErrorClassifier.shouldFallbackToAac(
                error = genericIo,
                sampleMimeType = MimeTypes.AUDIO_OPUS,
                containerMimeType = MimeTypes.AUDIO_WEBM,
                codecs = "opus",
                isDirectMedia = false,
                isDownloaded = false,
            ),
        )

        val unrelatedIllegalState = errorOf(
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            cause = Loader.UnexpectedLoaderException(IllegalStateException("Unexpected state")),
        )
        assertFalse(PlaybackErrorClassifier.isMatroskaVarintError(unrelatedIllegalState))
        assertFalse(
            PlaybackErrorClassifier.shouldFallbackToAac(
                error = unrelatedIllegalState,
                sampleMimeType = MimeTypes.AUDIO_OPUS,
                containerMimeType = MimeTypes.AUDIO_WEBM,
                codecs = "opus",
                isDirectMedia = false,
                isDownloaded = false,
            ),
        )

        val malformed = errorOf(PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED)
        val decoderFailed = errorOf(PlaybackException.ERROR_CODE_DECODING_FAILED)

        assertFalse(
            PlaybackErrorClassifier.shouldFallbackToAac(
                error = malformed,
                sampleMimeType = MimeTypes.AUDIO_AAC,
                containerMimeType = MimeTypes.AUDIO_MP4,
                codecs = "mp4a.40.2",
                isDirectMedia = false,
                isDownloaded = false,
            ),
        )
        assertFalse(
            PlaybackErrorClassifier.shouldFallbackToAac(
                error = decoderFailed,
                sampleMimeType = MimeTypes.AUDIO_AAC,
                containerMimeType = MimeTypes.AUDIO_MP4,
                codecs = "mp4a.40.2",
                isDirectMedia = false,
                isDownloaded = false,
            ),
        )
        assertFalse(
            PlaybackErrorClassifier.shouldFallbackToAac(
                error = malformed,
                sampleMimeType = MimeTypes.AUDIO_FLAC,
                containerMimeType = MimeTypes.AUDIO_FLAC,
                codecs = "fLaC",
                isDirectMedia = false,
                isDownloaded = false,
            ),
        )
        assertFalse(
            PlaybackErrorClassifier.shouldFallbackToAac(
                error = decoderFailed,
                sampleMimeType = MimeTypes.AUDIO_FLAC,
                containerMimeType = MimeTypes.AUDIO_FLAC,
                codecs = "fLaC",
                isDirectMedia = false,
                isDownloaded = false,
            ),
        )

        val varintError = errorOf(
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            cause = Loader.UnexpectedLoaderException(
                IllegalStateException("No valid varint length mask found"),
            ),
        )
        assertFalse(
            PlaybackErrorClassifier.shouldFallbackToAac(
                error = varintError,
                sampleMimeType = MimeTypes.AUDIO_OPUS,
                containerMimeType = MimeTypes.AUDIO_WEBM,
                codecs = "opus",
                isDirectMedia = true,
                isDownloaded = false,
            ),
        )
        assertFalse(
            PlaybackErrorClassifier.shouldFallbackToAac(
                error = varintError,
                sampleMimeType = MimeTypes.AUDIO_OPUS,
                containerMimeType = MimeTypes.AUDIO_WEBM,
                codecs = "opus",
                isDirectMedia = false,
                isDownloaded = true,
            ),
        )
        assertFalse(
            PlaybackErrorClassifier.shouldFallbackToAac(
                error = decoderFailed,
                sampleMimeType = MimeTypes.AUDIO_OPUS,
                containerMimeType = MimeTypes.AUDIO_WEBM,
                codecs = "opus",
                isDirectMedia = true,
                isDownloaded = false,
            ),
        )
        assertFalse(
            PlaybackErrorClassifier.shouldFallbackToAac(
                error = malformed,
                sampleMimeType = MimeTypes.AUDIO_OPUS,
                containerMimeType = MimeTypes.AUDIO_WEBM,
                codecs = "opus",
                isDirectMedia = false,
                isDownloaded = true,
            ),
        )
    }
}
