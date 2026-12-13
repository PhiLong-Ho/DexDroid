package dev.dexdroid

import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.*
import android.hardware.display.*
import android.os.*
import android.util.DisplayMetrics
import android.view.*
import android.widget.FrameLayout
import java.util.*
import java.util.concurrent.*
import java.util.concurrent.atomic.AtomicLong
import java.util.function.Consumer
import rikka.shizuku.Shizuku

/** Owns the desktop independently of the controller Activity. */
open class SessionService : Service(), DisplayManager.DisplayListener {

    @Volatile @JvmField var listener: Listener? = null
    @JvmField var appCatalog: AppCatalog? = null
    @Volatile @JvmField var split: SplitWorkspace? = null
    @JvmField var activeComponent: ComponentName? = null
    private var desktopApp: Boolean = false
    @Volatile @JvmField var protectedContent: Boolean = false
    @JvmField var status: String? = "Connect Shizuku to begin"
    @JvmField var activePackage: String? = ""
    @Volatile @JvmField var id: Int = -1
    @Volatile @JvmField var rotation: Int = 0
    @Volatile @JvmField var defaultRotation: Int = 0
    @Volatile @JvmField var baseW: Int = 1920
    @Volatile @JvmField var baseH: Int = 1200
    @Volatile @JvmField var dpi: Int = 240
    @JvmField var cx: Float = 960f
    @JvmField var cy: Float = 600f
    @JvmField var pointerVisible: Boolean = false
    @Volatile @JvmField var busy: Boolean = false
    @JvmField var external: Display? = null
    @JvmField var prefs: SharedPreferences? = null
    @JvmField internal var shizukuState: ShizukuSetup.State? = ShizukuSetup.State.STOPPED
    @Volatile private var bridge: IDeskService? = null
    @Volatile private var debuggingOff: DebuggingAttempt? = null
    internal var debuggingOffMessage = "No attempt yet. No settings change until you confirm."
        private set

    private class DebuggingAttempt(val target: IDeskService?) {
        @Volatile var ended = false
        val expiresAt = SystemClock.elapsedRealtime() + 45000
        var timeout: Runnable? = null
        var cleanupStarted = false
    }

    internal fun debuggingOffPending() = debuggingOff != null

    private fun debuggingGuard(): Boolean {
        if (!debuggingOffPending()) return false
        report("Turning off debugging. Desktop startup is paused until the result is saved.")
        return true
    }

    private var monitor: Monitor? = null
    private var displays: DisplayManager? = null
    private val main: Handler = Handler(Looper.getMainLooper()!!)
    internal var pointerSize = PointerSize.DEFAULT
        private set

    internal fun fixedAppearance(): ControllerAppearance? =
        ControllerAppearance.fromStored(prefs?.getString(ControllerAppearance.KEY, null))

    internal fun appearanceSummary(): String =
        fixedAppearance()?.title ?: "Follow system · ${ControllerAppearance.read(this).title}"

    internal fun nightAppearance(): ControllerAppearance =
        ControllerAppearance.nightChoice(prefs?.getString(ControllerAppearance.NIGHT_KEY, null))

    internal fun setNightAppearance(selected: ControllerAppearance) {
        val preferences = prefs ?: return
        if (
            fixedAppearance() != null ||
                selected !in ControllerAppearance.nightChoices ||
                selected == nightAppearance()
        )
            return
        preferences.edit().putString(ControllerAppearance.NIGHT_KEY, selected.name).apply()
        refreshAppearance()
    }

    internal fun setAppearance(selected: ControllerAppearance?) {
        val preferences = prefs ?: return
        if (fixedAppearance() == selected) return
        preferences
            .edit()
            .putString(ControllerAppearance.KEY, selected?.name ?: ControllerAppearance.SYSTEM)
            .apply()
        refreshAppearance()
    }

    private var systemNight = false

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val night = ControllerAppearance.isNight(newConfig.uiMode)
        if (night == systemNight) return
        systemNight = night
        if (fixedAppearance() == null) refreshAppearance()
    }

    private fun refreshAppearance() {
        split?.refreshAppearance()
        listener?.changed()
        monitor?.shell?.refresh()
    }

    internal fun setPointerSize(size: PointerSize) {
        if (pointerSize == size) return
        pointerSize = size
        prefs?.edit()?.putString("pointerSize", size.name)?.apply()
        monitor?.cursor?.invalidate()
        notifyUi()
    }

    private val pointerIdle = PointerIdle()
    private var pointerExpiry: Runnable? = null
    private var relayPointerHold: PointerIdle.Hold? = null
    private var controllerPointerHold: PointerIdle.Hold? = null
    private val nativeIme = SessionNativeIme(main) { notifyUi() }
    private val nativeImeHostFocus = NativeImeHostFocus()
    @Volatile
    internal var nativeKeyboardFocusMode = false
        private set

    internal fun nativeMonitorKeyboardEnabled() =
        prefs?.getBoolean("nativeMonitorKeyboard", false) ?: false

    internal fun setNativeMonitorKeyboardEnabled(enabled: Boolean) {
        cancelInput()
        prefs?.edit()?.putBoolean("nativeMonitorKeyboard", enabled)?.apply()
        syncNativeKeyboard(true)
        log(
            if (enabled) "Native monitor keyboard requested"
            else "Native monitor keyboard override disabled"
        )
    }

    internal fun nativeKeyboardStatus() = nativeIme.summary()

    internal fun nativeKeyboardCanRetry() = nativeIme.canRetry()

    internal fun retryNativeKeyboard() = syncNativeKeyboard(true)

    internal fun nativeKeyboardResults() = nativeIme.results()

    internal fun nativeKeyboardPassiveHost() =
        Build.VERSION.SDK_INT >= 31 &&
            nativeMonitorKeyboardEnabled() &&
            nativeIme.results().any { it.state == NativeImeResult.State.CONFIGURED }

    internal fun syncNativeKeyboardHost(shell: MonitorShell) {
        if (monitor?.shell !== shell) return
        nativeImeHostFocus.update(
            monitorWindow(),
            nativeKeyboardPassiveHost() && hasDesktopApp() && !shell.isOpen && !shell.animating(),
        )
    }

    internal fun requestNativeKeyboardMenuFocus(shell: MonitorShell) {
        if (monitor?.shell === shell && shell.isOpen && nativeKeyboardPassiveHost())
            monitor?.host?.requestMenuFocus()
    }

    internal fun invalidateNativeKeyboardMenuFocus(shell: MonitorShell) {
        if (monitor?.shell === shell) monitor?.host?.invalidateMenuFocus()
    }

    internal fun syncNativeKeyboard(retry: Boolean = false) {
        val targets = mutableListOf<NativeImeRequests.Target>()
        val primary = bridge
        if (id >= 0 && primary != null) targets.add(NativeImeRequests.Target(primary, id))
        split?.nativeKeyboardTarget()?.let { targets.add(it) }
        nativeIme.configure(targets, nativeMonitorKeyboardEnabled(), retry)
    }

    private val capabilityEvidence = CapabilityEvidenceLedger()
    private var capabilityOwnerKey: List<Any?>? = null
    private var capabilitiesClosed = false
    private val capabilityReader: CapabilityReader =
        CapabilityReader(main) {
            if (!capabilitiesClosed) {
                capabilityReader.observedShizuku?.let { capabilityEvidence.updateReadiness(it) }
                main.post { if (!capabilitiesClosed) notifyUi() }
            }
        }
    private val capabilityInput =
        java.util.concurrent.atomic.AtomicReference<
            Pair<CapabilityEvidenceLedger.Ticket, DeviceCapabilities.InputObservation>?
        >()
    private val capabilityInputPosted = java.util.concurrent.atomic.AtomicBoolean(false)

    /** Local owner signature, never exported; every changed target retires its observations. */
    private fun syncCapabilityOwner(): CapabilityEvidenceLedger.Ticket {
        val layout = split?.state()
        val key =
            listOf(
                generation,
                bridge,
                external,
                external?.displayId,
                id,
                split,
                split?.displayId(1),
                width(),
                height(),
                appHeight(),
                dpi,
                rotation,
                shizukuState,
                layout?.vertical,
                layout?.ratio,
                layout?.swapped,
                layout?.maximized,
                layout?.selected,
            )
        val ticket = capabilityEvidence.updateOwner(key)
        if (capabilityOwnerKey != key) {
            capabilityOwnerKey = key
            val output = external
            val connected = bridge != null
            val app = applicationContext
            capabilityReader.owner(Any()) {
                val shizuku = ShizukuSetup.capability(app, connected)
                val display =
                    try {
                        if (output == null) DeviceCapabilities.Monitor()
                        else {
                            val mode = output.mode
                            val metrics = DisplayMetrics()
                            output.getRealMetrics(metrics)
                            val modes = output.supportedModes
                            DeviceCapabilities.Monitor(
                                present = output.isValid,
                                signalWidth = mode.physicalWidth,
                                signalHeight = mode.physicalHeight,
                                refreshHz = mode.refreshRate,
                                physicalDpi =
                                    if (metrics.xdpi in 30f..600f && metrics.ydpi in 30f..600f)
                                        (metrics.xdpi + metrics.ydpi) / 2
                                    else null,
                                modes =
                                    modes.take(16).map {
                                        DeviceCapabilities.Mode(
                                            it.physicalWidth,
                                            it.physicalHeight,
                                            it.refreshRate,
                                        )
                                    },
                                modesTruncated = modes.size > 16,
                            )
                        }
                    } catch (_: RuntimeException) {
                        null
                    }
                CapabilityReader.Metadata(
                    shizuku,
                    display,
                    System.currentTimeMillis(),
                    shizuku == DeviceCapabilities.Shizuku.UNKNOWN || display == null,
                )
            }
        }
        return ticket
    }

    internal fun openCapabilityReport(): Any {
        syncCapabilityOwner()
        return capabilityReader.open()
    }

    internal fun closeCapabilityReport(page: Any) = capabilityReader.closePage(page)

    internal fun refreshCapabilityReport() {
        syncCapabilityOwner()
        capabilityReader.refresh()
    }

    internal fun capabilityReportRefreshing() = capabilityReader.refreshing

    internal fun capabilityReportFeedback() = capabilityReader.feedback()

    internal fun capabilityReport(): DeviceCapabilities.Report {
        syncCapabilityOwner()
        val metadata = capabilityReader.metadata
        val audio = audioState()
        val facts = capabilityEvidence.facts()
        return DeviceCapabilities.report(
            DeviceCapabilities.Snapshot(
                shizuku =
                    if (capabilityReader.failed) DeviceCapabilities.Shizuku.UNKNOWN
                    else metadata?.shizuku ?: DeviceCapabilities.Shizuku.UNKNOWN,
                monitor =
                    (metadata?.monitor ?: DeviceCapabilities.Monitor()).copy(
                        present = external != null
                    ),
                desktopActive = id >= 0,
                virtualWidth = appWidth(),
                virtualHeight = appHeight(),
                virtualDpi = dpi,
                rotation = rotation,
                busy = busy,
                input = facts.input,
                rotationConfigured = facts.rotationConfigured,
                splitConfigured = facts.splitConfigured,
                audio = audio.capabilityFacts(id >= 0 && bridge != null),
            )
        )
    }

    /** Capacity-one completion mailbox: no per-MOVE work or unbounded diagnostic input queue. */
    private fun observeCapabilityInput(
        ticket: CapabilityEvidenceLedger.Ticket,
        value: DeviceCapabilities.InputObservation,
    ) {
        capabilityInput.set(ticket to value)
        if (capabilityInputPosted.compareAndSet(false, true)) main.post { flushCapabilityInput() }
    }

    private fun flushCapabilityInput() {
        val update = capabilityInput.getAndSet(null)
        if (!capabilitiesClosed && update != null) {
            syncCapabilityOwner()
            val different = capabilityEvidence.facts().input != update.second
            if (
                capabilityEvidence.record(
                    update.first,
                    CapabilityEvidenceLedger.Observation.Input(update.second),
                ) && different
            )
                notifyUi()
        }
        capabilityInputPosted.set(false)
        if (
            !capabilitiesClosed &&
                capabilityInput.get() != null &&
                capabilityInputPosted.compareAndSet(false, true)
        )
            main.post { flushCapabilityInput() }
    }

    private fun capabilityConfigurationCompleted(ticket: CapabilityEvidenceLedger.Ticket) {
        syncCapabilityOwner()
        capabilityEvidence.record(ticket, CapabilityEvidenceLedger.Observation.RotationConfigured)
        if (split?.readyForWorkspace() == true)
            capabilityEvidence.record(ticket, CapabilityEvidenceLedger.Observation.SplitConfigured)
    }

    private val launchFeedback = LaunchFeedback()
    private var launchExpiry: Runnable? = null

    internal fun operationNotice(): String? =
        if (::workspaceShortcut.isInitialized && workspaceShortcut.active)
            workspaceShortcut.restoreNotice
        else
            launchFeedback.state?.notice
                ?: if (::workspaceShortcut.isInitialized) workspaceShortcut.restoreNotice else null

    internal fun monitorOperationNotice(): String? =
        if (::workspaceShortcut.isInitialized && workspaceShortcut.active)
            workspaceShortcut.restoreNotice
        else
            launchFeedback.state?.takeIf { it.monitorVisible }?.notice
                ?: if (launchFeedback.state == null && ::workspaceShortcut.isInitialized)
                    workspaceShortcut.restoreNotice
                else null

    internal fun operationPending(): Boolean =
        (::workspaceShortcut.isInitialized && workspaceShortcut.active) ||
            launchFeedback.state?.phase == LaunchFeedback.Phase.PENDING

    internal fun launchResult(): String? = launchFeedback.lastResult

    private fun clearLaunchExpiry() {
        launchExpiry?.let(main::removeCallbacks)
        launchExpiry = null
    }

    private fun settleLaunchNotice(ticket: LaunchFeedback.Ticket) {
        clearLaunchExpiry()
        val expiry = Runnable {
            launchFeedback.expire(ticket)
            notifyUi()
        }
        launchExpiry = expiry
        main.postDelayed(expiry, 10000)
        notifyUi()
    }

    internal fun retireLaunchFeedback() {
        val ticket = launchFeedback.state?.ticket ?: return
        if (launchFeedback.cancel(ticket)) settleLaunchNotice(ticket)
    }

    internal fun clearLaunchFeedback() {
        clearLaunchExpiry()
        launchFeedback.clear()
        notifyUi()
    }

    private fun launchDestination(pane: Int): String? =
        split?.state()?.let {
            val first = (if (it.swapped) 1 - pane else pane) == 0
            if (it.vertical) (if (first) "top" else "bottom") else (if (first) "left" else "right")
        }

    private val sessionAudio = SessionAudio(main) { notifyUi() }

    private val phoneScreen: SessionPhoneScreen =
        SessionPhoneScreen(
            main,
            { phoneControllerActive && phoneController.get()?.phoneScreenGuardReady() == true },
        ) {
            val screen = phoneScreenStatus()
            log(
                "Phone screen state: ${screen.result.state}; reason=${screen.result.reason}; pending=${screen.pending}; recovery=${screen.possibleOff}"
            )
            notifyUi()
        }
    private var phoneController = java.lang.ref.WeakReference<MainActivity>(null)
    private var phoneControllerActive = false
    private var phoneScreenCheckedBridge: IDeskService? = null
    private var phoneScreenCheckedDisplay = -1
    private var phoneScreenPreparing: Any? = null
    private var phoneRecoveryReconnectLease = 0L

    internal fun phoneScreenButtonEnabled() = prefs?.getBoolean("phoneScreenButton", false) == true

    internal fun phoneScreenStatus(): SessionPhoneScreen.Status =
        if (phoneScreenPreparing != null)
            phoneScreen.status.copy(
                possibleOff = true,
                pending = true,
                message = "Preparing phone screen control…",
            )
        else phoneScreen.status

    internal fun setPhoneScreenButtonEnabled(enabled: Boolean) {
        prefs?.edit()?.putBoolean("phoneScreenButton", enabled)?.apply()
        if (!enabled) restorePhoneScreen() else retryPhoneScreen()
        notifyUi()
    }

    internal fun phoneControllerResumed(controller: MainActivity) {
        phoneController = java.lang.ref.WeakReference(controller)
        phoneControllerActive = true
        syncPhoneScreenOwner()
        notifyUi()
    }

    internal fun phoneControllerPaused(controller: MainActivity) {
        if (phoneController.get() !== controller) return
        phoneControllerActive = false
        phoneScreenPreparing = null
        phoneScreen.restore()
        notifyUi()
    }

    private fun phoneScreenEligibility(): String? =
        when {
            id < 0 || monitor == null || busy -> "Start an external desktop first"
            bridge == null -> "Connect Shizuku first"
            !phoneControllerActive || phoneController.get() == null ->
                "Open DexDroid on the phone first"
            !(getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive ->
                "Wake and unlock the phone first"
            (getSystemService(Context.KEYGUARD_SERVICE) as android.app.KeyguardManager)
                .isDeviceLocked -> "Unlock the phone first"
            else -> null
        }

    internal fun phoneScreenExplanation(): String =
        if (phoneScreenStatus().possibleOff || phoneScreenStatus().pending)
            phoneScreenStatus().message
        else phoneScreenEligibility() ?: phoneScreen.status.message

    internal fun canTurnPhoneScreenOff() =
        phoneScreenButtonEnabled() &&
            phoneScreenPreparing == null &&
            phoneScreenEligibility() == null &&
            !phoneScreen.status.pending &&
            !phoneScreen.status.possibleOff &&
            phoneScreen.status.result.state == PhoneScreenResult.State.ON &&
            phoneScreen.status.result.hasReceipt &&
            phoneScreenCheckedBridge === bridge &&
            phoneScreenCheckedDisplay == id

    internal fun retryPhoneScreen() {
        val target = bridge ?: return
        if (phoneScreen.status.possibleOff) {
            restorePhoneScreen()
            return
        }
        if (phoneScreenEligibility() != null) {
            notifyUi()
            return
        }
        phoneScreenCheckedBridge = target
        phoneScreenCheckedDisplay = id
        phoneScreen.check(target, id)
    }

    internal fun togglePhoneScreen() {
        if (phoneScreenPreparing != null || phoneScreen.status.possibleOff) {
            restorePhoneScreen()
            return
        }
        if (!canTurnPhoneScreenOff()) return
        cancelPhoneInput()
        val controller = phoneController.get() ?: return
        val target = bridge ?: return
        val display = id
        val preparation = Any()
        phoneScreenPreparing = preparation
        notifyUi()
        controller.preparePhoneScreenOff { ready ->
            if (phoneScreenPreparing !== preparation) return@preparePhoneScreenOff
            phoneScreenPreparing = null
            if (
                ready &&
                    phoneController.get() === controller &&
                    phoneControllerActive &&
                    bridge === target &&
                    id == display &&
                    phoneScreenEligibility() == null
            )
                phoneScreen.off(target, display)
            else report("Could not guard phone input · Phone screen remains on")
            notifyUi()
        }
        main.postDelayed(
            {
                if (phoneScreenPreparing === preparation) {
                    phoneScreenPreparing = null
                    report("Phone input guard did not become ready · Phone screen remains on")
                }
            },
            1500,
        )
    }

    internal fun restorePhoneScreen() {
        phoneScreenPreparing = null
        bridge?.let { phoneScreen.reconnect(it, id) }
        phoneScreen.restore(true)
        notifyUi()
    }

    private fun syncPhoneScreenOwner() {
        if (!phoneScreen.belongsTo(bridge, id)) {
            bridge?.let { phoneScreen.reconnect(it, id) }
            phoneScreen.restore()
        }
        if (
            phoneScreenButtonEnabled() &&
                phoneScreenEligibility() == null &&
                !phoneScreen.status.possibleOff &&
                !phoneScreen.status.pending &&
                (phoneScreenCheckedBridge !== bridge || phoneScreenCheckedDisplay != id)
        )
            retryPhoneScreen()
    }

    private fun reconnectPhoneRecoveryIfNeeded() {
        val lease = phoneScreen.recoveryLease()
        if (!phoneScreen.status.possibleOff || lease <= 0 || phoneRecoveryReconnectLease == lease)
            return
        phoneRecoveryReconnectLease = lease
        main.postDelayed(
            {
                if (
                    !capabilitiesClosed &&
                        bridge == null &&
                        phoneScreen.status.possibleOff &&
                        phoneScreen.recoveryLease() == lease
                ) {
                    try {
                        if (
                            Shizuku.pingBinder() &&
                                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
                        )
                            connect()
                    } catch (_: Exception) {
                        /* The independent lease still restores without the broker. */
                    }
                }
            },
            200,
        )
    }

    internal fun audioState(): SessionAudioState = sessionAudio.state

    internal val levels = SessionLevels(this, main, sessionAudio)
    internal var monitorDimming = 0
        private set

    internal fun dimMonitor(percent: Int) {
        if (id < 0) return
        monitorDimming = percent.coerceIn(0, MediaLevel.MAX_DIM)
        monitor?.frame?.foreground?.alpha = MediaLevel.alpha(monitorDimming)
        levels.publish()
    }

    internal fun chooseAudio(key: String) {
        levels.invalidate()
        sessionAudio.select(key)
    }

    internal fun refreshAudio() = sessionAudio.refresh()

    private val worker: ThreadPoolExecutor =
        ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS, LinkedBlockingQueue<Runnable?>())
    private val receiptWorker =
        Executors.newSingleThreadExecutor { Thread(it, "DexDroid-debugging-receipt") }
    private val binder: IBinder = LocalBinder()
    @Volatile private var generation: Int = 0
    private val sessionOwner: IBinder = Binder()
    private var bound: Boolean = false
    private var permissionRequested: Boolean = false
    private var permissionDenied: Boolean = false
    @Volatile private var autoStartRequested: Boolean = false
    private var pendingLaunch: PendingLaunch<ComponentName>? = null
    internal lateinit var workspaceShortcut: WorkspaceShortcut
        private set

    private val singleLaunches = mutableSetOf<Any>()
    internal var workspaceOccupancyKnown = false
    internal var workspaceMutation = false
        private set

    private var workspaceStartup: WorkspaceSnapshot? = null
    private var workspaceStartupDone: ((String?) -> Unit)? = null
    private var workspaceRetainedGeneration: Int? = null
    private var workspaceCleanupInFlight = false
    private val diagnostics: DiagnosticLog = DiagnosticLog()
    private var pendingProfile: IntArray? = null
    private var profileKey: String? = null
    private var detectedIdentity: String? = null
    private var pendingMonitorIdentity: String? = null
    private var pendingNamedProfile: MonitorProfiles.Profile? = null
    private var pendingMonitorDisplay: Int = -1
    private var rollbackRequested: Boolean = false
    private var revertingProfile: Boolean = false
    private var contactsX: FloatArray? = null
    private var contactsY: FloatArray? = null
    private var monitorContacts: MotionEvent? = null
    private var monitorBlocked: Boolean = false
    private val monitorCancellation = AtomicLong()
    private var monitorAdmission: MonitorAdmission? = null
    private var sessionWakeLock: PowerManager.WakeLock? = null
    private val rollback: Runnable? = Runnable { confirm(false) }
    private var args: Shizuku.UserServiceArgs? = null

    private inner class MonitorAdmission : IMonitorTouchAdmission.Stub() {
        private val revision = monitorCancellation.get()
        private val token = generation
        private val target = id
        private val service = bridge
        @Volatile var revoked = false

        fun isRevoked() = revoked || revision != monitorCancellation.get()

        override fun isCurrent() =
            !isRevoked() &&
                token == generation &&
                target == id &&
                service == bridge &&
                split == null &&
                !busy
    }

    private val permission: Shizuku.OnRequestPermissionResultListener? =
        Shizuku.OnRequestPermissionResultListener { code, result ->
            main.post({
                if (code == 71) {
                    permissionRequested = false
                    permissionDenied = result != PackageManager.PERMISSION_GRANTED
                    if (!permissionDenied) connect()
                    else report("Shizuku authorization denied. Retry from Options when ready.")
                }
            })
        }
    private val received: Shizuku.OnBinderReceivedListener? =
        Shizuku.OnBinderReceivedListener {
            main.post({
                log("Shizuku service available")
                if (autoStartRequested) connect()
            })
        }
    private val death: Shizuku.OnBinderDeadListener? =
        Shizuku.OnBinderDeadListener {
            main.post({
                bridge = null
                bound = false
                debuggingOff?.let {
                    finishDebuggingOff(
                        it,
                        "Connection lost. Could not verify the three switches or ADB shutdown. Check Developer options manually.",
                    )
                }
                stopDesktop()
                shizukuState = ShizukuSetup.State.STOPPED
                report("Shizuku stopped. Open Shizuku to restart its service.")
            })
        }
    private val connection: ServiceConnection =
        object : ServiceConnection {
            public override fun onServiceConnected(name: ComponentName?, value: IBinder?) {
                main.post({
                    bridge = IDeskService.Stub.asInterface(value)
                    shizukuState = ShizukuSetup.State.CONNECTED
                    report("Shizuku connected")
                    if (autoStartRequested) startDesktop()
                })
            }

            public override fun onServiceDisconnected(name: ComponentName?) {
                main.post({
                    bridge = null
                    bound = false
                    debuggingOff?.let {
                        finishDebuggingOff(
                            it,
                            "Connection lost. Could not verify the three switches or ADB shutdown. Check Developer options manually.",
                        )
                    }
                    stopDesktop()
                    refreshShizukuState()
                    report("Shizuku disconnected. Retry from Options.")
                    reconnectPhoneRecoveryIfNeeded()
                })
            }
        }

    private var appSelection: AppSelection? = null
    private var appSelectionSerial: Long = 0
    private var appSelectionPreview: Boolean = false

    private var foregroundPromotion: ForegroundPromotion? =
        ForegroundPromotion({ this.promoteForeground(it) })

    private var monitorStartupDeadline: Runnable? = null

    fun interface Listener {
        fun changed()
    }

    open inner class LocalBinder : Binder() {
        open fun get(): SessionService {
            return this@SessionService
        }
    }

    public override fun onCreate() {
        super.onCreate()
        prefs = getSharedPreferences("desktop", 0)
        systemNight =
            ControllerAppearance.isNight(applicationContext.resources.configuration.uiMode)
        pointerSize = PointerSize.fromPreference(prefs?.getString("pointerSize", null))
        val receipt = prefs!!.getString("debuggingOffReceipt", null)
        if (receipt != null)
            debuggingOffMessage =
                if (receipt.startsWith("PENDING"))
                    "Previous attempt interrupted. Could not verify the three switches or ADB shutdown. Check phone Developer options manually."
                else receipt
        appCatalog = AppCatalog(this, Consumer<String?>({ this.log(it) }))
        workspaceShortcut = WorkspaceShortcut(this)
        prefs!!.edit()!!.remove("androidKeyboardMonitor")!!.apply()
        defaultRotation = prefs!!.getInt("rotation", 0)
        rotation = defaultRotation
        args =
            Shizuku.UserServiceArgs(ComponentName(this, DeskService::class.java!!))
                .daemon(false)!!
                .processNameSuffix("desktop")!!
                .debuggable(true)!!
                .version(BuildConfig.VERSION_CODE)
        sessionWakeLock =
            (getSystemService(Context.POWER_SERVICE) as PowerManager).newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "DexDroid:desktop",
            )
        sessionWakeLock!!.setReferenceCounted(false)
        displays = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager?
        displays!!.registerDisplayListener(this, main)
        Shizuku.addRequestPermissionResultListener(permission!!)
        Shizuku.addBinderDeadListener(death!!)
        Shizuku.addBinderReceivedListenerSticky(received!!)
        detect()
        syncNativeKeyboard()
        log("Controller service created")
    }

    public override fun onBind(intent: Intent?): IBinder? {
        return binder
    }

    public override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent != null && "stop" == intent!!.getAction()) pauseDesktop()
        return Service.START_NOT_STICKY
    }

    open fun log(message: String?) {
        val safe = diagnostics.add(message)
        android.util.Log.i("DexDroid", safe)
    }

    internal fun diagnosticContext(): String {
        return "DexDroid ${BuildConfig.VERSION_NAME} | Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})" +
            "\nMonitor: ${if (external == null) "Disconnected" else "Connected (display ${external!!.displayId})"}" +
            "\nDesktop: ${if (id < 0) "Unavailable" else "Display $id"} | Bridge: ${if (bridge == null) "Disconnected" else "Connected"} | Busy: $busy" +
            "\nOutput: ${width()} \u00d7 ${height()} | App area: ${appWidth()} \u00d7 ${appHeight()} | $dpi UI DPI | Rotation: ${rotation * 90}\u00b0" +
            "\nFit: Proportional, centered | Layout: ${layoutStatus()}" +
            "\nInput: ${if (swipeScrolling()) "Swipe" else "Wheel"} | Scroll speed: ${scrollSpeed()} | Monitor touch: ${if (monitorTouchEnabled()) "On" else "Off"}" +
            "\nAndroid keyboard on monitor: ${nativeKeyboardStatus()}" +
            "\nPhone screen: ${phoneScreenStatus().message}" +
            "\n\n" +
            capabilityReport().plainText() +
            "\n" +
            capabilityReportFeedback()
    }

    internal fun diagnosticEvents(): String = diagnostics.snapshot()

    open fun diagnosticText(): String =
        diagnosticContext() +
            "\n\nCURRENT CONTEXT ABOVE; HISTORICAL EVENTS BELOW\n" +
            "Latest 250 events, memory only. Key sent means dispatch completed, not proof an app handled it.\n\n" +
            diagnosticEvents()

    open fun clearDiagnostics() {
        diagnostics.clear()
    }

    open fun needsRecovery(): Boolean {
        return bridge == null
    }

    open fun desktopRequested(): Boolean {
        return autoStartRequested
    }

    open fun hasDesktopApp(): Boolean {
        return desktopApp
    }

    open fun splitEnabled(): Boolean {
        return split != null
    }

    open fun savedSplitLayout(): SplitLayout {
        workspaceStartup?.let {
            return it.layout(false)
        }
        return SplitLayoutPreferences.read(prefs!!.getAll()!!)
    }

    open fun rememberSplitLayout(layout: SplitLayout?) {
        if (::workspaceShortcut.isInitialized && workspaceShortcut.active) return
        val edit = prefs!!.edit()
        for (item in SplitLayoutPreferences.write(layout!!).entries) {
            if (item!!.value is Boolean) edit!!.putBoolean(item!!.key, item!!.value as Boolean)
            else edit!!.putFloat(item!!.key, item!!.value as Float)
        }
        edit!!.apply()
    }

    class AppSelection(
        @JvmField val workspace: SplitWorkspace?,
        @JvmField val generation: Int,
        @JvmField val display: Int,
        @JvmField val pane: Int,
        @JvmField val serial: Long,
    )

    @JvmOverloads
    open fun beginAppSelection(pane: Int, select: Boolean = true): AppSelection? {
        if (debuggingGuard()) return null
        if (split != null && (busy || awaitingConfirmation() || pane < 0 || pane > 1)) return null
        cancelAppSelection()
        if (split != null && select) split!!.select(pane)
        appSelection =
            AppSelection(
                split,
                generation,
                id,
                if (split == null) 0 else pane,
                ++appSelectionSerial,
            )
        notifyUi()
        return appSelection
    }

    open fun resumeAppSelection(origin: AppSelection?): AppSelection? {
        if (debuggingGuard()) return null
        if (
            (origin == null ||
                origin!!.generation != generation ||
                origin!!.display != id ||
                id < 0 ||
                origin!!.serial != appSelectionSerial ||
                appSelection != null ||
                busy ||
                awaitingConfirmation())
        )
            return null
        return beginAppSelection(origin!!.pane, false)
    }

    open fun currentAppSelection(choice: AppSelection?): Boolean {
        return (choice != null &&
            appSelection == choice &&
            choice!!.workspace == split &&
            choice!!.generation == generation &&
            (choice!!.display == id || choice!!.display < 0))
    }

    open fun appSelectionBox(): SplitLayout.Box? {
        if (!appSelectionPreview || !currentAppSelection(appSelection) || id < 0) return null
        if (split != null && split!!.state().maximized >= 0)
            return SplitLayout.Box(0, 0, appWidth(), appHeight())
        return if (split == null) SplitLayout.Box(0, 0, appWidth(), appHeight())
        else split!!.state().pane(appSelection!!.pane, appWidth(), appHeight(), split!!.gap())
    }

    open fun finishAppSelection(choice: AppSelection?) {
        if (choice != null && appSelection == choice) cancelAppSelection()
    }

    open fun cancelAppSelection() {
        if (appSelection == null) return
        appSelection = null
        appSelectionPreview = false
        notifyUi()
    }

    open fun previewAppSelection(choice: AppSelection?, pressed: Boolean) {
        if (!currentAppSelection(choice)) return
        appSelectionPreview = pressed
        notifyUi()
    }

    open fun launchSelection(
        choice: AppSelection?,
        component: ComponentName?,
        rotation: Int?,
    ): Boolean {
        cancelWorkspaceRestore()
        if (debuggingGuard()) return false
        if (!currentAppSelection(choice)) {
            report("App destination changed. Choose its pane again.")
            return false
        }
        if (id >= 0 && (busy || split?.paneChanging() == true || awaitingConfirmation())) {
            report("Wait for the display change to finish")
            return false
        }
        finishAppSelection(choice)
        val ticket =
            launchFeedback.begin(
                appCatalog!!.label(component!!),
                launchDestination(choice!!.pane),
                id < 0,
            )
        clearLaunchExpiry()
        notifyUi()
        val completed: (String?) -> Unit = { error ->
            if (launchFeedback.complete(ticket, error)) settleLaunchNotice(ticket)
        }
        val discarded: () -> Unit = {
            if (launchFeedback.cancel(ticket)) settleLaunchNotice(ticket)
        }
        val started: () -> Unit = {
            if (launchFeedback.dispatched(ticket, launchDestination(split?.selected() ?: 0)))
                notifyUi()
        }
        if (split == null) launch(component, rotation, completed, null, discarded, started)
        else split!!.launch(component, rotation, choice.pane, completed, null, discarded)
        return true
    }

    open fun layoutStatus(): String {
        return if (split == null) "Single view" else split!!.summary()
    }

    open fun primaryBridge(): IDeskService? {
        return bridge
    }

    open fun splitOwner(): IBinder {
        return sessionOwner
    }

    open fun desktopWork(work: Runnable?) {
        worker.execute(work!!)
    }

    open fun reconfigureSplit() {
        configure(baseW, baseH, dpi, rotation, null)
    }

    open fun reconfigureSplit(after: Runnable?) {
        configure(baseW, baseH, dpi, rotation, after)
    }

    open fun reconfigureSplit(after: Runnable?, failed: Runnable?) {
        configure(baseW, baseH, dpi, rotation, after, failed)
    }

    open fun splitGeometryChanged() {
        if (monitor != null) monitor!!.transform()
    }

    open fun splitApps(pane: Int) {
        if (monitor != null && monitor!!.shell != null) monitor!!.shell!!.chooseApp(pane)
    }

    open fun splitPrimaryState(occupied: Boolean, secure: Boolean) {
        desktopApp = occupied
        protectedContent = secure
        notifyUi()
    }

    open fun splitStateChanged() {
        if (split == null) return
        desktopApp = split!!.anyApp()
        protectedContent = split!!.anyProtected()
        activePackage = split!!.selectedPackage()
        activeComponent = split!!.selectedComponent()
        notifyUi()
    }

    @JvmOverloads
    open fun enableSplit(vertical: Boolean? = null) {
        if (!workspaceMutation) retireLaunchFeedback()
        cancelWorkspaceRestore()
        if (debuggingGuard()) return
        if (split != null || busy || id < 0 || monitor == null || awaitingConfirmation()) {
            report("Start the desktop and finish its display change first")
            return
        }
        cancelInput()
        busy = true
        try {
            split = SplitWorkspace(this, monitor!!.desktopLayer, monitor!!.texture!!, vertical)
            monitor!!.transform()
            report("Starting split view…")
        } catch (error: RuntimeException) {
            stopDesktop()
            report("Split setup failed. Reopen DexDroid: " + error!!.message)
        }
    }

    open fun hardwareKey(event: KeyEvent?): Boolean {
        return (split != null &&
            (monitor == null || monitor!!.shell == null || !monitor!!.shell!!.isOpen) &&
            split!!.hardwareKey(event))
    }

    open fun hardwarePointer(event: MotionEvent?, width: Float, height: Float): Boolean {
        if (event != null && monitor?.shell?.physicalGeneric(event, width, height) == true)
            return true
        if (
            split == null ||
                (monitor != null && monitor!!.shell != null && monitor!!.shell!!.isOpen)
        )
            return false
        return split!!.physical(event, width, height)
    }

    open fun controllerPointer(event: MotionEvent?, width: Float, height: Float) {
        if (
            (split == null ||
                id < 0 ||
                busy ||
                physicalMonitorInputActive() ||
                width <= 0 ||
                height <= 0)
        )
            return
        val mapped = MotionEvent.obtain(event)
        try {
            val scale = Matrix()
            scale.setScale(width() / width, height() / height)
            mapped!!.transform(scale)
            val action = mapped.actionMasked
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_BUTTON_PRESS) {
                controllerPointerHold =
                    pointerIdle.begin(PointerIdle.Source.CONTROLLER, SystemClock.uptimeMillis())
            } else if (
                action == MotionEvent.ACTION_UP ||
                    action == MotionEvent.ACTION_CANCEL ||
                    (action == MotionEvent.ACTION_BUTTON_RELEASE && mapped.buttonState == 0)
            ) {
                controllerPointerHold?.let {
                    pointerIdle.release(
                        PointerIdle.Source.CONTROLLER,
                        it,
                        SystemClock.uptimeMillis(),
                    )
                }
                controllerPointerHold = null
            }
            cx = Geometry.clamp(mapped!!.getX(), 0f, (width() - 1).toFloat())
            cy = Geometry.clamp(mapped!!.getY(), 0f, (height() - 1).toFloat())
            if (action != MotionEvent.ACTION_CANCEL) showTouchpadPointer()
            else schedulePointerHide()
            if (
                monitor != null &&
                    monitor!!.shell != null &&
                    monitor!!.shell!!.controllerPointer(mapped!!)
            )
                return
            split!!.phonePointer(mapped)
        } finally {
            mapped!!.recycle()
        }
    }

    open fun ensureDesktop() {
        if (debuggingGuard()) return
        autoStartRequested = true
        if (::workspaceShortcut.isInitialized && workspaceShortcut.active && !workspaceMutation) {
            if (bridge == null) connect() else workspaceShortcut.sessionChanged()
            return
        }
        if (bridge == null) connect() else startDesktop()
    }

    open fun retryDesktop() {
        permissionDenied = false
        permissionRequested = false
        ensureDesktop()
    }

    open fun pauseDesktop() {
        cancelWorkspaceRestore()
        if (debuggingOffPending()) return
        val controllerOwner = listener
        val controller = if (controllerOwner == null) null else controllerTask()
        log(
            ("Explicit Stop: controller=" +
                (controller != null) +
                ", owner=" +
                (controllerOwner != null))
        )
        autoStartRequested = false
        pendingLaunch?.discard()
        pendingLaunch = null
        val cleanup = stopDesktopWithResult()
        val stoppedGeneration = generation
        // The serial worker owns both cleanup operations and the return. A normal
        // AppTask request can be silently refused after a migrated app backgrounds
        // us, so the existing shell focuses only the captured live controller task.
        val target = bridge
        if (controller != null && target != null) {
            val taskId: Int
            try {
                taskId = controller!!.getTaskInfo()!!.taskId
            } catch (error: RuntimeException) {
                log("Stop controller task lookup: " + error!!.message)
                return
            }

            worker.execute({
                if (
                    (generation != stoppedGeneration ||
                        autoStartRequested ||
                        listener !== controllerOwner ||
                        !cleanup.succeeded)
                ) {
                    log(
                        "Stop controller return cancelled: obsolete owner/session or unconfirmed cleanup"
                    )
                    return@execute
                }
                try {
                    val focused = target!!.focusController(taskId)
                    log(
                        if (focused) "Stop controller focus requested through shell"
                        else "Stop controller no longer exists; return skipped"
                    )
                } catch (error: Exception) {
                    log("Controller return after Stop: " + error!!.message)
                    main.post({
                        if (
                            (generation == stoppedGeneration &&
                                !autoStartRequested &&
                                listener === controllerOwner)
                        ) {
                            status = "Desktop stopped. Reopen DexDroid on the phone."
                            notifyUi()
                        }
                    })
                }
            })
        }
    }

    /** Called only by the shared explicit confirmation button, never by an Intent. */
    internal fun turnOffDebugging() {
        cancelWorkspaceRestore()
        if (debuggingOffPending()) return
        val attempt = DebuggingAttempt(bridge)
        debuggingOff = attempt
        autoStartRequested = false
        pendingLaunch?.discard()
        pendingLaunch = null
        debuggingOffMessage = "Stopping desktop before turning off debugging..."
        notifyUi()
        try {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(
                    "desktop",
                    "Desktop session",
                    NotificationManager.IMPORTANCE_LOW,
                )
            )
            promoteForeground(
                Notification.Builder(this, "desktop")
                    .setSmallIcon(android.R.drawable.ic_menu_view)
                    .setContentTitle("DexDroid: turning off debugging")
                    .setContentText("Results will be shown on the phone")
                    .setOngoing(true)
                    .build()
            )
        } catch (_: RuntimeException) {
            finishDebuggingOff(
                attempt,
                "Cannot keep the operation running. No settings writes were requested. Use phone Developer options.",
            )
            return
        }
        attempt.timeout = Runnable {
            finishDebuggingOff(
                attempt,
                "Attempt timed out. Could not verify the three switches or ADB shutdown. Check phone Developer options; no automatic retry.",
            )
        }
        main.postDelayed(attempt.timeout!!, 45000)
        // One receipt writer preserves pending-before-terminal ordering even if desktop IPC stalls.
        receiptWorker.execute {
            val saved = saveDebuggingReceipt("PENDING " + java.time.Instant.now().toString())
            main.post {
                if (!currentDebugging(attempt)) return@post
                if (!saved) {
                    finishDebuggingOff(
                        attempt,
                        "Could not save the pending result. No settings writes were requested. Use phone Developer options.",
                    )
                    return@post
                }
                val controller = controllerTask()
                val taskId =
                    try {
                        controller?.taskInfo?.taskId
                    } catch (_: RuntimeException) {
                        null
                    }
                attempt.cleanupStarted = true
                val cleanup = stopDesktopWithResult()
                sessionAudio.end { audioReleased ->
                    if (!currentDebugging(attempt)) return@end
                    worker.execute {
                        if (!currentDebugging(attempt)) return@execute
                        val target = attempt.target
                        var message: String
                        if (
                            !cleanup.succeeded ||
                                !audioReleased ||
                                target == null ||
                                bridge !== target
                        ) {
                            message =
                                "Desktop stopped. Cleanup or Shizuku access could not be confirmed. No settings writes were requested. Check Developer options manually."
                        } else {
                            message =
                                try {
                                    check(taskId != null && target.focusController(taskId)) {
                                        "Phone controller focus unconfirmed"
                                    }
                                    main.post {
                                        if (currentDebugging(attempt)) openDebuggingResult()
                                    }
                                    check(currentDebugging(attempt) && bridge === target) {
                                        "Attempt no longer current"
                                    }
                                    target.disableDebugging()?.getString("summary")
                                        ?: "Could not verify the three switches or ADB shutdown. Check Developer options manually."
                                } catch (_: Exception) {
                                    "Could not complete or verify the attempt. Check the three switches in phone Developer options. No automatic retry."
                                }
                        }
                        main.post { finishDebuggingOff(attempt, message) }
                    }
                }
            }
        }
    }

    private fun currentDebugging(attempt: DebuggingAttempt) =
        debuggingOff === attempt &&
            !attempt.ended &&
            SystemClock.elapsedRealtime() < attempt.expiresAt

    // Synchronous durability is required before mutation; all callers use the receipt worker.
    @android.annotation.SuppressLint("ApplySharedPref")
    private fun saveDebuggingReceipt(text: String): Boolean =
        try {
            prefs!!.edit().putString("debuggingOffReceipt", text).commit()
        } catch (_: RuntimeException) {
            false
        }

    private fun finishDebuggingOff(attempt: DebuggingAttempt, message: String) {
        if (debuggingOff !== attempt || attempt.ended) return
        attempt.ended = true // Invalidates queued continuations before any terminal persistence.
        if (!attempt.cleanupStarted) {
            attempt.cleanupStarted = true
            stopDesktopWithResult()
        }
        attempt.timeout?.let { main.removeCallbacks(it) }
        receiptWorker.execute {
            val receipt = "Last attempt: " + java.time.Instant.now().toString() + "\n" + message
            val saved = saveDebuggingReceipt(receipt)
            main.post {
                if (debuggingOff !== attempt) return@post
                debuggingOffMessage =
                    if (saved) receipt
                    else
                        "Could not save the result. Treat the three switches and ADB shutdown as unverified; check Developer options manually."
                debuggingOff = null
                status = "Desktop stop requested. Debugging-off result available in Settings."
                notifyUi()
                openDebuggingResult()
                stopForeground(true)
                stopSelf()
            }
        }
    }

    private fun openDebuggingResult() {
        try {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra("debuggingOffResult", true),
                ActivityOptions.makeBasic().setLaunchDisplayId(Display.DEFAULT_DISPLAY).toBundle(),
            )
        } catch (_: RuntimeException) {
            log("Open DexDroid on the phone for the debugging-off result")
        }
    }

    private fun controllerTask(): ActivityManager.AppTask? {
        try {
            val manager = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager?
            for (task in manager!!.getAppTasks()!!) {
                val info = task!!.getTaskInfo()
                val base = info!!.baseIntent.getComponent()
                if (
                    (info!!.numActivities > 0 &&
                        base != null &&
                        base == ComponentName(this, MainActivity::class.java!!))
                )
                    return task
            }
        } catch (error: RuntimeException) {
            log("Controller task lookup after Stop: " + error!!.message)
        }

        return null
    }

    open fun report(message: String?) {
        report(message, message)
    }

    private fun report(message: String?, diagnosticMessage: String?) {
        log(diagnosticMessage)
        main.post({
            status = message
            notifyUi()
        })
    }

    open fun notifyUi() {
        syncPhoneScreenOwner()
        if (!capabilitiesClosed) syncCapabilityOwner()
        if (::workspaceShortcut.isInitialized) workspaceShortcut.sessionChanged()
        if (listener != null) listener!!.changed()
        if (monitor != null && monitor!!.shell != null) monitor!!.shell!!.refresh()
    }

    open fun refreshShizukuState() {
        shizukuState = ShizukuSetup.detect(this, bridge != null)
    }

    open fun connect() {
        try {
            if (!Shizuku.pingBinder()) {
                refreshShizukuState()
                report(
                    if (
                        (getPackageManager()!!.getLaunchIntentForPackage(
                            "moe.shizuku.privileged.api"
                        ) == null)
                    )
                        "Install Shizuku, then start its wireless-debugging service."
                    else "Shizuku is stopped. Open Shizuku and start it through wireless debugging."
                )
                return
            }
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                shizukuState = ShizukuSetup.State.PERMISSION
                if (!permissionRequested && !permissionDenied) {
                    permissionRequested = true
                    log("Requesting Shizuku authorization")
                    Shizuku.requestPermission(71)
                }
                return
            }
            shizukuState =
                if (bridge != null) ShizukuSetup.State.CONNECTED else ShizukuSetup.State.READY
            if (bridge != null) {
                if (autoStartRequested) startDesktop()
                return
            }
            if (bound) return
            bound = true
            Shizuku.bindUserService(args!!, connection)
            report("Connecting to Shizuku…")
        } catch (e: Throwable) {
            bound = false
            permissionRequested = false
            report("Connection failed: " + e!!.message)
        }
    }

    open fun detect() {
        external = null
        for (display in displays!!.getDisplays()!!) {
            val flags = display!!.getFlags()
            if (
                (display!!.getDisplayId() != Display.DEFAULT_DISPLAY &&
                    !display!!.getName()!!.contains("DexDroid") &&
                    !display!!.getName()!!.contains("PortraitDesk") &&
                    ((display!!.getName()!!.contains("HDMI") ||
                        (flags and Display.FLAG_PRESENTATION) != 0)))
            ) {
                external = display
                break
            }
        }
        detectedIdentity = null
        if (external != null) {
            var unique: String? = null
            try {
                unique = Display::class.java!!.getMethod("getUniqueId").invoke(external) as String?
            } catch (unavailable: Exception) {
                // Hidden on some ROMs; capability matching remains usable without bypassing policy.
            }

            val modes = ArrayList<String>()
            for (mode in external!!.getSupportedModes()!!) modes.add(
                (mode!!.getPhysicalWidth().toString() +
                    "x" +
                    mode!!.getPhysicalHeight() +
                    "@" +
                    Math.round(mode!!.getRefreshRate()))
            )
            detectedIdentity = MonitorProfiles.identity(unique, external!!.getName(), modes)
        }
        notifyUi()
    }

    open fun monitorIdentity(): String? {
        return if (external == null) null else detectedIdentity
    }

    open fun monitorMatchingDescription(): String {
        if (external == null) return "Connect a monitor to remember its profile"
        return if (detectedIdentity != null && detectedIdentity!!.startsWith("physical."))
            "Matches Android's physical monitor identity. Port/adapter changes may require reassignment."
        else
            "Matches monitor name and reported modes. Identical monitors share this binding; switch profiles manually if needed."
    }

    open fun monitorProfiles(): MonitorProfiles {
        return MonitorProfiles(MonitorProfilePreferences(prefs))
    }

    open fun recommendedMonitorConfiguration(): MonitorProfiles.Configuration {
        val remembered = monitorProfiles().remembered(monitorIdentity())
        if (remembered != null) return remembered
        var w = if (external == null) 1920 else external!!.getMode()!!.getPhysicalWidth()
        var h = if (external == null) 1200 else external!!.getMode()!!.getPhysicalHeight()
        val scale = Math.min(1f, 4096f / Math.max(w, h))
        w = Math.max(480, Math.round(w * scale))
        h = Math.max(480, Math.round(h * scale))
        return MonitorProfiles.Configuration(
            w,
            h,
            Geometry.recommendedDpi(Math.min(w, h)),
            Math.floorMod(prefs!!.getInt("rotation", 0), 4),
        )
    }

    open fun monitorProfileStatus(): String {
        val profile = monitorProfiles().bound(monitorIdentity())
        if (profile == null)
            return if (monitorProfiles().remembered(monitorIdentity()) == null) "No saved profile"
            else "Custom monitor settings"
        val modified =
            (id >= 0 &&
                profile!!.configuration !=
                    MonitorProfiles.Configuration(baseW, baseH, dpi, defaultRotation))
        return profile!!.name!! + (if (modified) " (modified)" else "")
    }

    private fun profileEditable(needsDesktop: Boolean): Boolean {
        if (busy || awaitingConfirmation()) {
            report("Finish the pending display change first")
            return false
        }
        if (needsDesktop && (external == null || id < 0 || monitorIdentity() == null)) {
            report("Connect a monitor and start the desktop first")
            return false
        }
        return true
    }

    open fun saveMonitorProfile(name: String?): String? {
        if (!profileEditable(true)) return null
        try {
            val profile =
                monitorProfiles()
                    .create(
                        name,
                        MonitorProfiles.Configuration(baseW, baseH, dpi, rotation),
                        monitorIdentity(),
                    )
            monitorProfiles().importLegacy(monitorIdentity(), monitorKey(), null)
            defaultRotation = rotation
            report("Saved monitor profile: " + profile.name!!, "Named monitor profile saved")
            notifyUi()
            return profile.id
        } catch (e: IllegalArgumentException) {
            report(e!!.message)
            return null
        }
    }

    open fun renameMonitorProfile(id: String?, name: String?) {
        if (!profileEditable(false)) return
        try {
            monitorProfiles().rename(id, name)
            report("Monitor profile renamed")
        } catch (e: IllegalArgumentException) {
            report(e!!.message)
        }

        notifyUi()
    }

    open fun updateMonitorProfile(profileId: String?) {
        if (!profileEditable(true)) return
        try {
            monitorProfiles()
                .update(profileId, MonitorProfiles.Configuration(baseW, baseH, dpi, rotation))
            val boundProfile = monitorProfiles().bound(monitorIdentity())
            if (boundProfile != null && boundProfile!!.id == profileId) {
                defaultRotation = rotation
                monitorProfiles().clearWorking(monitorIdentity())
            }
            report("Monitor profile updated from current display")
        } catch (e: IllegalArgumentException) {
            report(e!!.message)
        }

        notifyUi()
    }

    open fun deleteMonitorProfile(profileId: String?) {
        if (!profileEditable(false)) return
        monitorProfiles().delete(profileId)
        report("Monitor profile deleted. Current display unchanged.")
        notifyUi()
    }

    open fun applyMonitorProfile(profileId: String?) {
        cancelWorkspaceRestore()
        if (!profileEditable(true)) return
        val profile = monitorProfiles().find(profileId)
        if (profile == null) {
            report("Profile no longer exists")
            return
        }
        beginPreview(profile!!.configuration!!, profile)
    }

    open fun monitorKey(): String {
        if (external == null) return "none"
        val modes = ArrayList<String>()
        for (mode in external!!.getSupportedModes()!!) modes.add(
            (mode!!.getPhysicalWidth().toString() +
                "x" +
                mode!!.getPhysicalHeight() +
                "@" +
                Math.round(mode!!.getRefreshRate()))
        )
        Collections.sort<String>(modes)
        return ("monitor." +
            external!!.getName() +
            "." +
            Integer.toHexString(modes.toString()!!.hashCode()))
    }

    open fun capabilities(): String {
        if (external == null) return "No external monitor detected"
        val mode = external!!.getMode()
        val metrics = DisplayMetrics()
        external!!.getRealMetrics(metrics)
        val physical =
            if (
                ((metrics.xdpi >= 30 &&
                    metrics.xdpi <= 600 &&
                    metrics.ydpi >= 30 &&
                    metrics.ydpi <= 600))
            )
                String.format(Locale.US, "%.0f / %.0f", metrics.xdpi, metrics.ydpi)
            else "unknown (unreliable report)"
        val text =
            StringBuilder(
                (external!!.getName() +
                    "\nCurrent output: " +
                    mode!!.getPhysicalWidth() +
                    " × " +
                    mode!!.getPhysicalHeight() +
                    " @ " +
                    Math.round(mode!!.getRefreshRate()) +
                    " Hz\nPhysical DPI: " +
                    physical +
                    "\nReported signal modes:\n")
            )
        for (m in external!!.getSupportedModes()!!) text
            .append(m!!.getPhysicalWidth())
            .append(" × ")
            .append(m!!.getPhysicalHeight())
            .append(" @ ")
            .append(Math.round(m!!.getRefreshRate()))
            .append(" Hz\n")
        return (text.toString() +
            "\nExternal touch: " +
            externalTouchDevices() +
            "\nDesktop resolution and UI DPI are independently adjustable. Signal-mode switching is not yet validated on JoyUI. " +
            monitorMatchingDescription())
    }

    open fun width(): Int {
        return if (rotation % 2 == 0) baseW else baseH
    }

    open fun height(): Int {
        return if (rotation % 2 == 0) baseH else baseW
    }

    internal fun viewport(): DesktopViewport =
        DesktopViewport(width(), height(), dpi, monitorNavigationEnabled())

    internal fun appWidth(): Int = viewport().appWidth

    internal fun appHeight(): Int = viewport().appHeight

    internal fun centerAppsEnabled(): Boolean = prefs?.getBoolean("centerApps", true) != false

    internal fun setCenterAppsEnabled(enabled: Boolean) {
        cancelInput()
        prefs!!.edit().putBoolean("centerApps", enabled).apply()
        split?.layoutViews()
        report(if (enabled) "Center Apps button shown" else "Center Apps button hidden")
    }

    fun interface ForegroundPromotion {
        fun start(notification: Notification?)
    }

    private fun promoteForeground(notification: Notification?) {
        startService(Intent(this, SessionService::class.java))
        if (Build.VERSION.SDK_INT >= 34)
            startForeground(
                1,
                notification!!,
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        else startForeground(1, notification)
    }

    open fun awaitMonitorHost() {
        cancelMonitorStartupDeadline()
        val expected = monitor
        val token = generation
        monitorStartupDeadline = Runnable {
            if (
                (monitor === expected &&
                    expected != null &&
                    token == generation &&
                    expected!!.host == null)
            ) {
                stopDesktop()
                report("Monitor startup timed out. Open DexDroid on the phone to retry.")
            }
        }
        main.postDelayed(monitorStartupDeadline!!, 5000)
    }

    private fun cancelMonitorStartupDeadline() {
        if (monitorStartupDeadline != null) main.removeCallbacks(monitorStartupDeadline!!)
        monitorStartupDeadline = null
    }

    open fun startDesktop() {
        if (debuggingGuard()) return
        if (::workspaceShortcut.isInitialized && workspaceShortcut.active && !workspaceMutation) {
            workspaceShortcut.sessionChanged()
            return
        }
        if (bridge == null) {
            ensureDesktop()
            return
        }
        if (monitor != null) return
        detect()
        if (external == null) {
            report("Waiting for an external monitor")
            return
        }
        val key = monitorKey()
        if (prefs!!.contains(key + ".w")) {
            var legacy: MonitorProfiles.Configuration? = null
            try {
                legacy =
                    MonitorProfiles.Configuration(
                        prefs!!.getInt(key + ".w", 0),
                        prefs!!.getInt(key + ".h", 0),
                        prefs!!.getInt(key + ".dpi", 0),
                        Math.floorMod(prefs!!.getInt("rotation", 0), 4),
                    )
            } catch (invalid: IllegalArgumentException) {
                log("Invalid legacy monitor settings ignored")
            } catch (invalid: ClassCastException) {
                log("Invalid legacy monitor settings ignored")
            }

            monitorProfiles().importLegacy(monitorIdentity(), key, legacy)
        }
        val configuration = recommendedMonitorConfiguration()
        baseW = configuration.width
        baseH = configuration.height
        dpi = configuration.dpi
        defaultRotation = configuration.rotation
        rotation = workspaceStartup?.rotation ?: defaultRotation
        cx = width() / 2f
        cy = height() / 2f
        hideMonitorPointer()
        busy = true
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager?
            nm!!.createNotificationChannel(
                NotificationChannel(
                    "desktop",
                    "Desktop session",
                    NotificationManager.IMPORTANCE_LOW,
                )
            )
            val open =
                PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    ActivityOptions.makeBasic()!!.setLaunchDisplayId(Display.DEFAULT_DISPLAY)!!
                        .toBundle(),
                )
            val stop =
                PendingIntent.getService(
                    this,
                    1,
                    Intent(this, SessionService::class.java).setAction("stop"),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            val notification =
                Notification.Builder(this, "desktop")
                    .setSmallIcon(android.R.drawable.ic_menu_view)
                    .setContentTitle("DexDroid desktop running")
                    .setContentText("Tap to return to the touchpad")
                    .setContentIntent(open)
                    .addAction(Notification.Action.Builder(null, "Stop", stop).build())
                    .setOngoing(true)
                    .build()
            foregroundPromotion!!.start(notification)
            sessionWakeLock!!.acquire()
            desktopApp = false
            activePackage = ""
            activeComponent = null
            nativeKeyboardFocusMode = nativeMonitorKeyboardEnabled()
            monitor = Monitor(external)
            workspaceRetainedGeneration = null
            val hostIntent =
                Intent(this, MonitorActivity::class.java)
                    .addFlags((Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK))
                    .putExtra("generation", generation)
                    .putExtra("monitorToken", monitor!!.token)
            if (
                (Build.VERSION.SDK_INT >= 36 &&
                    getSystemService<ActivityManager?>(ActivityManager::class.java!!)!!
                        .isActivityStartAllowedOnDisplay(
                            this,
                            external!!.getDisplayId(),
                            hostIntent,
                        ))
            ) {
                log("Monitor host: independent Activity")
                startActivity(
                    hostIntent,
                    ActivityOptions.makeBasic()!!.setLaunchDisplayId(external!!.getDisplayId())!!
                        .toBundle(),
                )
                awaitMonitorHost()
            } else {
                if (Build.VERSION.SDK_INT >= 36)
                    log(
                        "Monitor host: Presentation fallback; Android may close it when the phone task is removed"
                    )
                monitor!!.show()
            }
            report("Starting desktop…")
        } catch (e: Throwable) {
            stopDesktop()
            report(
                ("Monitor unavailable: " + e!!.message + ". Open DexDroid on the phone to retry.")
            )
        }
    }

    fun interface Work {
        @Throws(Exception::class) fun run(target: IDeskService?)
    }

    private fun queue(action: Work?) {
        val target = bridge
        val token = generation
        worker.execute({
            if (token != generation || target == null) {
                log("Queued operation discarded: session changed or bridge unavailable")
                return@execute
            }
            try {
                action!!.run(target)
            } catch (e: Throwable) {
                report("Desktop operation failed: " + e!!.message)
            }
        })
    }

    private fun physicalMonitorInputActive(): Boolean {
        return ((split != null && split!!.physicalActive()) ||
            monitorContacts != null ||
            ((monitor != null &&
                ((monitor!!.waitingForFocus ||
                    (monitor!!.shell != null && monitor!!.shell!!.physicalActive()))))))
    }

    open fun touch(action: Int, xs: FloatArray?, ys: FloatArray?) {
        if (id < 0 || busy || physicalMonitorInputActive()) return
        val masked = action and 255
        if (split != null) {
            updateRelayPointerHold(masked)
            showTouchpadPointer()
            if (
                monitor != null &&
                    monitor!!.shell != null &&
                    monitor!!.shell!!.phone(action, xs, ys)
            )
                return
            split!!.phoneTouch(action, xs, ys)
            return
        }
        if (masked == MotionEvent.ACTION_DOWN) {
            showTouchpadPointer()
            cancelPhoneInput()
        }
        updateRelayPointerHold(masked)
        schedulePointerHide()
        if (monitor != null && monitor!!.shell != null && monitor!!.shell!!.phone(action, xs, ys))
            return
        if (
            xs == null ||
                ys == null ||
                xs.size != ys.size ||
                xs.indices.any { !viewport().containsApp(xs[it], ys[it]) }
        ) {
            cancelPhoneInput()
            return
        }
        if (masked != MotionEvent.ACTION_DOWN && contactsX == null) return
        if (masked == MotionEvent.ACTION_MOVE && worker.getQueue()!!.size > 32) return
        if (masked == MotionEvent.ACTION_UP || masked == MotionEvent.ACTION_CANCEL) {
            contactsX = null
            contactsY = null
        } else if (masked == MotionEvent.ACTION_POINTER_UP) {
            val remaining = if (((action shr 8) and 255) == 0) 1 else 0
            contactsX = floatArrayOf(xs!![remaining])
            contactsY = floatArrayOf(ys!![remaining])
        } else {
            contactsX = xs!!.clone()
            contactsY = ys!!.clone()
        }
        val target = id
        val observation =
            if (masked == MotionEvent.ACTION_DOWN || masked == MotionEvent.ACTION_UP)
                syncCapabilityOwner()
            else null
        queue({ s ->
            try {
                s!!.touch(target, action, xs, ys)
                observation?.let {
                    observeCapabilityInput(it, DeviceCapabilities.InputObservation.TOUCH_ACCEPTED)
                }
            } catch (error: Throwable) {
                observation?.let {
                    observeCapabilityInput(it, DeviceCapabilities.InputObservation.FAILED)
                }
                throw error
            }
        })
    }

    open fun click() {
        touch(0, floatArrayOf(cx), floatArrayOf(cy))
        touch(1, floatArrayOf(cx), floatArrayOf(cy))
    }

    internal fun appProfile(pkg: String): AppPreferences = AppPreferences.read(prefs!!, pkg)

    internal fun singleLaunchAngle(pkg: String): Int {
        val profile = appProfile(pkg)
        return profile.orientation?.singleRotation(baseW, baseH, defaultRotation)
            ?: profile.legacyRotation
            ?: defaultRotation
    }

    internal fun launchOrientationLabel(
        component: ComponentName,
        legacyLabels: Array<out String?>,
    ): String = savedOrientationLabel(component.packageName, legacyLabels)

    internal fun savedOrientationLabel(pkg: String, legacyLabels: Array<out String?>): String {
        val profile = appProfile(pkg)
        return profile.orientation?.let { if (split != null) it.paneLabel() else it.label }
            ?: profile.legacyRotation?.takeIf { split == null }?.let { legacyLabels.getOrNull(it) }
            ?: if (split == null) "Session orientation" else "Follow pane"
    }

    internal fun saveAppProfile(
        pkg: String,
        orientation: AppOrientation?,
        swipe: Boolean?,
        speed: Float?,
    ) {
        AppPreferences.save(prefs!!, pkg, orientation, swipe, speed)
        report("Saved app settings")
    }

    internal fun resetAppProfile(pkg: String) {
        AppPreferences.reset(prefs!!, pkg)
        report("Reset saved app settings")
    }

    internal fun currentAppOrientation(pkg: String): AppOrientation? {
        val workspace = split
        if (workspace != null) return workspace.orientationForPackage(pkg)
        if (activePackage != pkg || !desktopApp || busy) return null
        val landscape = (baseW >= baseH) == (rotation % 2 == 0)
        return AppOrientation.fromCode((if (landscape) 0 else 1) + if (rotation >= 2) 2 else 0)
    }

    open fun scrollSpeed(): Float = appProfile(activePackage.orEmpty()).speed

    open fun swipeScrolling(): Boolean = appProfile(activePackage.orEmpty()).swipe

    internal data class ScrollEditorTarget(
        val pkg: String,
        val workspace: SplitWorkspace?,
        val pane: Int,
        val owner: Long,
        val selection: Long,
        val display: Int,
        val generation: Int,
    )

    private var singleScrollOwner = 0L

    internal fun scrollEditorTarget(): ScrollEditorTarget? {
        val pkg = activePackage.orEmpty()
        if (id < 0 || pkg.isEmpty()) return null
        val workspace = split
        if (workspace == null && !desktopApp) return null
        val pane = workspace?.selected() ?: 0
        if (workspace != null && workspace.componentAt(pane)?.packageName != pkg) return null
        return ScrollEditorTarget(
            pkg,
            workspace,
            pane,
            workspace?.appOwnerGeneration(pane) ?: singleScrollOwner,
            workspace?.selectionGeneration ?: 0L,
            id,
            generation,
        )
    }

    internal fun canEditScroll(target: ScrollEditorTarget): Boolean =
        scrollEditorTarget() == target &&
            !busy &&
            !awaitingConfirmation() &&
            split?.paneChanging() != true

    internal fun editScrollMode(target: ScrollEditorTarget, swipe: Boolean) {
        if (canEditScroll(target)) setSwipeScrolling(swipe)
    }

    internal fun editScrollSpeed(target: ScrollEditorTarget, speed: Float) {
        if (!canEditScroll(target)) return
        prefs!!.edit().putFloat("scrollSpeed.${target.pkg}", speed).apply()
        report("Scroll speed · ${Math.round(speed * 100)}%")
    }

    open fun setSwipeScrolling(swipe: Boolean) {
        if (activePackage!!.isEmpty()) {
            report("Launch an app first")
            return
        }
        cancelPhoneInput()
        prefs!!.edit()!!.putBoolean("swipeScroll." + activePackage!!, swipe)!!.apply()
        report(
            if (swipe) "Swipe scrolling saved for active app"
            else "Wheel scrolling saved for active app"
        )
    }

    open fun saveAppSettings() {
        if (activePackage!!.isEmpty()) {
            report("Launch an app first")
            return
        }
        val saved = prefs!!.edit()
        val workspace = split
        if (workspace == null) {
            saved!!
                .putInt("app." + activePackage!!, rotation)
                .remove("appOrientation." + activePackage!!)
        } else {
            val orientation = currentAppOrientation(activePackage!!) ?: return
            saved!!
                .putInt("appOrientation." + activePackage!!, orientation.code)
                .remove("app." + activePackage!!)
        }
        saved!!
            .putFloat("scrollSpeed." + activePackage!!, scrollSpeed())!!
            .putBoolean("swipeScroll." + activePackage!!, swipeScrolling())!!
            .apply()
        report("Rotation, scroll mode and speed saved for active app")
    }

    open fun resetAppSettings() {
        if (activePackage!!.isEmpty()) {
            report("Launch an app first")
            return
        }
        if (busy) {
            report("Wait for the display change to finish")
            return
        }
        cancelPhoneInput()
        prefs!!
            .edit()!!
            .remove("app." + activePackage!!)!!
            .remove("appOrientation." + activePackage!!)!!
            .remove("scrollSpeed." + activePackage!!)!!
            .remove("swipeScroll." + activePackage!!)!!
            .apply()
        if (split == null && id >= 0 && rotation != defaultRotation) rotate(defaultRotation, false)
        report("Active app settings reset to defaults")
    }

    open fun showTouchpadPointer() {
        if (id < 0 || busy || physicalMonitorInputActive()) return
        pointerIdle.activity(SystemClock.uptimeMillis())
        resetPointerAnimation()
        pointerVisible = true
        if (monitor != null && monitor!!.cursor != null) monitor!!.cursor!!.invalidate()
        schedulePointerHide()
    }

    open fun hideMonitorPointer() {
        pointerIdle.clear()
        relayPointerHold = null
        controllerPointerHold = null
        pointerExpiry?.let { main.removeCallbacks(it) }
        pointerExpiry = null
        resetPointerAnimation()
        pointerVisible = false
        if (monitor != null && monitor!!.cursor != null) monitor!!.cursor!!.invalidate()
    }

    internal fun beginPadPointer(): PointerIdle.Hold? {
        if (id < 0 || busy || physicalMonitorInputActive()) return null
        val token = pointerIdle.begin(PointerIdle.Source.PAD, SystemClock.uptimeMillis())
        showTouchpadPointer()
        return token
    }

    internal fun endPadPointer(token: PointerIdle.Hold?) {
        if (
            token != null &&
                pointerIdle.release(PointerIdle.Source.PAD, token, SystemClock.uptimeMillis())
        )
            schedulePointerHide()
    }

    private fun updateRelayPointerHold(action: Int) {
        if (action == MotionEvent.ACTION_DOWN) {
            relayPointerHold =
                pointerIdle.begin(PointerIdle.Source.RELAY, SystemClock.uptimeMillis())
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            relayPointerHold?.let {
                pointerIdle.release(PointerIdle.Source.RELAY, it, SystemClock.uptimeMillis())
            }
            relayPointerHold = null
        }
    }

    private fun resetPointerAnimation() {
        monitor?.cursor?.let { cursor ->
            cursor.animate().withEndAction(null).cancel()
            cursor.alpha = 1f
        }
    }

    private fun schedulePointerHide() {
        pointerExpiry?.let { main.removeCallbacks(it) }
        pointerExpiry = null
        if (!pointerVisible) return
        val deadline = pointerIdle.deadline() ?: return
        val revision = pointerIdle.revision
        val ownerGeneration = generation
        val ownerDisplay = id
        val owner = monitor
        val cursor = owner?.cursor
        fun current() =
            generation == ownerGeneration &&
                id == ownerDisplay &&
                monitor === owner &&
                owner?.cursor === cursor &&
                pointerVisible &&
                pointerIdle.due(SystemClock.uptimeMillis(), revision)
        val expiry = Runnable {
            if (!current()) return@Runnable
            if (cursor == null) hideMonitorPointer()
            else
                cursor
                    .animate()
                    .alpha(0f)
                    .setDuration(PointerIdle.FADE_MS)
                    .withEndAction { if (current()) hideMonitorPointer() }
                    .start()
        }
        pointerExpiry = expiry
        main.postAtTime(expiry, deadline)
    }

    internal data class PhoneScroll(
        val profile: AppPreferences,
        val x: Float,
        val y: Float,
        val workspace: SplitWorkspace?,
        val target: SplitWorkspace.ScrollTarget?,
        val shell: MonitorShell?,
        val current: () -> Boolean,
    )

    internal fun capturePhoneScroll(): PhoneScroll? {
        if (id < 0 || busy || physicalMonitorInputActive()) return null
        val display = id
        val sessionGeneration = generation
        val workspace = split
        val scrollGeneration = workspace?.phoneScrollGeneration
        val x = cx
        val y = cy
        val shell = monitor?.shell?.takeIf { it.hit(x, y) }
        val target =
            if (shell == null && workspace != null) {
                workspace.scrollTarget(x, y) ?: return null
            } else null
        val pkg = activePackage.orEmpty()
        return PhoneScroll(appProfile(target?.pkg ?: pkg), x, y, workspace, target, shell) {
            generation == sessionGeneration &&
                id == display &&
                split === workspace &&
                !busy &&
                !physicalMonitorInputActive() &&
                workspace?.phoneScrollGeneration == scrollGeneration &&
                monitor?.shell?.takeIf { it.hit(x, y) } === shell &&
                (target?.current?.invoke() ?: (activePackage.orEmpty() == pkg))
        }
    }

    open fun wheel(dx: Float, dy: Float) {
        capturePhoneScroll()?.let { wheelGesture(it, dx, dy) }
    }

    internal fun swipeGesture(gesture: PhoneScroll, action: Int, x: Float, y: Float) {
        if (!gesture.current()) return
        val target = gesture.target
        if (target == null) {
            touch(action, floatArrayOf(x), floatArrayOf(y))
        } else {
            updateRelayPointerHold(action)
            showTouchpadPointer()
            gesture.workspace!!.phoneTouch(action, floatArrayOf(x), floatArrayOf(y), target.pane)
        }
    }

    internal fun wheelGesture(gesture: PhoneScroll, dx: Float, dy: Float) {
        if (!gesture.current() || worker.getQueue()!!.size > 32) return
        val horizontal = dx * gesture.profile.speed
        val vertical = dy * gesture.profile.speed
        val x = gesture.x
        val y = gesture.y
        showTouchpadPointer()
        if (gesture.shell?.wheel(x, y, horizontal, vertical) == true) return
        val paneTarget = gesture.target
        if (paneTarget != null) {
            gesture.workspace!!.wheel(paneTarget, x, y, horizontal, vertical)
            return
        }
        if (!viewport().containsApp(x, y)) return
        val display = id
        val observation = syncCapabilityOwner()
        queue({ s ->
            try {
                s!!.scroll(display, x, y, horizontal, vertical)
                observeCapabilityInput(
                    observation,
                    DeviceCapabilities.InputObservation.SCROLL_ACCEPTED,
                )
            } catch (error: Throwable) {
                observeCapabilityInput(observation, DeviceCapabilities.InputObservation.FAILED)
                throw error
            }
        })
    }

    open fun key(key: Int) {
        if (id < 0 || busy) {
            log(
                ("Key ignored: " +
                    KeyEvent.keyCodeToString(key) +
                    "; desktop " +
                    (if (id < 0) "unavailable" else "busy"))
            )
            return
        }
        if (
            (key == KeyEvent.KEYCODE_BACK &&
                monitor != null &&
                monitor!!.shell != null &&
                monitor!!.shell!!.isOpen)
        ) {
            monitor!!.shell!!.back()
            return
        }
        if (key == KeyEvent.KEYCODE_BACK && !desktopApp) {
            log("Idle Back ignored")
            return
        }
        if (split != null) {
            split!!.keyCode(key)
            return
        }
        val target = id
        log("Key queued: " + KeyEvent.keyCodeToString(key) + " -> display " + target)
        queue({ s ->
            s!!.key(target, key)
            log("Key sent: " + KeyEvent.keyCodeToString(key) + " -> display " + target)
        })
    }

    open fun move(dx: Float, dy: Float) {
        if (physicalMonitorInputActive()) return
        showTouchpadPointer()
        cx = Geometry.clamp(cx + dx, 0f, (width() - 1).toFloat())
        cy = Geometry.clamp(cy + dy, 0f, (height() - 1).toFloat())
        if (monitor != null && monitor!!.cursor != null) monitor!!.cursor!!.invalidate()
    }

    open fun center() {
        if (split != null) {
            val box =
                split!!.state().pane(split!!.selected(), appWidth(), appHeight(), split!!.gap())
            cx = box.x + box.width / 2f
            cy = box.y + box.height / 2f
            move(0f, 0f)
            return
        }
        cx = appWidth() / 2f
        cy = appHeight() / 2f
        move(0f, 0f)
    }

    open fun cancelPhoneInput() {
        updateRelayPointerHold(MotionEvent.ACTION_CANCEL)
        controllerPointerHold?.let {
            pointerIdle.release(PointerIdle.Source.CONTROLLER, it, SystemClock.uptimeMillis())
        }
        controllerPointerHold = null
        schedulePointerHide()
        if (split != null) split!!.cancelPhone()
        if (monitor != null && monitor!!.shell != null) monitor!!.shell!!.cancelPhone()
        if (id >= 0 && contactsX != null) {
            val target = id
            val x = contactsX
            val y = contactsY
            contactsX = null
            contactsY = null
            queue({ s -> s!!.touch(target, MotionEvent.ACTION_CANCEL, x, y) })
        }
    }

    open fun cancelInput() {
        hideMonitorPointer()
        if (BuildConfig.DEBUG) split?.traceCancellation("session-generation-$generation")
        if (split != null) split!!.cancelInput()
        cancelPhoneInput()
        cancelMonitorInput()
        if (monitor != null && monitor!!.shell != null) monitor!!.shell!!.cancelAll()
    }

    open fun cancelMonitorGesture() {
        cancelMonitorInput()
    }

    open fun monitorNavigationEnabled(): Boolean {
        return prefs!!.getBoolean("monitorNavigation", true)
    }

    open fun setMonitorNavigationEnabled(enabled: Boolean) {
        if (enabled == monitorNavigationEnabled()) return
        if (busy || awaitingConfirmation()) {
            report("Finish the current display change first")
            return
        }
        cancelWorkspaceRestore()
        report("Updating navigation and app area…")
        configure(
            baseW,
            baseH,
            dpi,
            rotation,
            Runnable {
                report(if (enabled) "Monitor edge navigation enabled" else "Taskbar enabled")
            },
            navigation = enabled,
        )
    }

    private fun relay(event: MotionEvent) {
        val target = id
        val token = generation
        val service = bridge
        val action = event.actionMasked
        val ownership = monitorAdmission
        if (
            ((event.getActionMasked() == MotionEvent.ACTION_MOVE &&
                worker.getQueue()!!.size > 32) || target < 0)
        ) {
            event.recycle()
            return
        }
        worker.execute({
            try {
                if (service == null) return@execute
                val terminalCancel =
                    ownership != null &&
                        action != MotionEvent.ACTION_DOWN &&
                        (action == MotionEvent.ACTION_CANCEL || ownership.isRevoked())
                if (token != generation && !terminalCancel) return@execute
                if (ownership != null) {
                    if (
                        action == MotionEvent.ACTION_DOWN &&
                            (!ownership.isCurrent() ||
                                SystemClock.uptimeMillis() - event.downTime !in
                                    0 until MonitorTouchReadback.CONTACT_BUDGET_MS)
                    )
                        return@execute
                    if (terminalCancel) event.action = MotionEvent.ACTION_CANCEL
                    service.relayMonitorTouch(target, event, ownership)
                } else {
                    service.relayTouch(target, event)
                }
            } catch (e: Throwable) {
                report("Monitor touch failed: " + e!!.message)
            } finally {
                event.recycle()
            }
        })
    }

    private fun cancelMonitorInput(retirePending: Boolean = true) {
        if (retirePending) monitorCancellation.incrementAndGet()
        monitorAdmission?.revoked = true
        if (monitor != null) monitor!!.discardPendingTouch()
        if (split != null) split!!.cancelMonitorGesture()
        if (monitorContacts != null) {
            val cancel = MotionEvent.obtainNoHistory(monitorContacts)
            cancel!!.setAction(MotionEvent.ACTION_CANCEL)
            relay(cancel!!)
            monitorContacts!!.recycle()
            monitorContacts = null
        }
        monitorAdmission = null
        monitorBlocked = true
    }

    open fun setMonitorTouchEnabled(enabled: Boolean) {
        cancelMonitorInput()
        prefs!!.edit()!!.putBoolean("monitorTouch", enabled)!!.apply()
        report(if (enabled) "Monitor touch enabled" else "Monitor touch disabled")
    }

    open fun monitorTouchEnabled(): Boolean {
        return prefs!!.getBoolean("monitorTouch", true)
    }

    /** Only the physical monitor window calls this. Injected events target the virtual display. */
    open fun monitorTouch(original: MotionEvent?, physicalW: Float, physicalH: Float): Boolean {
        if (split != null) return split!!.physical(original, physicalW, physicalH)
        if (!original!!.isFromSource(InputDevice.SOURCE_TOUCHSCREEN) || external == null)
            return false
        val action = original!!.getActionMasked()
        if (action == MotionEvent.ACTION_DOWN) {
            hideMonitorPointer()
        }
        if (action == MotionEvent.ACTION_DOWN)
            android.util.Log.i(
                "DexDroidTouch",
                ("physical DOWN target=" +
                    id +
                    " busy=" +
                    busy +
                    " enabled=" +
                    monitorTouchEnabled() +
                    " size=" +
                    physicalW +
                    "x" +
                    physicalH),
            )
        if (action == MotionEvent.ACTION_DOWN) {
            cancelMonitorInput(retirePending = false)
            monitorBlocked = false
        }
        if (!monitorTouchEnabled() || id < 0 || busy) {
            if (action == MotionEvent.ACTION_DOWN)
                log(
                    ("Monitor touch ignored: enabled=" +
                        monitorTouchEnabled() +
                        " display=" +
                        id +
                        " busy=" +
                        busy)
                )
            cancelMonitorInput()
            return true
        }
        if (
            Build.VERSION.SDK_INT == 30 &&
                action == MotionEvent.ACTION_DOWN &&
                worker.queue.size >= 32
        ) {
            monitorBlocked = true
        }
        if (monitorBlocked) return true
        if (action != MotionEvent.ACTION_DOWN && monitorContacts == null) return true
        for (i in 0 until original!!.getPointerCount()) if (
            (Geometry.unmap(
                    original!!.getX(i),
                    original!!.getY(i),
                    rotation,
                    physicalW,
                    physicalH,
                    width(),
                    height(),
                )
                ?.let { viewport().containsApp(it[0], it[1]) } != true)
        ) {
            log("Monitor touch canceled: contact outside desktop Fit area")
            cancelMonitorInput()
            return true
        }
        if (action == MotionEvent.ACTION_DOWN) {
            cancelPhoneInput()
            if (Build.VERSION.SDK_INT == 30) monitorAdmission = MonitorAdmission()
        } else if (action == MotionEvent.ACTION_CANCEL) {
            monitorAdmission?.revoked = true
        }
        val src =
            floatArrayOf(
                0f,
                0f,
                width().toFloat(),
                0f,
                width().toFloat(),
                height().toFloat(),
                0f,
                height().toFloat(),
            )
        val dst = FloatArray(8)
        val corners =
            arrayOf<FloatArray?>(
                floatArrayOf(0f, 0f),
                floatArrayOf(1f, 0f),
                floatArrayOf(1f, 1f),
                floatArrayOf(0f, 1f),
            )
        for (i in 0..3) {
            val p =
                Geometry.map(
                    corners!![i]!![0],
                    corners!![i]!![1],
                    rotation,
                    physicalW,
                    physicalH,
                    width(),
                    height(),
                )
            dst[i * 2] = p[0]
            dst[i * 2 + 1] = p[1]
        }
        val forward = Matrix()
        val inverse = Matrix()
        forward.setPolyToPoly(src, 0, dst, 0, 4)
        if (!forward.invert(inverse)) {
            cancelMonitorInput()
            return true
        }
        var mapped = MotionEvent.obtain(original)
        mapped!!.transform(inverse)
        mapped = boundMonitorContacts(mapped!!)
        cx = Geometry.clamp(mapped!!.getX(), 0f, (width() - 1).toFloat())
        cy = Geometry.clamp(mapped!!.getY(), 0f, (height() - 1).toFloat())
        if (monitor != null && monitor!!.cursor != null) monitor!!.cursor!!.invalidate()
        if (monitorContacts != null) monitorContacts!!.recycle()
        monitorContacts = mapped!!.remainingMonitorContacts()
        if (action != MotionEvent.ACTION_MOVE)
            log(
                ("Monitor touch: " +
                    MotionEvent.actionToString(original!!.getAction()) +
                    " pointers=" +
                    original!!.getPointerCount())
            )
        relay(mapped!!)
        if (monitorContacts == null) monitorAdmission = null
        return true
    }

    /** An exact rotated screen edge can map to width/height; use the last valid pixel. */
    private fun boundMonitorContacts(event: MotionEvent): MotionEvent? {
        var needsClamp = false
        for (i in 0 until event.getPointerCount()) if (
            (event.getX(i) < 0 ||
                event.getY(i) < 0 ||
                event.getX(i) > width() - 1 ||
                event.getY(i) > height() - 1)
        )
            needsClamp = true
        if (!needsClamp) return event
        val count = event.getPointerCount()
        val props = arrayOfNulls<MotionEvent.PointerProperties?>(count)
        val coords = arrayOfNulls<MotionEvent.PointerCoords?>(count)
        for (i in 0 until count) {
            props[i] = MotionEvent.PointerProperties()
            coords[i] = MotionEvent.PointerCoords()
            event.getPointerProperties(i, props[i])
            event.getPointerCoords(i, coords[i])
            coords[i]!!.x = Geometry.clamp(coords[i]!!.x, 0f, (width() - 1).toFloat())
            coords[i]!!.y = Geometry.clamp(coords[i]!!.y, 0f, (height() - 1).toFloat())
        }
        val bounded =
            MotionEvent.obtain(
                event.getDownTime(),
                event.getEventTime(),
                event.getAction(),
                count,
                props,
                coords,
                event.getMetaState(),
                event.getButtonState(),
                event.getXPrecision(),
                event.getYPrecision(),
                event.getDeviceId(),
                event.getEdgeFlags(),
                event.getSource(),
                event.getFlags(),
            )
        event.recycle()
        return bounded
    }

    open fun externalTouchDevices(): String {
        val names = StringBuilder()
        for (deviceId in InputDevice.getDeviceIds()!!) {
            val device = InputDevice.getDevice(deviceId)
            if (
                (device != null &&
                    device!!.isExternal() &&
                    device!!.supportsSource(InputDevice.SOURCE_TOUCHSCREEN))
            ) {
                if (names.length > 0) names.append(", ")
                names.append(device!!.getName())
            }
        }
        return if (names.length == 0) "No external touchscreen detected" else names.toString()
    }

    open fun monitorInputView(): View? {
        val window = monitorWindow()
        return if (window == null) null else window!!.getDecorView()
    }

    open fun monitorShellView(): View? {
        return if (monitor == null || monitor!!.shell == null) null else monitor!!.shell!!.root
    }

    open fun monitorShellPage(): String? {
        return if (monitor == null || monitor!!.shell == null) "stopped"
        else monitor!!.shell!!.page()
    }

    open fun monitorShellAnimating(): Boolean {
        return monitor != null && monitor!!.shell != null && monitor!!.shell!!.animating()
    }

    open fun monitorWindow(): Window? {
        return if (monitor == null) null
        else if (monitor!!.host != null) monitor!!.host!!.getWindow() else monitor!!.getWindow()
    }

    open fun sessionAwake(): Boolean {
        return sessionWakeLock != null && sessionWakeLock!!.isHeld()
    }

    open fun backgroundProtectionEnabled(): Boolean {
        return (getSystemService(Context.POWER_SERVICE) as PowerManager)
            .isIgnoringBatteryOptimizations(getPackageName())
    }

    open fun rotate(selected: Int, saveDefault: Boolean) {
        cancelWorkspaceRestore()
        if (selected < 0 || selected > 3 || busy || awaitingConfirmation()) return
        val current =
            if (id < 0 && external != null) recommendedMonitorConfiguration()
            else MonitorProfiles.Configuration(baseW, baseH, dpi, rotation)
        configure(
            current.width,
            current.height,
            current.dpi,
            selected,
            if (saveDefault)
                Runnable {
                    defaultRotation = selected
                    prefs!!.edit()!!.putInt("rotation", selected)!!.apply()
                    if (monitorIdentity() != null)
                        monitorProfiles()
                            .remember(
                                monitorIdentity(),
                                MonitorProfiles.Configuration(baseW, baseH, dpi, selected),
                            )
                    notifyUi()
                }
            else null,
        )
    }

    private fun configure(
        bw: Int,
        bh: Int,
        density: Int,
        selected: Int,
        after: Runnable?,
        failed: Runnable? = null,
        navigation: Boolean = monitorNavigationEnabled(),
    ) {
        if (split?.paneChanging() == true) {
            report("Finish changing the app orientation first")
            failed?.run()
            return
        }
        val newW = if (selected % 2 == 0) bw else bh
        val newH = if (selected % 2 == 0) bh else bw
        val newViewport =
            try {
                DesktopViewport(newW, newH, density, navigation)
            } catch (_: IllegalArgumentException) {
                report("Output must leave room for apps above the taskbar")
                failed?.run()
                return
            }
        capabilityEvidence.invalidate()
        cancelAppSelection()
        if (id < 0) {
            baseW = bw
            baseH = bh
            dpi = density
            rotation = selected
            prefs!!.edit().putBoolean("monitorNavigation", navigation).apply()
            if (after != null) after!!.run()
            notifyUi()
            return
        }
        cancelInput()
        busy = true
        val u = cx / width()
        val v = cy / height()
        val oldW = baseW
        val oldH = baseH
        val oldDpi = dpi
        val oldRotation = rotation
        val oldViewport = viewport()
        val token = generation
        val target = bridge
        val splitting = split
        val newPane =
            if (splitting == null)
                SplitLayout.Box(0, 0, newViewport.appWidth, newViewport.appHeight)
            else
                splitting!!.dimensions(
                    0,
                    newViewport.appWidth,
                    newViewport.appHeight,
                    false,
                    density,
                )
        val oldDesktopW = if (oldRotation % 2 == 0) oldW else oldH
        val oldDesktopH = if (oldRotation % 2 == 0) oldH else oldW
        val oldPane =
            if (splitting == null)
                SplitLayout.Box(0, 0, oldViewport.appWidth, oldViewport.appHeight)
            else
                splitting!!.dimensions(0, oldViewport.appWidth, oldViewport.appHeight, true, oldDpi)
        val startResize = Runnable startResize@{
            if (token != generation) return@startResize
            val resizedSurface = monitor!!.outputSurface(newPane!!.width, newPane!!.height)
            worker.execute({
                try {
                    if (splitting != null) splitting!!.fence()
                    target!!.resize(resizedSurface, newPane!!.width, newPane!!.height, density)
                    if (splitting != null)
                        splitting!!.resizeSecond(
                            newViewport.appWidth,
                            newViewport.appHeight,
                            density,
                            false,
                        )
                    main.post({
                        if (token != generation) return@post
                        monitor!!.stagedHeight = 0
                        monitor!!.stagedWidth = monitor!!.stagedHeight
                        monitor!!.stagedAppHeight = 0
                        baseW = bw
                        baseH = bh
                        dpi = density
                        rotation = selected
                        prefs!!.edit().putBoolean("monitorNavigation", navigation).apply()
                        cx = u * newW
                        cy = v * newH
                        monitor!!
                            .texture!!
                            .getSurfaceTexture()!!
                            .setDefaultBufferSize(newPane!!.width, newPane!!.height)
                        if (splitting != null) splitting!!.configured(true)
                        monitor!!.transform()
                        val configuredOwner = syncCapabilityOwner()
                        main.postDelayed(
                            {
                                if (token != generation) return@postDelayed
                                busy = false
                                capabilityConfigurationCompleted(configuredOwner)
                                notifyUi()
                                if (after != null) after!!.run()
                                workspaceStartupResult(null)
                                launchPending()
                                splitting?.reconcileOrientations()
                            },
                            250,
                        )
                    })
                } catch (e: Throwable) {
                    android.util.Log.w("DexDroid", "Display update failed", e)
                    var restored: Boolean
                    try {
                        if (splitting != null) {
                            val laidOut = CountDownLatch(1)
                            val prepared = booleanArrayOf(false)
                            main.post({
                                if (token != generation) {
                                    laidOut.countDown()
                                    return@post
                                }
                                splitting!!.afterSurfaceLayout(
                                    oldViewport.appWidth,
                                    oldViewport.appHeight,
                                    oldDpi,
                                    true,
                                    {
                                        prepared[0] = true
                                        laidOut.countDown()
                                    },
                                    Runnable({ laidOut.countDown() }),
                                )
                            })
                            if (!laidOut.await(3, TimeUnit.SECONDS) || !prepared!![0])
                                throw IllegalStateException("Rollback surfaces unavailable")
                            // Rollback has already staged the old native texture
                            // geometry.
                            val rollbackSurface = Surface(monitor!!.texture!!.getSurfaceTexture())
                            try {
                                target!!.resize(
                                    rollbackSurface,
                                    oldPane!!.width,
                                    oldPane!!.height,
                                    oldDpi,
                                )
                            } finally {
                                rollbackSurface.release()
                            }
                        } else {
                            val replaced = CountDownLatch(1)
                            val prepared = booleanArrayOf(false)
                            main.post({
                                if (token != generation) {
                                    replaced.countDown()
                                    return@post
                                }
                                monitor!!.afterOutputLayout(
                                    oldPane!!.width,
                                    oldPane!!.height,
                                    {
                                        prepared[0] = true
                                        replaced.countDown()
                                    },
                                    Runnable({ replaced.countDown() }),
                                    oldDesktopW,
                                    oldDesktopH,
                                )
                            })
                            if ((!replaced.await(3, TimeUnit.SECONDS) || !prepared!![0]))
                                throw IllegalStateException("Rollback surface unavailable")
                            val rollbackSurface = Surface(monitor!!.texture!!.getSurfaceTexture())
                            try {
                                target!!.resize(
                                    rollbackSurface,
                                    oldPane!!.width,
                                    oldPane!!.height,
                                    oldDpi,
                                )
                            } finally {
                                rollbackSurface.release()
                            }
                        }

                        if (splitting != null)
                            splitting!!.resizeSecond(
                                oldViewport.appWidth,
                                oldViewport.appHeight,
                                oldDpi,
                                true,
                            )
                        restored = true
                    } catch (failedRollback: Throwable) {
                        android.util.Log.w("DexDroid", "Display rollback failed", failedRollback)
                        restored = false
                    }

                    val rollbackRestored = restored
                    main.post({
                        if (token != generation) return@post
                        if (!rollbackRestored || revertingProfile) {
                            stopDesktop()
                            report(
                                "Display update or rollback failed; desktop stopped. Saved monitor association unchanged."
                            )
                            return@post
                        }
                        busy = false
                        monitor!!.stagedHeight = 0
                        monitor!!.stagedWidth = monitor!!.stagedHeight
                        monitor!!.stagedAppHeight = 0
                        if (splitting != null) splitting!!.configured(false)
                        if (
                            (monitor != null && (monitor!!.texture!!.getSurfaceTexture() != null))
                        ) {
                            monitor!!
                                .texture!!
                                .getSurfaceTexture()!!
                                .setDefaultBufferSize(oldPane!!.width, oldPane!!.height)
                            monitor!!.transform()
                        }
                        report(("Resize failed; retained previous settings: " + e!!.message))
                        failed?.run()
                        workspaceStartupResult("Workspace layout could not be applied.")
                        if (pendingProfile != null) {
                            defaultRotation = pendingProfile!![4]
                            pendingProfile = null
                            pendingNamedProfile = null
                            rollbackRequested = false
                            main.removeCallbacks(rollback!!)
                        }
                        notifyUi()
                        launchPending()
                        splitting?.reconcileOrientations()
                    })
                } finally {
                    resizedSurface.release()
                }
            })
        }
        if (splitting != null)
            splitting!!.afterSurfaceLayout(
                newViewport.appWidth,
                newViewport.appHeight,
                density,
                false,
                startResize,
                {
                    if (token == generation) {
                        stopDesktop()
                        report("Split surface layout unavailable. Restart desktop.")
                    }
                },
            )
        else
            monitor!!.afterOutputLayout(
                newPane!!.width,
                newPane!!.height,
                startResize,
                {
                    if (token == generation) {
                        stopDesktop()
                        report("Output layout unavailable. Restart desktop.")
                    }
                },
                newW,
                newH,
            )
    }

    private fun launchPending() {
        if (pendingLaunch != null && id >= 0 && !busy && !awaitingConfirmation()) {
            val request = pendingLaunch!!
            pendingLaunch = null
            request.deliver {
                launch(
                    it.component,
                    it.rotation,
                    it.completed,
                    it.allowed,
                    it.discarded,
                    it.started,
                )
            }
        }
    }

    @JvmOverloads
    open fun launch(
        component: ComponentName?,
        oneTime: Int?,
        completed: ((String?) -> Unit)? = null,
        allowed: (() -> Boolean)? = null,
        discarded: (() -> Unit)? = null,
        started: (() -> Unit)? = null,
    ) {
        cancelWorkspaceRestore()
        if (debuggingGuard()) {
            discarded?.invoke()
            return
        }
        if (split != null) {
            started?.invoke()
            split!!.launch(component, oneTime, split!!.selected(), completed, allowed, discarded)
            return
        }
        if (id < 0 || busy || awaitingConfirmation()) {
            pendingLaunch?.discard()
            pendingLaunch =
                PendingLaunch(component!!, oneTime, completed, allowed, discarded, started)
            log("App launch queued: " + component!!.flattenToShortString())
            ensureDesktop()
            return
        }
        started?.invoke()
        val packageName = component!!.getPackageName()
        val operation = Any()
        singleLaunches.add(operation)
        val launchGeneration = generation
        val launchDisplay = id
        val launchBridge = bridge
        val scope = LaunchScope(launchGeneration, launchDisplay, launchBridge)
        val selected = oneTime ?: singleLaunchAngle(packageName)
        notifyUi()
        fun dispatch(configurationError: String? = null) {
            worker.execute {
                var result: String? = null
                var error = configurationError
                try {
                    if (
                        error == null &&
                            scope.current(generation, id, bridge, split != null) &&
                            allowed?.invoke() != false
                    ) {
                        result = launchBridge!!.launch(launchDisplay, component.flattenToString())
                    }
                } catch (failure: Throwable) {
                    error = "App launch failed. Check the app and try again."
                    log("App launch failed: " + failure.message)
                }
                // Always reconcile after ordered work, even on failure/discard or mode change.
                val observed =
                    try {
                        launchBridge?.workspaceTask(launchDisplay)
                    } catch (_: Throwable) {
                        null
                    }
                main.post {
                    if (!singleLaunches.remove(operation)) return@post
                    if (
                        launchGeneration == generation &&
                            launchDisplay == id &&
                            launchBridge === bridge
                    ) {
                        if (observed != null) applyWorkspaceTask(observed)
                        else workspaceOccupancyKnown = false
                        if (
                            scope.current(generation, id, bridge, split != null) &&
                                allowed?.invoke() != false
                        ) {
                            if (error != null) status = error
                            else if (result != null)
                                status =
                                    "Opened $packageName • ${width()} × ${height()} • $dpi UI DPI\n${result.trim()}"
                            if (error != null || result != null) completed?.invoke(error)
                            else discarded?.invoke()
                        } else discarded?.invoke()
                    } else discarded?.invoke()
                    notifyUi()
                }
            }
        }
        if (selected != rotation)
            configure(
                baseW,
                baseH,
                dpi,
                selected,
                Runnable { dispatch() },
                Runnable { dispatch("App rotation could not be applied.") },
            )
        else dispatch()
    }

    open fun rememberApp(remember: Boolean) {
        if (activePackage!!.isEmpty()) {
            report("Launch an app first")
            return
        }
        val edit = prefs!!.edit()
        if (remember && split != null) {
            val orientation = currentAppOrientation(activePackage!!) ?: return
            edit!!
                .putInt("appOrientation." + activePackage!!, orientation.code)
                .remove("app." + activePackage!!)
        } else if (remember)
            edit!!
                .putInt("app." + activePackage!!, rotation)
                .remove("appOrientation." + activePackage!!)
        else edit!!.remove("app." + activePackage!!).remove("appOrientation." + activePackage!!)
        edit!!.apply()
        report(
            if (remember) "Orientation saved for " + activePackage!!
            else "App now uses the session orientation"
        )
    }

    open fun awaitingConfirmation(): Boolean {
        return pendingProfile != null
    }

    open fun preview(bw: Int, bh: Int, density: Int) {
        cancelWorkspaceRestore()
        if (busy || id < 0 || pendingProfile != null) {
            report("Start desktop and finish any pending change first")
            return
        }
        try {
            beginPreview(MonitorProfiles.Configuration(bw, bh, density, rotation), null)
        } catch (invalid: IllegalArgumentException) {
            report(invalid!!.message)
        }
    }

    private fun beginPreview(
        configuration: MonitorProfiles.Configuration,
        named: MonitorProfiles.Profile?,
    ) {
        if (split?.paneChanging() == true) {
            report("Finish the current display change first")
            return
        }
        pendingProfile = intArrayOf(baseW, baseH, dpi, rotation, defaultRotation)
        profileKey = monitorKey()
        pendingMonitorIdentity = monitorIdentity()
        pendingMonitorDisplay = external!!.getDisplayId()
        pendingNamedProfile = named
        rollbackRequested = false
        configure(
            configuration.width,
            configuration.height,
            configuration.dpi,
            configuration.rotation,
            {
                if (pendingProfile == null) return@configure
                if (rollbackRequested) {
                    confirm(false)
                    return@configure
                }
                report(
                    ((if (named == null) "Keep this display setup?"
                    else "Keep profile " + named!!.name + "?") +
                        " Automatically reverts in 15 seconds."),
                    "Display preview awaiting confirmation",
                )
                main.postDelayed(rollback!!, 15000)
                notifyUi()
            },
        )
    }

    open fun confirm(keep: Boolean) {
        var keep = keep
        if (pendingProfile == null) return
        if (busy) {
            if (!keep) {
                rollbackRequested = true
                main.removeCallbacks(rollback!!)
            }
            return
        }
        if (
            (keep &&
                ((external == null ||
                    external!!.getDisplayId() != pendingMonitorDisplay ||
                    monitorIdentity() != pendingMonitorIdentity)))
        )
            keep = false
        main.removeCallbacks(rollback!!)
        val previous = pendingProfile
        val named = pendingNamedProfile
        if (keep && named != null && monitorProfiles().find(named!!.id) == null) keep = false
        pendingProfile = null
        pendingNamedProfile = null
        rollbackRequested = false
        if (keep) {
            if (named != null) {
                monitorProfiles().bind(pendingMonitorIdentity, named!!.id)
                monitorProfiles().importLegacy(pendingMonitorIdentity, profileKey, null)
                defaultRotation = named!!.configuration!!.rotation
            } else {
                monitorProfiles()
                    .remember(
                        pendingMonitorIdentity,
                        MonitorProfiles.Configuration(baseW, baseH, dpi, defaultRotation),
                    )
                monitorProfiles().importLegacy(pendingMonitorIdentity, profileKey, null)
            }
            prefs!!
                .edit()!!
                .putInt(profileKey!! + ".w", baseW)!!
                .putInt(profileKey!! + ".h", baseH)!!
                .putInt(profileKey!! + ".dpi", dpi)!!
                .apply()
            report(
                if (named == null) "Monitor display settings saved"
                else "Monitor profile applied: " + named!!.name!!,
                if (named == null) "Monitor display settings saved"
                else "Named monitor profile applied",
            )
            launchPending()
            split?.reconcileOrientations()
        } else {
            defaultRotation = previous!![4]
            revertingProfile = true
            configure(
                previous!![0],
                previous!![1],
                previous!![2],
                previous!![3],
                {
                    revertingProfile = false
                    report("Previous desktop settings restored")
                },
            )
        }
        notifyUi()
    }

    open fun resetMonitor() {
        if (external == null || !profileEditable(false)) return
        val key = monitorKey()
        monitorProfiles().forget(monitorIdentity())
        monitorProfiles().importLegacy(monitorIdentity(), key, null)
        prefs!!.edit()!!.remove(key + ".w")!!.remove(key + ".h")!!.remove(key + ".dpi")!!.apply()
        report("Monitor association forgotten. Named profiles and current display unchanged.")
        notifyUi()
    }

    private class Cleanup {
        @Volatile @JvmField var succeeded: Boolean = true
    }

    internal fun cancelWorkspaceRestore() {
        if (!workspaceMutation && ::workspaceShortcut.isInitialized && workspaceShortcut.busy)
            workspaceShortcut.cancel()
    }

    internal fun cancelWorkspaceStartup() {
        workspaceStartup = null
        workspaceStartupDone = null
        releaseRetainedWorkspace()
    }

    private fun releaseRetainedWorkspace() {
        if (workspaceRetainedGeneration != generation || id >= 0 || monitor != null) return
        workspaceRetainedGeneration = null
        monitorDimming = 0
        levels.invalidate()
        sessionAudio.end()
        if (sessionWakeLock?.isHeld == true) sessionWakeLock!!.release()
        stopForeground(true)
        stopSelf()
    }

    private fun workspaceChange(action: () -> Unit) {
        val previous = workspaceMutation
        workspaceMutation = true
        try {
            action()
        } finally {
            workspaceMutation = previous
        }
    }

    internal fun workspaceReady(): Boolean =
        bridge != null &&
            external != null &&
            !busy &&
            split?.paneChanging() != true &&
            !workspaceCleanupInFlight &&
            singleLaunches.isEmpty() &&
            pendingLaunch == null &&
            !awaitingConfirmation() &&
            !debuggingOffPending()

    internal fun workspaceSnapshot(): WorkspaceSnapshot? {
        if (
            id < 0 ||
                monitor == null ||
                busy ||
                singleLaunches.isNotEmpty() ||
                pendingLaunch != null ||
                awaitingConfirmation() ||
                debuggingOffPending()
        )
            return null
        if (::workspaceShortcut.isInitialized && workspaceShortcut.active) return null
        split?.let {
            return it.workspaceSnapshot(rotation)
        }
        if (!desktopApp || activeComponent == null) return null
        return WorkspaceSnapshot(
            false,
            false,
            false,
            .5f,
            0,
            -1,
            rotation,
            WorkspaceSnapshot.App(
                activeComponent!!.flattenToString(),
                activeComponent!!.packageName,
            ),
            null,
        )
    }

    private fun applyWorkspaceTask(observed: Bundle) {
        val occupied = observed.getBoolean("occupied")
        val component = observed.getString("component", "")
        val error = observed.getString("error", "")
        if (split != null) {
            split!!.occupancy(0, occupied, component, error)
            return
        }
        workspaceOccupancyKnown = error.isEmpty()
        if (error.isNotEmpty()) return
        val becameEmpty = desktopApp && !occupied
        val incoming = if (occupied) ComponentName.unflattenFromString(component) else null
        if (desktopApp != occupied || incoming?.packageName.orEmpty() != activePackage.orEmpty())
            singleScrollOwner++
        desktopApp = occupied
        activeComponent = incoming
        activePackage = activeComponent?.packageName.orEmpty()
        if (!occupied) protectedContent = false
        if (becameEmpty) {
            cancelInput()
            hideMonitorPointer()
            report("No app on monitor. Choose Apps.")
        }
    }

    internal fun workspaceCaptureGuard(): () -> Boolean {
        val ownerGeneration = generation
        val ownerDisplay = id
        val ownerBridge = bridge
        val ownerSplit = split
        return {
            ownerGeneration == generation &&
                ownerDisplay == id &&
                ownerBridge === bridge &&
                ownerSplit === split
        }
    }

    /** Main captures ownership; the existing serial worker queries both native owners off main. */
    internal fun confirmWorkspaceCapture(
        capture: WorkspaceSnapshot,
        done: (WorkspaceSnapshot?) -> Unit,
    ) {
        val ownerGeneration = generation
        val ownerDisplay = id
        val primary = bridge
        val splitting = split
        val second = splitting?.bridge(1)
        val secondDisplay = splitting?.displayId(1) ?: -1
        worker.execute {
            val confirmed =
                try {
                    fun app(
                        target: IDeskService?,
                        display: Int,
                        expected: WorkspaceSnapshot.App?,
                    ): WorkspaceSnapshot.App? {
                        val observed = target!!.workspaceTask(display)
                        check(
                            observed.containsKey("occupied") &&
                                observed.containsKey("component") &&
                                observed.containsKey("error")
                        )
                        check(observed.getString("error", "").isEmpty())
                        if (!observed.getBoolean("occupied")) return null
                        val component =
                            ComponentName.unflattenFromString(observed.getString("component", ""))
                        check(component != null)
                        val sameApp =
                            expected?.component?.substringBefore('/') == component.packageName
                        check(
                            expected?.orientation == null ||
                                expected.orientation == AppOrientation.FOLLOW ||
                                sameApp
                        )
                        return WorkspaceSnapshot.App(
                            component.flattenToString(),
                            component.packageName,
                            if (sameApp) expected!!.orientation else AppOrientation.FOLLOW,
                        )
                    }
                    capture.copy(
                        first = app(primary, ownerDisplay, capture.first),
                        second =
                            if (capture.split) app(second, secondDisplay, capture.second) else null,
                    )
                } catch (_: Throwable) {
                    null
                }
            main.post {
                if (
                    ownerGeneration != generation ||
                        ownerDisplay != id ||
                        primary !== bridge ||
                        splitting !== split ||
                        capture != workspaceSnapshot()
                )
                    done(null)
                else done(confirmed)
            }
        }
    }

    internal fun replaceWorkspace(done: (String?) -> Unit) {
        val target = bridge
        val output = external?.displayId
        if (!workspaceReady() || target == null) {
            done("Monitor or connection changed. Retry when ready.")
            return
        }
        pendingLaunch?.discard()
        pendingLaunch = null
        val allowed = workspaceShortcut.activationGuard()
        workspaceCleanupInFlight = true
        val cleanup = stopDesktopWithResult(true)
        val token = generation
        workspaceRetainedGeneration = token
        // detach() queues secondary cleanup first; primary cleanup above follows it on this worker.
        worker.execute {
            main.post {
                workspaceCleanupInFlight = false
                try {
                    if (token != generation || target !== bridge || output != external?.displayId)
                        return@post
                    if (!allowed()) {
                        if (!cleanup.succeeded && workspaceShortcut.active)
                            workspaceShortcut.cancel(
                                "Workspace restoration stopped. Previous workspace cleanup is unconfirmed. Stop and reopen DexDroid before retrying."
                            )
                        if (!workspaceShortcut.active) releaseRetainedWorkspace()
                        return@post
                    }
                    if (!cleanup.succeeded) {
                        releaseRetainedWorkspace()
                        done(
                            "Previous workspace cleanup is unconfirmed. Stop and reopen DexDroid before retrying."
                        )
                    } else done(null)
                } finally {
                    // A fresh activation may have waited behind this canceled operation's cleanup.
                    notifyUi()
                }
            }
        }
    }

    internal fun startWorkspace(snapshot: WorkspaceSnapshot, done: (String?) -> Unit) {
        workspaceStartup = snapshot
        workspaceStartupDone = done
        autoStartRequested = true
        workspaceChange { startDesktop() }
    }

    private fun workspaceStartupResult(error: String?) {
        val done = workspaceStartupDone ?: return
        if (
            error == null &&
                (id < 0 ||
                    busy ||
                    (workspaceStartup?.split == true && split?.readyForWorkspace() != true))
        )
            return
        workspaceStartupDone = null
        workspaceStartup = null
        done(error)
    }

    internal fun launchWorkspaceApp(
        app: WorkspaceSnapshot.App,
        pane: Int,
        done: (String?) -> Unit,
    ) {
        val component = ComponentName.unflattenFromString(app.component)
        if (!workspaceReady() || id < 0 || component == null) {
            done("Workspace changed before app launch.")
            return
        }
        workspaceChange {
            val allowed = workspaceShortcut.activationGuard()
            if (split != null)
                split!!.launch(
                    component,
                    app.orientation.code,
                    pane,
                    done,
                    allowed,
                    restoring = true,
                )
            else launch(component, rotation, done, allowed)
        }
    }

    internal fun reconfigureWorkspace(done: (String?) -> Unit) {
        configure(
            baseW,
            baseH,
            dpi,
            rotation,
            Runnable { done(null) },
            Runnable { done("Workspace layout failed; previous geometry retained.") },
        )
    }

    internal fun finishWorkspace(snapshot: WorkspaceSnapshot, done: (String?) -> Unit) {
        if (snapshot.split) {
            val target = split
            if (target == null || !target.readyForWorkspace()) {
                done("Split workspace changed before final layout.")
                return
            }
            workspaceChange { target.restoreLayout(snapshot.layout(), done) }
        } else done(null)
    }

    open fun stopDesktop() {
        stopDesktopWithResult()
    }

    private fun stopDesktopWithResult(retainForWorkspace: Boolean = false): Cleanup {
        phoneScreenPreparing = null
        phoneScreen.restore()
        nativeImeHostFocus.release()
        monitor?.host?.invalidateMenuFocus()
        nativeIme.configure(emptyList(), nativeMonitorKeyboardEnabled(), true)
        capabilityEvidence.invalidate()
        capabilityInput.set(null)
        if (!retainForWorkspace && ::workspaceShortcut.isInitialized && workspaceShortcut.busy)
            workspaceShortcut.cancel(
                "Workspace restoration stopped before completion. Check the phone status before retrying."
            )
        retireLaunchFeedback()
        val cleanup = Cleanup()
        val retiredDisplay = id
        levels.invalidate()
        if (!retainForWorkspace) {
            monitorDimming = 0
            sessionAudio.end()
        }
        val hadSplit = split != null
        cancelAppSelection()
        cancelMonitorStartupDeadline()
        desktopApp = false
        workspaceOccupancyKnown = false
        singleLaunches.clear()
        if (retainForWorkspace) {
            activeComponent = null
            activePackage = ""
        }
        protectedContent = false
        cancelInput()
        if (split != null)
            split!!.detach(false, { success -> if (!success!!) cleanup.succeeded = false })
        generation++
        val stoppedGeneration = generation
        id = -1
        busy = false
        main.removeCallbacks(rollback!!)
        if (pendingProfile != null) {
            baseW = pendingProfile!![0]
            baseH = pendingProfile!![1]
            dpi = pendingProfile!![2]
            rotation = pendingProfile!![3]
            defaultRotation = pendingProfile!![4]
        }
        pendingProfile = null
        pendingNamedProfile = null
        rollbackRequested = false
        revertingProfile = false
        val old = monitor
        if (old != null) {
            monitor = null
            if (old!!.shell != null) old!!.shell!!.destroy()
            old!!.discardPendingTouch()
            if (old!!.cancelOutputLayout != null) old!!.cancelOutputLayout!!.run()
            old!!.dismiss()
            if (old!!.host != null) old!!.host!!.finish()
        }
        report("Desktop stopped")
        val target = bridge
        if (target != null || old != null || hadSplit)
            worker.execute({
                try {
                    if (retainForWorkspace && target != null) {
                        try {
                            if (retiredDisplay >= 0) target.closeApps(retiredDisplay)
                        } catch (closeWarning: Exception) {
                            // App removal may still be finishing. stop() performs the final
                            // retired-display/task confirmation and must still succeed.
                            log(
                                "Primary app closure pending; releasing display: " +
                                    closeWarning.message
                            )
                        }
                    }
                    if (target != null) target!!.stop()
                } catch (error: Throwable) {
                    cleanup.succeeded = false
                    log("Desktop cleanup failed: " + error!!.message)
                } finally {
                    if (old != null && old!!.retainedSurface != null)
                        old!!.retainedSurface!!.release()
                    if (!cleanup.succeeded)
                        main.post({
                            if ((generation != stoppedGeneration || autoStartRequested)) return@post
                            status =
                                "Desktop stopped. Cleanup unconfirmed. Reopen DexDroid on the phone."
                            notifyUi()
                        })
                }
            })
        if (!retainForWorkspace && sessionWakeLock != null && sessionWakeLock!!.isHeld())
            sessionWakeLock!!.release()
        if (!retainForWorkspace && !debuggingOffPending()) {
            stopForeground(true)
            stopSelf()
        }
        return cleanup
    }

    public override fun onDisplayAdded(added: Int) {
        detect()
        if (external != null && external!!.getDisplayId() == added) {
            log("Monitor connected: " + external!!.getName()!!)
            if (autoStartRequested) ensureDesktop()
        }
    }

    public override fun onDisplayRemoved(removed: Int) {
        if (split != null && split!!.ownsDisplay(removed)) {
            stopDesktop()
            report("Split display removed. Reopen DexDroid.")
        }
        if (external != null && external!!.getDisplayId() == removed) {
            stopDesktop()
            report("Monitor disconnected. Waiting for reconnection.")
        }
        detect()
    }

    public override fun onDisplayChanged(changed: Int) {
        if (external != null && external!!.getDisplayId() == changed) {
            val previousIdentity = monitorIdentity()
            detect()
            if (monitor != null && previousIdentity != monitorIdentity()) {
                stopDesktop()
                if (autoStartRequested) startDesktop()
                return
            }
        }
        if (monitor != null && monitor!!.getDisplay()!!.getDisplayId() == changed)
            monitor!!.transform()
    }

    public override fun onDestroy() {
        phoneScreen.close()
        capabilitiesClosed = true
        capabilityReader.close()
        capabilityEvidence.invalidate()
        capabilityInput.set(null)
        clearLaunchExpiry()
        launchFeedback.clear()
        if (::workspaceShortcut.isInitialized) workspaceShortcut.close()
        debuggingOff?.let {
            it.ended = true
            it.timeout?.let { timeout -> main.removeCallbacks(timeout) }
        }
        debuggingOff = null
        autoStartRequested = false
        appCatalog!!.close()
        stopDesktop()
        levels.invalidate()
        sessionAudio.close()
        nativeIme.close()
        displays!!.unregisterDisplayListener(this)
        Shizuku.removeRequestPermissionResultListener(permission!!)
        Shizuku.removeBinderDeadListener(death!!)
        Shizuku.removeBinderReceivedListener(received!!)
        if (bound)
            try {
                Shizuku.unbindUserService(args!!, connection, true)
            } catch (ignored: Throwable) {}

        worker.shutdown()
        receiptWorker.shutdown()
        super.onDestroy()
    }

    open fun attachMonitor(host: MonitorActivity?, token: Int): Boolean {
        if (
            (monitor == null ||
                token != generation ||
                monitor!!.token != host!!.getIntent()!!.getStringExtra("monitorToken") ||
                external == null ||
                host!!.getDisplay()!!.getDisplayId() != external!!.getDisplayId() ||
                (monitor!!.host != null && monitor!!.host != host))
        )
            return false
        monitor!!.host = host
        cancelMonitorStartupDeadline()
        host!!
            .getWindow()!!
            .addFlags(
                (WindowManager.LayoutParams.FLAG_FULLSCREEN or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            )
        host!!.immersive()
        val content = monitor!!.content()
        host!!.setContentView(content)
        return true
    }

    open fun detachMonitor(host: MonitorActivity?) {
        if (monitor != null && monitor!!.host == host) stopDesktop()
    }

    open fun ownsMonitorHost(host: MonitorActivity?): Boolean {
        return monitor != null && monitor!!.host == host
    }

    open fun monitorHostTouch(host: MonitorActivity?, event: MotionEvent?): Boolean {
        return ownsMonitorHost(host) && monitor!!.handleTouch(event)
    }

    private open inner class Monitor(display: Display?) :
        Presentation(this@SessionService, display, R.style.DexDroidTheme),
        TextureView.SurfaceTextureListener {
        @JvmField val token: String? = UUID.randomUUID().toString()
        @JvmField val initialOutput: DisplayMetrics = DisplayMetrics()
        @JvmField val outputRotation: Int
        @JvmField var host: MonitorActivity? = null
        @JvmField var texture: TextureView? = null
        @JvmField var retainedSurface: SurfaceTexture? = null
        @JvmField var stagedWidth: Int = 0
        @JvmField var stagedHeight: Int = 0
        @JvmField var stagedAppHeight: Int = 0
        @JvmField var cancelOutputLayout: Runnable? = null
        @JvmField var cursor: View? = null
        @JvmField var frame: FrameLayout? = null
        @JvmField var desktopLayer: FrameLayout? = null
        @JvmField var shell: MonitorShell? = null

        private val pendingTouch: ArrayDeque<MotionEvent?> = ArrayDeque<MotionEvent?>()
        var waitingForFocus: Boolean = false
        private val focusTimeout: Runnable? = Runnable { releasePendingTouch(false) }
        private val focusSettled: Runnable? = Runnable { releasePendingTouch(true) }

        init {
            display!!.getRealMetrics(initialOutput)
            outputRotation = display!!.getRotation()
        }

        public override fun cancel() {
            // Android 11 Presentation compares resource/app-inset metrics and can
            // cancel after a phone-only rotation with forced monitor density.
            // Our pixel layout handles unchanged output; explicit Stop uses dismiss().
            if (
                (Build.VERSION.SDK_INT == 30 &&
                    monitor === this &&
                    frame != null &&
                    getDisplay()!!.isValid())
            ) {
                val current = DisplayMetrics()
                getDisplay()!!.getRealMetrics(current)
                if (
                    (current.widthPixels == initialOutput.widthPixels &&
                        current.heightPixels == initialOutput.heightPixels &&
                        current.densityDpi == initialOutput.densityDpi &&
                        getDisplay()!!.getRotation() == outputRotation)
                ) {
                    log(
                        "Monitor retained: unchanged physical output after configuration notification"
                    )
                    transform()
                    return
                }
            }
            super.cancel()
        }

        public override fun onBackPressed() {
            this@SessionService.key(KeyEvent.KEYCODE_BACK)
        }

        public override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (event.getKeyCode() == KeyEvent.KEYCODE_BACK) {
                if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled())
                    this@SessionService.key(KeyEvent.KEYCODE_BACK)
                return true
            }
            return hardwareKey(event) || super.dispatchKeyEvent(event)
        }

        public override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
            return ((frame != null &&
                hardwarePointer(
                    event,
                    frame!!.getWidth().toFloat(),
                    frame!!.getHeight().toFloat(),
                )) || super.dispatchGenericMotionEvent(event))
        }

        protected override fun onCreate(state: Bundle?) {
            super.onCreate(state)
            getWindow()!!.addFlags(
                (WindowManager.LayoutParams.FLAG_FULLSCREEN or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            )
            getWindow()!!.getDecorView().setSystemUiVisibility(5894)
            setContentView(content()!!)
        }

        open fun content(): FrameLayout? {
            if (frame != null) return frame
            frame = FrameLayout(getContext())
            frame!!.setClipChildren(false)
            frame!!.setBackgroundColor(Color.BLACK)
            frame!!.foreground =
                android.graphics.drawable.ColorDrawable(Color.BLACK).apply {
                    alpha = MediaLevel.alpha(monitorDimming)
                }
            texture = TextureView(getContext())
            texture!!.setSurfaceTextureListener(this)
            desktopLayer = FrameLayout(getContext())
            desktopLayer!!.setBackgroundColor(Color.BLACK)
            desktopLayer!!.addView(texture, FrameLayout.LayoutParams(-1, -1))
            frame!!.addView(desktopLayer, FrameLayout.LayoutParams(-1, -1))
            shell = MonitorShell(this@SessionService, getContext())
            frame!!.addView(shell!!.root, FrameLayout.LayoutParams(width(), height()))
            frame!!.addOnLayoutChangeListener({ v, l, t, r, b, ol, ot, or, ob ->
                transform()
                val window = if (host != null) host!!.getWindow() else getWindow()
                val edge =
                    Math.round((24 * getContext().getResources()!!.getDisplayMetrics()!!.density))
                window!!.setSystemGestureExclusionRects(
                    java.util.Arrays.asList<Rect?>(
                        Rect(0, 0, edge, v!!.getHeight()),
                        Rect(Math.max(0, v!!.getWidth() - edge), 0, v!!.getWidth(), v!!.getHeight()),
                    )
                )
            })
            cursor =
                object : View(getContext()) {
                    private val glyph = PointerGlyph()

                    protected override fun onDraw(canvas: Canvas) {
                        if (!pointerVisible) return
                        val point =
                            Geometry.map(
                                cx / width(),
                                cy / height(),
                                this@SessionService.rotation,
                                getWidth().toFloat(),
                                getHeight().toFloat(),
                                width(),
                                height(),
                            )
                        glyph.draw(
                            canvas,
                            point[0],
                            point[1],
                            pointerSize.height(minOf(getWidth(), getHeight())),
                            this@SessionService.rotation,
                        )
                    }
                }
            cursor!!.tag = "monitor-cursor"
            frame!!.addView(cursor, FrameLayout.LayoutParams(-1, -1))
            return frame
        }

        fun discardPendingTouch() {
            waitingForFocus = false
            main.removeCallbacks(focusTimeout!!)
            main.removeCallbacks(focusSettled!!)
            while (!pendingTouch.isEmpty()) pendingTouch.removeFirst()!!.recycle()
        }

        private fun holdTouch(event: MotionEvent) {
            val last = pendingTouch.peekLast()
            if (
                (event.getActionMasked() == MotionEvent.ACTION_MOVE &&
                    last != null &&
                    last!!.getActionMasked() == MotionEvent.ACTION_MOVE)
            )
                pendingTouch.removeLast()!!.recycle()
            if (pendingTouch.size >= 16) {
                discardPendingTouch()
                monitorBlocked = true
                log("Monitor touch canceled: host focus buffer full")
                return
            }
            pendingTouch.addLast(MotionEvent.obtain(event)!!)
        }

        public override fun onWindowFocusChanged(focused: Boolean) {
            super.onWindowFocusChanged(focused)
            if (focused) {
                if (split != null && waitingForFocus) main.postDelayed(focusSettled!!, 16)
                else releasePendingTouch(true)
            }
        }

        private fun releasePendingTouch(focused: Boolean) {
            if (!waitingForFocus) return
            waitingForFocus = false
            main.removeCallbacks(focusTimeout!!)
            main.removeCallbacks(focusSettled!!)
            if (monitor !== this || texture == null || busy || id < 0) {
                discardPendingTouch()
                monitorBlocked = true
                return
            }
            val first = pendingTouch.peekFirst()
            val delay =
                if (first == null) 0 else SystemClock.uptimeMillis() - first!!.getEventTime()
            log(
                ("Legacy monitor contact relay: " +
                    (if (focused) "host focus" else "settled fallback") +
                    " after " +
                    delay +
                    " ms")
            )
            // Shared cancellation during DOWN initialization must not recycle the
            // rest of this already-released batch. All dispatch stays on main.
            val released = ArrayDeque<MotionEvent?>(pendingTouch)
            pendingTouch.clear()
            while (!released.isEmpty()) {
                val event = released.removeFirst()
                try {
                    monitorTouch(event, frame!!.getWidth().toFloat(), frame!!.getHeight().toFloat())
                } finally {
                    event!!.recycle()
                }
            }
        }

        open fun handleTouch(event: MotionEvent?): Boolean {
            if (texture != null) {
                if (
                    shell!!.physical(
                        event!!,
                        frame!!.getWidth().toFloat(),
                        frame!!.getHeight().toFloat(),
                    )
                ) {
                    discardPendingTouch()
                    return true
                }
                if (
                    (Build.VERSION.SDK_INT == 30 &&
                        ((event!!.isFromSource(InputDevice.SOURCE_TOUCHSCREEN) ||
                            ((split != null && event!!.isFromSource(InputDevice.SOURCE_MOUSE))))))
                ) {
                    if (
                        (event!!.getActionMasked() == MotionEvent.ACTION_DOWN &&
                            (split != null || !getWindow()!!.getDecorView().hasWindowFocus()))
                    ) {
                        discardPendingTouch()
                        cancelPhoneInput()
                        waitingForFocus = true
                        if (split != null && getWindow()!!.getDecorView().hasWindowFocus())
                            main.postDelayed(focusSettled!!, 16)
                        else main.postDelayed(focusTimeout!!, 100)
                    }
                    if (waitingForFocus) {
                        holdTouch(event!!)
                        return true
                    }
                }
                if (
                    monitorTouch(event, frame!!.getWidth().toFloat(), frame!!.getHeight().toFloat())
                )
                    return true
            }
            return false
        }

        public override fun dispatchTouchEvent(event: MotionEvent): Boolean {
            return handleTouch(event) || super.dispatchTouchEvent(event)
        }

        open fun transform() {
            if (texture == null) return
            val w = frame!!.getWidth()
            val h = frame!!.getHeight()
            if (w == 0 || h == 0) return
            val dw = if (stagedWidth > 0) stagedWidth else width()
            val dh = if (stagedHeight > 0) stagedHeight else height()
            val contentHeight = if (stagedAppHeight > 0) stagedAppHeight else appHeight()
            val lp = desktopLayer!!.getLayoutParams() as FrameLayout.LayoutParams?
            if (lp!!.width != dw || lp!!.height != dh)
                desktopLayer!!.setLayoutParams(FrameLayout.LayoutParams(dw, dh))
            val scale =
                Math.min(
                    w.toFloat() / (if (rotation % 2 == 0) dw else dh),
                    h.toFloat() / (if (rotation % 2 == 0) dh else dw),
                )
            desktopLayer!!.setPivotX(dw / 2f)
            desktopLayer!!.setPivotY(dh / 2f)
            desktopLayer!!.setScaleX(scale)
            desktopLayer!!.setScaleY(scale)
            desktopLayer!!.setRotation(rotation * 90f)
            desktopLayer!!.setX((w - dw) / 2f)
            desktopLayer!!.setY((h - dh) / 2f)
            texture!!.setTransform(Matrix())
            if (split != null) split!!.layoutViews()
            else {
                val size = texture!!.getLayoutParams() as FrameLayout.LayoutParams?
                if (
                    (size!!.width != dw ||
                        size!!.height != contentHeight ||
                        size!!.leftMargin != 0 ||
                        size!!.topMargin != 0)
                )
                    texture!!.setLayoutParams(FrameLayout.LayoutParams(dw, contentHeight))
            }
            shell!!.layout(w, h)
            cursor!!.invalidate()
        }

        open fun afterOutputLayout(
            width: Int,
            height: Int,
            ready: Runnable?,
            failed: Runnable?,
            outputWidth: Int = width,
            outputHeight: Int = height,
        ) {
            if (cancelOutputLayout != null) cancelOutputLayout!!.run()
            stagedWidth = outputWidth
            stagedHeight = outputHeight
            stagedAppHeight = height
            transform()
            val observer = frame!!.getViewTreeObserver()
            val done = booleanArrayOf(false)
            val timeout = arrayOf<Runnable?>(null)
            val listener = arrayOf<ViewTreeObserver.OnPreDrawListener?>(null)
            val cancel = Runnable cancel@{
                if (done!![0]) return@cancel
                done[0] = true
                if (timeout!![0] != null) main.removeCallbacks(timeout!![0]!!)
                if (observer!!.isAlive()) observer!!.removeOnPreDrawListener(listener!![0])
                cancelOutputLayout = null
            }
            cancelOutputLayout = cancel
            timeout[0] = Runnable {
                cancel!!.run()
                if (monitor === this) failed!!.run()
            }
            listener[0] =
                ViewTreeObserver.OnPreDrawListener preDraw@{
                    if (monitor !== this) {
                        cancel!!.run()
                        return@preDraw true
                    }
                    if (texture!!.getWidth() != width || texture!!.getHeight() != height)
                        return@preDraw true
                    cancel!!.run()
                    try {
                        ready!!.run()
                    } catch (error: RuntimeException) {
                        failed!!.run()
                    }

                    true
                }
            observer!!.addOnPreDrawListener(listener!![0])
            main.postDelayed(timeout!![0]!!, 2000)
            frame!!.requestLayout()
            frame!!.invalidate()
        }

        open fun outputSurface(width: Int, height: Int): Surface {
            texture!!.getSurfaceTexture()!!.setDefaultBufferSize(width, height)
            return Surface(texture!!.getSurfaceTexture())
        }

        public override fun onSurfaceTextureAvailable(surface: SurfaceTexture, w: Int, h: Int) {
            retainedSurface = surface
            if (monitor !== this) {
                surface.release()
                return
            }
            surface.setDefaultBufferSize(appWidth(), appHeight())
            transform()
            val target = Surface(surface)
            val token = generation
            val service = bridge
            val nativeFocus = nativeKeyboardFocusMode
            worker.execute({
                try {
                    val created =
                        service!!.create(
                            target,
                            appWidth(),
                            appHeight(),
                            dpi,
                            nativeFocus,
                            sessionOwner,
                            object : IDesktopListener.Stub() {
                                public override fun onProtectionState(display: Int, state: Int) {
                                    main.post({
                                        if ((token != generation || id != display)) return@post
                                        if (split != null) {
                                            split!!.protection(0, state)
                                            return@post
                                        }
                                        if ((state == ProtectedWindows.State.UNKNOWN.ordinal)) {
                                            log("Protected-window detection unavailable")
                                            return@post
                                        }
                                        val detected =
                                            (desktopApp &&
                                                (state == ProtectedWindows.State.PROTECTED.ordinal))
                                        if (protectedContent == detected) return@post
                                        protectedContent = detected
                                        log(
                                            if (detected) "Protected desktop window detected"
                                            else "Protected desktop notice cleared"
                                        )
                                        notifyUi()
                                    })
                                }

                                public override fun onTaskState(
                                    display: Int,
                                    occupied: Boolean,
                                    component: String?,
                                    error: String?,
                                ) {
                                    main.post({
                                        if ((token != generation || id != display)) return@post
                                        if (split != null) {
                                            split!!.occupancy(0, occupied, component, error)
                                            return@post
                                        }
                                        workspaceOccupancyKnown = error.isNullOrEmpty()
                                        if (!error!!.isEmpty()) {
                                            log(("Desktop task state unavailable: " + error!!))
                                            return@post
                                        }
                                        val top = ComponentName.unflattenFromString(component!!)
                                        val appChanged = (top != null && top != activeComponent)
                                        if ((desktopApp == occupied && !appChanged)) return@post
                                        if (
                                            desktopApp != occupied ||
                                                (top != null && top.packageName != activePackage)
                                        )
                                            singleScrollOwner++
                                        if (appChanged) {
                                            activeComponent = top
                                            activePackage = top!!.getPackageName()
                                        }
                                        desktopApp = occupied
                                        if (!occupied) {
                                            protectedContent = false
                                            cancelInput()
                                            hideMonitorPointer()
                                            activePackage = ""
                                            activeComponent = null
                                            report("No app on monitor. Choose Apps.")
                                        }
                                        notifyUi()
                                    })
                                }
                            },
                        )
                    main.post({
                        if (token != generation) return@post
                        id = created
                        workspaceOccupancyKnown = true
                        syncNativeKeyboard()
                        if (service != null) sessionAudio.begin(service)
                        busy = false
                        report(
                            ("Desktop ready • " +
                                width() +
                                " × " +
                                height() +
                                " • " +
                                dpi +
                                " UI DPI. Choose Apps.")
                        )
                        if (savedSplitLayout().enabled) workspaceChange { enableSplit() }
                        else {
                            workspaceStartupResult(null)
                            launchPending()
                        }
                    })
                } catch (e: Throwable) {
                    main.post({
                        if (token == generation) {
                            stopDesktop()
                            report("Desktop creation failed: " + e!!.message)
                        }
                    })
                } finally {
                    target.release()
                }
            })
        }

        public override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, w: Int, h: Int) {
            transform()
        }

        public override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
            if (monitor === this) {
                stopDesktop()
            }
            // stopDesktop releases this texture after the shell display is detached.
            return false
        }

        public override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {}
    }
}
