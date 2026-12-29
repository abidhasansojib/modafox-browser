package org.modafox.browser.downloads

import android.content.Context
import org.modafox.browser.R
import org.modafox.browser.mediacapture.download.StreamContainerFormat
import org.modafox.browser.mediacapture.download.StreamDownloadRequest

internal fun resolveFilename(url: String, contentDisposition: String, contentType: String): String =
    DownloadFilenameResolver.resolve(url, contentDisposition, contentType)

internal fun DownloadsActivity.performManualDownload(
    submission: ManualDownloadSubmission,
    userAgent: String,
    onDismiss: () -> Unit,
    onRename: () -> Unit
) = performManualDownload(this, uiState, submission, userAgent, onDismiss, onRename)

internal fun performManualDownload(
    context: Context,
    uiState: DownloadsUiState,
    submission: ManualDownloadSubmission,
    userAgent: String,
    onDismiss: () -> Unit,
    onRename: () -> Unit
) {
    if (submission.startPaused) {
        checkConflictAndEnqueueManual(context, uiState, submission, userAgent, onDismiss, onRename)
        return
    }
    continueManualDownload(context, uiState, submission, userAgent, onDismiss, onRename)
}

internal fun confirmMeteredWarningThenProceed(
    context: Context,
    uiState: DownloadsUiState,
    unmeteredOnly: Boolean,
    onDecided: (effectiveUnmeteredOnly: Boolean) -> Unit
) {
    val cm = context.getSystemService(android.net.ConnectivityManager::class.java)
    val isMetered = cm?.isActiveNetworkMetered ?: false
    if (unmeteredOnly && isMetered) {
        uiState.confirmDialogConfig = org.modafox.browser.ui.listscreen.ConfirmDialogConfig(
            title = context.getString(R.string.download_metered_warning_title),
            message = context.getString(R.string.download_metered_warning_message),
            positiveLabel = context.getString(R.string.action_yes),
            onPositive = { onDecided(false) },
            negativeLabel = context.getString(R.string.action_no),
            onNegative = { onDecided(true) },
            neutralLabel = context.getString(R.string.action_cancel)
        )
        return
    }
    onDecided(unmeteredOnly)
}

private fun continueManualDownload(
    context: Context,
    uiState: DownloadsUiState,
    submission: ManualDownloadSubmission,
    userAgent: String,
    onDismiss: () -> Unit,
    onRename: () -> Unit
) {
    confirmMeteredWarningThenProceed(context, uiState, submission.unmeteredOnly) { effectiveUnmeteredOnly ->
        checkConflictAndEnqueueManual(context, uiState, submission.copy(unmeteredOnly = effectiveUnmeteredOnly), userAgent, onDismiss, onRename)
    }
}

private fun checkConflictAndEnqueueManual(
    context: Context,
    uiState: DownloadsUiState,
    submission: ManualDownloadSubmission,
    userAgent: String,
    onDismiss: () -> Unit,
    onRename: () -> Unit
) {
    val existing = ModaFoxDownloadManager.findActiveDownloadForUrl(submission.url)
    if (existing != null) {
        uiState.confirmDialogConfig = org.modafox.browser.ui.listscreen.ConfirmDialogConfig(
            title = context.getString(R.string.download_already_active_title),
            message = context.getString(R.string.download_already_active_message, existing.filename),
            positiveLabel = context.getString(R.string.action_download_anyway),
            onPositive = {
                checkFilenameConflictAndEnqueueManual(context, uiState, submission, userAgent, onDismiss, onRename)
            },
            negativeLabel = context.getString(R.string.action_cancel)
        )
        return
    }
    checkFilenameConflictAndEnqueueManual(context, uiState, submission, userAgent, onDismiss, onRename)
}

private fun enqueueManualDownload(
    context: Context,
    submission: ManualDownloadSubmission,
    userAgent: String,
    onDismiss: () -> Unit
) {
    if (DownloadFileHelper.isCustomLocationAccessible(context, submission.locationMode, submission.customLocationUri)) onDismiss()
    if (submission.isStream) {
        val request = StreamDownloadRequest(
            format = submission.streamFormat ?: StreamContainerFormat.HLS,
            videoUrl = submission.streamVideoUrl,
            audioUrl = submission.streamAudioUrl,
            subtitleUrl = null,
            pageUrl = "",
            referer = submission.referer,
            cookies = submission.cookies,
            userAgent = userAgent,
            filename = submission.filename,
            estimatedTotalBytes = submission.estimatedTotalBytes,
            speedLimitBytesPerSec = submission.speedLimitBytesPerSec,
            convertTsToMp4 = submission.convertTsToMp4
        )
        ModaFoxDownloadManager.enqueueStream(
            context = context,
            request = request,
            videoWidth = submission.streamVideoWidth,
            videoHeight = submission.streamVideoHeight,
            videoBandwidth = submission.streamVideoBandwidth,
            audioBandwidth = submission.streamAudioBandwidth,
            primaryIsAudio = submission.streamPrimaryIsAudio,
            locationMode = submission.locationMode,
            customLocationUri = submission.customLocationUri,
            categorizeEnabled = submission.categorizeEnabled,
            startPaused = submission.startPaused
        )
        return
    }
    ModaFoxDownloadManager.enqueue(
        context, submission.url, submission.filename, userAgent, submission.referer, submission.cookies,
        submission.retryEnabled, submission.unmeteredOnly, DownloadAutoTuner.AUTO, DownloadAutoTuner.AUTO,
        submission.speedLimitBytesPerSec, submission.locationMode, submission.customLocationUri, submission.scheduledStartAtMillis,
        submission.categorizeEnabled, startPaused = submission.startPaused
    )
}

private fun checkFilenameConflictAndEnqueueManual(
    context: Context,
    uiState: DownloadsUiState,
    submission: ManualDownloadSubmission,
    userAgent: String,
    onDismiss: () -> Unit,
    onRename: () -> Unit
) {
    val fileExists = DownloadFileHelper.targetExists(
        context, submission.filename, submission.locationMode, submission.customLocationUri, submission.categorizeEnabled
    )
    if (!fileExists) {
        enqueueManualDownload(context, submission, userAgent, onDismiss)
        return
    }
    uiState.conflictDialogRequest = resolveDownloadConflict(context, !hasUnfinishedDownloadNamed(submission.filename), DownloadConflictDialogRequest(
        onAddDuplicate = {
            enqueueManualDownload(context, submission, userAgent, onDismiss)
        },
        onOverride = {
            deleteExistingManual(context, submission.filename, submission.locationMode, submission.customLocationUri, submission.categorizeEnabled)
            enqueueManualDownload(context, submission, userAgent, onDismiss)
        },
        onRename = onRename
    ))
}

private fun deleteExistingManual(
    context: Context,
    filename: String,
    locationMode: String,
    customLocationUri: String?,
    categorizeEnabled: Boolean
) {
    val matchingIds = ModaFoxDownloadManager.downloadsFlow.value.filter { it.filename == filename }.map { it.id }
    matchingIds.forEach { ModaFoxDownloadManager.remove(context, it, deleteFile = true) }
    DownloadFileHelper.deleteTargetFile(context, filename, locationMode, customLocationUri, categorizeEnabled)
}
