package com.example.data

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.model.BatchApplyResult
import com.example.model.CompressPdfResult
import com.example.model.OcrRunResult
import com.example.model.OfficeExportResult
import com.example.model.ZipExportResult
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class BgJobType {
  OCR,
  OFFICE_EXPORT,
  COMPRESS_PDF,
  ZIP_EXPORT,
  PDF_EXPORT,
  BATCH_APPLY,
}

data class BgJobProgress(
  val jobId: String,
  val type: BgJobType,
  val title: String,
  val detail: String,
  val current: Int = 0,
  val total: Int = 0,
  val indeterminate: Boolean = false,
)

sealed interface BgCompletedResult {
  data class OcrDone(
    val docId: String,
    val pageIndex: Int,
    val runResult: OcrRunResult,
  ) : BgCompletedResult

  data class OfficeDone(
    val docId: String,
    val result: OfficeExportResult,
  ) : BgCompletedResult

  data class CompressDone(
    val docId: String,
    val result: CompressPdfResult,
  ) : BgCompletedResult

  data class ZipDone(
    val result: ZipExportResult,
  ) : BgCompletedResult

  data class PdfExportDone(
    val docId: String,
    val docName: String,
    val filePath: String,
    val savedToDownloads: Boolean,
    val pageCount: Int,
    val forShareSheet: Boolean,
  ) : BgCompletedResult

  data class BatchApplyDone(
    val result: BatchApplyResult,
  ) : BgCompletedResult
}

sealed interface BgJobOutcome {
  data class Completed(
    val result: BgCompletedResult,
    val notifTitle: String,
    val notifBody: String,
  ) : BgJobOutcome

  data class Failed(
    val message: String,
  ) : BgJobOutcome

  data object Cancelled : BgJobOutcome
}

data class BgCompletedEntry(
  val jobId: String,
  val type: BgJobType,
  val result: BgCompletedResult? = null,
  val errorMessage: String? = null,
  val wasCancelled: Boolean = false,
)

fun interface BgProgressReporter {
  fun update(detail: String, current: Int, total: Int, indeterminate: Boolean)
}

object BackgroundJobCoordinator {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private val _activeProgress = MutableStateFlow<BgJobProgress?>(null)
  val activeProgress: StateFlow<BgJobProgress?> = _activeProgress.asStateFlow()

  private val _completedEvents = MutableSharedFlow<BgCompletedEntry>(extraBufferCapacity = 16)
  val completedEvents: SharedFlow<BgCompletedEntry> = _completedEvents.asSharedFlow()

  private val completedStore = ConcurrentHashMap<String, BgCompletedEntry>()

  private val lock = Any()
  private var currentJob: Job? = null
  private var currentJobId: String? = null
  private var cancelHook: (() -> Unit)? = null
  val cancelledFlag = AtomicBoolean(false)

  fun startJob(
    context: Context,
    jobId: String,
    type: BgJobType,
    title: String,
    initialDetail: String,
    initialTotal: Int,
    initialIndeterminate: Boolean = initialTotal <= 0,
    onCancelHook: (() -> Unit)? = null,
    block: suspend (reporter: BgProgressReporter, isCancelled: () -> Boolean) -> BgJobOutcome,
  ) {
    val appCtx = context.applicationContext
    val initialProgress =
      BgJobProgress(
        jobId = jobId,
        type = type,
        title = title,
        detail = initialDetail,
        current = 0,
        total = initialTotal.coerceAtLeast(0),
        indeterminate = initialIndeterminate,
      )

    synchronized(lock) {
      cancelledFlag.set(true)
      try {
        cancelHook?.invoke()
      } catch (_: Exception) {}
      currentJob?.cancel()
      cancelledFlag.set(false)
      cancelHook = onCancelHook
      currentJobId = jobId
      _activeProgress.value = initialProgress
    }

    BackgroundProcessingService.startOrUpdateForeground(appCtx, initialProgress)

    val launched =
      scope.launch {
        val reporter = BgProgressReporter { detail, current, total, indeterminate ->
          if (cancelledFlag.get() || currentJobId != jobId) return@BgProgressReporter
          val next =
            BgJobProgress(
              jobId = jobId,
              type = type,
              title = title,
              detail = detail,
              current = current.coerceAtLeast(0),
              total = total.coerceAtLeast(0),
              indeterminate = indeterminate || total <= 0,
            )
          _activeProgress.value = next
          BackgroundProcessingService.updateProgressNotification(appCtx, next)
        }

        try {
          when (val outcome = block(reporter) { cancelledFlag.get() || currentJobId != jobId }) {
            is BgJobOutcome.Completed -> {
              if (cancelledFlag.get() || currentJobId != jobId) {
                finishCancelled(appCtx, jobId, type, emitEvent = false)
                return@launch
              }
              val entry = BgCompletedEntry(jobId = jobId, type = type, result = outcome.result)
              recordCompletedResult(jobId, entry)
              clearActiveIfMatches(jobId)
              _completedEvents.tryEmit(entry)
              BackgroundProcessingService.finishWithResultNotification(
                context = appCtx,
                jobId = jobId,
                title = outcome.notifTitle,
                body = outcome.notifBody,
              )
            }
            is BgJobOutcome.Failed -> {
              if (cancelledFlag.get() || currentJobId != jobId) {
                finishCancelled(appCtx, jobId, type, emitEvent = false)
                return@launch
              }
              val entry = BgCompletedEntry(jobId = jobId, type = type, errorMessage = outcome.message)
              recordCompletedResult(jobId, entry)
              clearActiveIfMatches(jobId)
              _completedEvents.tryEmit(entry)
              BackgroundProcessingService.finishWithResultNotification(
                context = appCtx,
                jobId = jobId,
                title = appCtx.getString(R.string.bg_notif_failed_title),
                body = outcome.message,
              )
            }
            is BgJobOutcome.Cancelled -> {
              finishCancelled(appCtx, jobId, type, emitEvent = true)
            }
          }
        } catch (_: CancellationException) {
          finishCancelled(appCtx, jobId, type, emitEvent = false)
        } catch (t: Throwable) {
          if (cancelledFlag.get()) {
            finishCancelled(appCtx, jobId, type, emitEvent = false)
          } else {
            val msg =
              t.localizedMessage?.takeIf { it.isNotBlank() }
                ?: appCtx.getString(R.string.export_error_generic)
            val entry = BgCompletedEntry(jobId = jobId, type = type, errorMessage = msg)
            recordCompletedResult(jobId, entry)
            clearActiveIfMatches(jobId)
            _completedEvents.tryEmit(entry)
            BackgroundProcessingService.stopAndClearProgressNotification(appCtx)
          }
        }
      }

    synchronized(lock) {
      if (currentJobId == jobId) {
        currentJob = launched
      }
    }
  }

  private fun clearActiveIfMatches(jobId: String) {
    synchronized(lock) {
      if (currentJobId == jobId) {
        _activeProgress.value = null
        cancelHook = null
        currentJob = null
        currentJobId = null
      }
    }
  }

  private fun finishCancelled(context: Context, jobId: String, type: BgJobType, emitEvent: Boolean) {
    clearActiveIfMatches(jobId)
    BackgroundProcessingService.stopAndClearProgressNotification(context)
    if (emitEvent) {
      _completedEvents.tryEmit(BgCompletedEntry(jobId = jobId, type = type, wasCancelled = true))
    }
  }

  fun cancelActiveJob(context: Context) {
    val appCtx = context.applicationContext
    val cancelledType: BgJobType?
    val cancelledId: String?
    synchronized(lock) {
      val active = _activeProgress.value
      cancelledType = active?.type
      cancelledId = active?.jobId ?: currentJobId
      cancelledFlag.set(true)
      try {
        cancelHook?.invoke()
      } catch (_: Exception) {}
      currentJob?.cancel()
      currentJob = null
      currentJobId = null
      cancelHook = null
      _activeProgress.value = null
    }
    BackgroundProcessingService.stopAndClearProgressNotification(appCtx)
    if (cancelledId != null && cancelledType != null) {
      _completedEvents.tryEmit(
        BgCompletedEntry(jobId = cancelledId, type = cancelledType, wasCancelled = true)
      )
    }
  }

  fun getCompletedResult(jobId: String): BgCompletedEntry? = completedStore[jobId]

  fun recordCompletedResult(jobId: String, entry: BgCompletedEntry) {
    if (completedStore.size > 16) {
      val firstKey = completedStore.keys.firstOrNull()
      if (firstKey != null) completedStore.remove(firstKey)
    }
    completedStore[jobId] = entry
  }

  fun consumeCompletedResult(jobId: String): BgCompletedEntry? = completedStore.remove(jobId)
}

class BackgroundProcessingService : Service() {

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    ensureChannels(this)
    when (intent?.action) {
      ACTION_CANCEL -> {
        BackgroundJobCoordinator.cancelActiveJob(this)
        try {
          ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
          NotificationManagerCompat.from(this).cancel(NOTIF_ID_PROGRESS)
        } catch (_: Exception) {}
        stopSelf()
        return START_NOT_STICKY
      }
      ACTION_UPDATE -> {
        val active = BackgroundJobCoordinator.activeProgress.value
        if (active == null) {
          ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
          NotificationManagerCompat.from(this).cancel(NOTIF_ID_PROGRESS)
          stopSelf()
          return START_NOT_STICKY
        }
        val notif = buildProgressNotification(this, active)
        startForegroundCompat(notif)
        return START_NOT_STICKY
      }
      else -> {
        val active =
          BackgroundJobCoordinator.activeProgress.value
            ?: BgJobProgress(
              jobId = intent?.getStringExtra(EXTRA_JOB_ID).orEmpty(),
              type = BgJobType.PDF_EXPORT,
              title = intent?.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { getString(R.string.app_name) },
              detail = intent?.getStringExtra(EXTRA_DETAIL).orEmpty().ifBlank { getString(R.string.working_indicator) },
              current = intent?.getIntExtra(EXTRA_CURRENT, 0) ?: 0,
              total = intent?.getIntExtra(EXTRA_TOTAL, 0) ?: 0,
              indeterminate = intent?.getBooleanExtra(EXTRA_INDETERMINATE, true) ?: true,
            )
        val notif = buildProgressNotification(this, active)
        startForegroundCompat(notif)
        return START_NOT_STICKY
      }
    }
  }

  private fun startForegroundCompat(notification: Notification) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      ServiceCompat.startForeground(
        this,
        NOTIF_ID_PROGRESS,
        notification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
      )
    } else {
      startForeground(NOTIF_ID_PROGRESS, notification)
    }
  }

  override fun onDestroy() {
    super.onDestroy()
    try {
      NotificationManagerCompat.from(this).cancel(NOTIF_ID_PROGRESS)
    } catch (_: Exception) {}
  }

  companion object {
    const val CHANNEL_PROGRESS_ID = "ans_bg_progress"
    const val CHANNEL_RESULT_ID = "ans_bg_result"
    const val NOTIF_ID_PROGRESS = 4101
    const val EXTRA_OPEN_BG_JOB_ID = "extra_open_bg_job_id"

    private const val ACTION_START = "com.ansscan.app.action.BG_START"
    private const val ACTION_UPDATE = "com.ansscan.app.action.BG_UPDATE"
    private const val ACTION_CANCEL = "com.ansscan.app.action.BG_CANCEL"

    private const val EXTRA_JOB_ID = "extra_job_id"
    private const val EXTRA_TITLE = "extra_title"
    private const val EXTRA_DETAIL = "extra_detail"
    private const val EXTRA_CURRENT = "extra_current"
    private const val EXTRA_TOTAL = "extra_total"
    private const val EXTRA_INDETERMINATE = "extra_indeterminate"

    fun ensureChannels(context: Context) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_PROGRESS_ID) == null) {
          val progressChannel =
            NotificationChannel(
              CHANNEL_PROGRESS_ID,
              context.getString(R.string.bg_channel_progress_name),
              NotificationManager.IMPORTANCE_LOW,
            ).apply {
              description = context.getString(R.string.bg_channel_progress_desc)
              setShowBadge(false)
            }
          manager.createNotificationChannel(progressChannel)
        }
        if (manager.getNotificationChannel(CHANNEL_RESULT_ID) == null) {
          val resultChannel =
            NotificationChannel(
              CHANNEL_RESULT_ID,
              context.getString(R.string.bg_channel_result_name),
              NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
              description = context.getString(R.string.bg_channel_result_desc)
            }
          manager.createNotificationChannel(resultChannel)
        }
      }
    }

    fun startOrUpdateForeground(context: Context, progress: BgJobProgress) {
      ensureChannels(context)
      val intent =
        Intent(context, BackgroundProcessingService::class.java).apply {
          action = ACTION_START
          putExtra(EXTRA_JOB_ID, progress.jobId)
          putExtra(EXTRA_TITLE, progress.title)
          putExtra(EXTRA_DETAIL, progress.detail)
          putExtra(EXTRA_CURRENT, progress.current)
          putExtra(EXTRA_TOTAL, progress.total)
          putExtra(EXTRA_INDETERMINATE, progress.indeterminate)
        }
      try {
        ContextCompat.startForegroundService(context, intent)
      } catch (_: Exception) {
        // Fallback if OS temporarily restricts FGS launch
        updateProgressNotification(context, progress)
      }
    }

    fun updateProgressNotification(context: Context, progress: BgJobProgress) {
      ensureChannels(context)
      if (!canPostNotifications(context)) return
      try {
        val notif = buildProgressNotification(context, progress)
        NotificationManagerCompat.from(context).notify(NOTIF_ID_PROGRESS, notif)
      } catch (_: SecurityException) {
      } catch (_: Exception) {}
    }

    fun stopAndClearProgressNotification(context: Context) {
      try {
        NotificationManagerCompat.from(context).cancel(NOTIF_ID_PROGRESS)
      } catch (_: Exception) {}
      try {
        context.stopService(Intent(context, BackgroundProcessingService::class.java))
      } catch (_: Exception) {}
    }

    fun finishWithResultNotification(
      context: Context,
      jobId: String,
      title: String,
      body: String,
    ) {
      stopAndClearProgressNotification(context)
      ensureChannels(context)
      if (!canPostNotifications(context)) return
      val openIntent =
        Intent(context, MainActivity::class.java).apply {
          action = Intent.ACTION_VIEW
          flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
          putExtra(EXTRA_OPEN_BG_JOB_ID, jobId)
        }
      val openPending =
        PendingIntent.getActivity(
          context,
          jobId.hashCode(),
          openIntent,
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
      val resultNotif =
        NotificationCompat.Builder(context, CHANNEL_RESULT_ID)
          .setSmallIcon(R.drawable.ic_notif_scan)
          .setContentTitle(title)
          .setContentText(body)
          .setStyle(NotificationCompat.BigTextStyle().bigText(body))
          .setAutoCancel(true)
          .setContentIntent(openPending)
          .setPriority(NotificationCompat.PRIORITY_DEFAULT)
          .build()
      try {
        val notifId = 4200 + (jobId.hashCode() and 0x0FFF)
        NotificationManagerCompat.from(context).notify(notifId, resultNotif)
      } catch (_: SecurityException) {
      } catch (_: Exception) {}
    }

    private fun buildProgressNotification(
      context: Context,
      progress: BgJobProgress,
    ): Notification {
      val openAppIntent =
        Intent(context, MainActivity::class.java).apply {
          action = Intent.ACTION_VIEW
          flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
      val openPending =
        PendingIntent.getActivity(
          context,
          0,
          openAppIntent,
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
      val cancelIntent =
        Intent(context, BackgroundProcessingService::class.java).apply {
          action = ACTION_CANCEL
        }
      val cancelPending =
        PendingIntent.getService(
          context,
          1,
          cancelIntent,
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

      val maxVal = progress.total.coerceAtLeast(1)
      val curVal = progress.current.coerceIn(0, maxVal)
      val indeterminate = progress.indeterminate || progress.total <= 0

      return NotificationCompat.Builder(context, CHANNEL_PROGRESS_ID)
        .setSmallIcon(R.drawable.ic_notif_scan)
        .setContentTitle(progress.title)
        .setContentText(progress.detail)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .setProgress(if (indeterminate) 0 else maxVal, if (indeterminate) 0 else curVal, indeterminate)
        .setContentIntent(openPending)
        .addAction(0, context.getString(R.string.bg_running_banner_cancel), cancelPending)
        .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        .build()
    }

    private fun canPostNotifications(context: Context): Boolean {
      return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      } else {
        true
      }
    }
  }
}
