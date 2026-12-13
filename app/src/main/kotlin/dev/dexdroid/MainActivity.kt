package dev.dexdroid

import android.app.*
import android.content.*
import android.content.pm.*
import android.graphics.*
import android.os.*
import android.view.*
import android.widget.*
import java.util.*
import java.util.function.*

open class MainActivity : Activity() {
    private var session: SessionService? = null
    private var style: ControllerStyle? = null
    private var statusCard: ControllerStyle.StatusCard? = null
    private var status: TextView? = null
    private var monitorStatus: TextView? = null
    private var settingsStatus: TextView? = null
    private val menuNavigation: MenuNavigation<MenuEntry?> = MenuNavigation<MenuEntry?>()
    private var switchingMenu: Boolean = false
    private var restoringMenu: Boolean = false
    private var settingsSearch: SettingsSearchPanel? = null
    private var phoneScreenButton: PhoneScreenButton? = null
    private var phoneScreenGuard: Dialog? = null
    private var touchpadGuide: Dialog? = null
    private var controllerResumed = false

    private var menuCleanup: Runnable? = null
    private var settingsDialog: Dialog? = null
    private var updatingMenu: Boolean = false
    private val uiListener: SessionService.Listener? = SessionService.Listener({ this.refresh() })
    private val menuUpdaters: MutableList<Runnable?> = ArrayList<Runnable?>()
    private var confirmation: LinearLayout? = null
    private var pad: Pad? = null
    private val orientations: Array<String?>? =
        arrayOf<String?>("Landscape 0°", "Portrait 90°", "Landscape 180°", "Portrait 270°")
    private val connection: ServiceConnection =
        object : ServiceConnection {
            public override fun onServiceConnected(n: ComponentName?, b: IBinder?) {
                session = (b as SessionService.LocalBinder).get()
                session!!.listener = uiListener
                if (controllerResumed) session!!.phoneControllerResumed(this@MainActivity)
                if (getIntent()?.getBooleanExtra("debuggingOffResult", false) == true)
                    rootMenu(
                        Runnable {
                            options()
                            debuggingOff()
                        }
                    )
                else session!!.ensureDesktop()
                refresh()
            }

            public override fun onServiceDisconnected(n: ComponentName?) {
                session = null
                refresh()
            }
        }

    private class MenuEntry(@JvmField val page: String?, @JvmField val render: Runnable?) {
        @JvmField var scroll: Int = 0
        @JvmField var query: String? = null
        var listState: Parcelable? = null
        @JvmField var selectionValid: BooleanSupplier? = BooleanSupplier { false }
    }

    public override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        style = ControllerStyle(this)
        getWindow()!!.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val root = LinearLayout(this)
        root.setOrientation(LinearLayout.VERTICAL)
        root.setPadding(dp(14f), dp(6f), dp(14f), dp(12f))
        style!!.paint(root) { setBackgroundColor(style!!.appearance.fill(8)) }
        val header = row(root)
        header.setGravity(Gravity.CENTER_VERTICAL)
        val title = label("DexDroid", 23)
        header.addView(title, LinearLayout.LayoutParams(0, dp(54f), 1f))
        title.setGravity(Gravity.CENTER_VERTICAL)
        title.setSingleLine(true)
        title.ellipsize = android.text.TextUtils.TruncateAt.END
        phoneScreenButton = PhoneScreenButton(style!!, { session }, "phone")
        header.addView(phoneScreenButton!!.view, LinearLayout.LayoutParams(dp(48f), dp(48f)))
        header.addView(
            iconAction(
                R.drawable.ic_settings,
                "Settings",
                { rootMenu(Runnable({ this.options() })) },
            ),
            LinearLayout.LayoutParams(dp(48f), dp(48f)),
        )
        statusCard =
            ControllerStyle.StatusCard(
                this,
                { session },
                { rootMenu(Runnable({ this.protectedHelp() })) },
                "phone",
                Runnable({ this.stopOrStart() }),
                { rootMenu(Runnable({ this.shizukuSetup() })) },
            )
        val panelLayout = LinearLayout.LayoutParams(-1, -2)
        panelLayout.setMargins(0, dp(4f), 0, dp(10f))
        root.addView(statusCard, panelLayout)
        monitorStatus = statusCard!!.monitor
        status = statusCard!!.operation
        settingsStatus = statusCard!!.appSettings
        confirmation = statusCard!!.confirmation
        val top = row(root)
        top.setTag("phone-row-1")
        iconButton(top, R.drawable.ic_apps, "Apps", Runnable({ this.openApps() }))
        iconButton(
            top,
            R.drawable.ic_rotation,
            "Rotate",
            { rootMenu(Runnable({ this.rotation() })) },
        )
        iconButton(
                top,
                R.drawable.ic_layout,
                "Layout",
                { rootMenu(Runnable({ this.layoutSettings() })) },
            )
            .setTag("phone-layout")
        iconButton(top, R.drawable.ic_levels, "Levels", { rootMenu(Runnable { audioOutput() }) })
            .apply {
                tag = "phone-audio"
                contentDescription = "Levels, Display & Audio"
                tooltipText = "Display & Audio"
            }
        val input = FrameLayout(this)
        val inputLayout = LinearLayout.LayoutParams(-1, 0, 1f)
        inputLayout.topMargin = dp(12f)
        root.addView(input, inputLayout)
        pad = Pad()
        pad!!.setTag("touchpad")
        input.addView(pad, FrameLayout.LayoutParams(-1, -1))
        val padActions = FrameLayout(this)
        padActions.setTag("touchpad-actions")
        padActions.setClickable(true)
        val padHeading = LinearLayout(this)
        padHeading.setTag("touchpad-heading")
        padHeading.setGravity(Gravity.CENTER_VERTICAL)
        val padTitle = label("Touchpad", 11)
        padTitle.setTag("touchpad-title")
        style!!.muted(padTitle, 125)
        padTitle.setGravity(Gravity.CENTER)
        padHeading.addView(padTitle, LinearLayout.LayoutParams(-2, -1))
        val scroll =
            iconAction(
                R.drawable.ic_scroll,
                "Scroll settings",
                { rootMenu(Runnable({ this.scrollConfiguration() })) },
            )
        scroll.setTag("phone-scroll")
        padActions.addView(scroll, FrameLayout.LayoutParams(dp(48f), dp(48f), Gravity.START))
        val back =
            iconAction(
                R.drawable.ic_back,
                "Back on monitor",
                {
                    if (session != null) {
                        pad!!.cancel()
                        session!!.log("Back button pressed")
                        session!!.key(KeyEvent.KEYCODE_BACK)
                    }
                },
            )
        back.setTag("phone-back")
        padActions.addView(back, FrameLayout.LayoutParams(dp(48f), dp(48f), Gravity.END))
        val hint =
            iconAction(R.drawable.ic_info, "Touchpad help", Runnable({ this.touchpadHelp() }))
        hint.setTag("touchpad-help")
        padHeading.addView(hint, LinearLayout.LayoutParams(dp(48f), dp(48f)))
        padActions.addView(padHeading, FrameLayout.LayoutParams(-2, dp(48f), Gravity.CENTER))
        val padActionsLayout = FrameLayout.LayoutParams(-1, dp(48f), Gravity.TOP)
        padActionsLayout.setMargins(dp(2f), dp(2f), dp(2f), 0)
        input.addView(padActions, padActionsLayout)
        input.setMinimumHeight(dp(240f))
        val screen =
            object : ScrollView(this) {
                private var padContact: Boolean = false

                public override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
                    if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                        val location = IntArray(2)
                        pad!!.getLocationOnScreen(location)
                        val area =
                            Rect(
                                location[0],
                                location[1],
                                location[0] + pad!!.getWidth(),
                                location[1] + pad!!.getHeight(),
                            )
                        padContact = area.contains(event.getRawX().toInt(), event.getRawY().toInt())
                    }
                    if (padContact) {
                        if (
                            (event.getActionMasked() == MotionEvent.ACTION_UP ||
                                event.getActionMasked() == MotionEvent.ACTION_CANCEL)
                        )
                            padContact = false
                        return false
                    }
                    return super.onInterceptTouchEvent(event)
                }
            }
        screen.setTag("phone-controller-scroll")
        screen.setFillViewport(true)
        screen.addView(root, FrameLayout.LayoutParams(-1, -2))
        style!!.paint(screen) {
            setBackgroundColor(style!!.appearance.fill(8))
            updateBarAppearance(window)
        }
        ScreenInsets.apply(getWindow()!!, screen)
        setContentView(screen)
        screen.post { updateBarAppearance(window) }
        bindService(Intent(this, SessionService::class.java), connection, Context.BIND_AUTO_CREATE)
        if (
            (android.os.Build.VERSION.SDK_INT >= 33 &&
                (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED))
        ) {
            val preferences = getSharedPreferences("desktop", Context.MODE_PRIVATE)
            if (!preferences!!.getBoolean("notificationPermissionAsked", false)) {
                preferences!!.edit()!!.putBoolean("notificationPermissionAsked", true)!!.apply()
                requestPermissions(
                    arrayOf<String?>(android.Manifest.permission.POST_NOTIFICATIONS),
                    92,
                )
            }
        }
    }

    private fun dp(value: Float): Int {
        return Math.round(value * getResources()!!.getDisplayMetrics()!!.density)
    }

    private fun label(text: String?, size: Int): TextView {
        return style!!.label(text, size)
    }

    private fun surface(
        shade: Int,
        radius: Int,
        border: Int,
    ): android.graphics.drawable.GradientDrawable {
        return style!!.surface(shade, radius, border)
    }

    private fun ripple(
        background: android.graphics.drawable.Drawable?
    ): android.graphics.drawable.Drawable {
        return style!!.ripple(background)
    }

    private fun row(root: LinearLayout): LinearLayout {
        val row = LinearLayout(this)
        root.addView(row, LinearLayout.LayoutParams(-1, -2))
        return row
    }

    private fun iconAction(icon: Int, name: String?, action: Runnable?): ImageButton {
        return style!!.iconAction(icon, name, action)
    }

    private fun button(row: LinearLayout?, text: String?, action: Runnable?): Button {
        return style!!.button(row!!, text, action)
    }

    private fun iconButton(
        row: LinearLayout?,
        icon: Int,
        name: String?,
        action: Runnable?,
    ): Button {
        return style!!.iconButton(row, icon, name, action)
    }

    private fun refresh() {
        val theme = style!!
        theme.refreshAppearance(findViewById(android.R.id.content))
        settingsDialog?.window?.decorView?.let(theme::refreshAppearance)
        touchpadGuide?.window?.decorView?.let(theme::refreshAppearance)
        phoneScreenButton?.refresh()
        if (session?.phoneScreenStatus()?.possibleOff != true) dismissPhoneScreenGuard()
        statusCard!!.refresh()
        if (session == null) {
            refreshMenu()
            return
        }
        refreshMenu()
        pad!!.invalidate()
    }

    @Suppress("DEPRECATION") // Android 11–14 still use these colors behind the bar icons.
    private fun updateBarAppearance(target: Window) {
        val decor = target.peekDecorView() ?: return
        val palette = style!!.appearance
        target.statusBarColor = palette.fill(8)
        target.navigationBarColor = palette.fill(8)
        val mask =
            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        val icons = if (palette == ControllerAppearance.LIGHT) mask else 0
        decor.windowInsetsController?.setSystemBarsAppearance(icons, mask)
    }

    protected override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (session != null) {
            if (intent?.getBooleanExtra("debuggingOffResult", false) == true)
                rootMenu(
                    Runnable {
                        options()
                        debuggingOff()
                    }
                )
            else session!!.ensureDesktop()
        }
    }

    protected override fun onResume() {
        super.onResume()
        controllerResumed = true
        if (session != null) {
            session!!.phoneControllerResumed(this)
            session!!.listener = uiListener
            session!!.refreshShizukuState()
            // A failed startup retains the request. Stop clears it, so restoring
            // controller focus after Stop must not immediately restart the desktop.
            if (session!!.desktopRequested()) session!!.ensureDesktop()
        }
        if (status != null) refresh()
    }

    protected override fun onDestroy() {
        session?.phoneControllerPaused(this)
        dismissPhoneScreenGuard()
        if (settingsDialog != null) settingsDialog!!.dismiss()
        if (session != null) {
            pad!!.cancel()
            if (session!!.listener === uiListener) session!!.listener = null
        }
        unbindService(connection)
        super.onDestroy()
    }

    protected override fun onPause() {
        controllerResumed = false
        session?.phoneControllerPaused(this)
        if (pad != null) pad!!.cancel()
        super.onPause()
    }

    internal fun preparePhoneScreenOff(ready: (Boolean) -> Unit) {
        if (!controllerResumed || isFinishing || isDestroyed) {
            ready(false)
            return
        }
        pad?.cancel()
        if (phoneScreenGuard?.isShowing == true) {
            ready(phoneScreenGuardReady())
            return
        }
        val guard =
            object : Dialog(this) {
                override fun dispatchTouchEvent(event: MotionEvent): Boolean = true
            }
        guard.requestWindowFeature(Window.FEATURE_NO_TITLE)
        guard.setCancelable(false)
        val message =
            TextView(this).apply {
                setText(R.string.phone_screen_guard)
                textSize = 18f
            }
        message.gravity = Gravity.CENTER
        message.setBackgroundColor(Color.BLACK)
        message.setTextColor(Color.WHITE)
        message.contentDescription =
            "Phone input blocked. Use Turn phone screen on in monitor Controls."
        guard.setContentView(message)
        guard.setOnKeyListener { _, code, event ->
            code == KeyEvent.KEYCODE_BACK || session?.hardwareKey(event) == true
        }
        guard.setOnDismissListener {
            if (phoneScreenGuard === guard) {
                phoneScreenGuard = null
                session?.restorePhoneScreen()
            }
        }
        try {
            phoneScreenGuard = guard
            guard.show()
            guard.window?.setBackgroundDrawable(
                android.graphics.drawable.ColorDrawable(Color.BLACK)
            )
            guard.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            guard.window?.addFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM)
            guard.window?.clearFlags(
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
            )
            guard.window?.setLayout(-1, -1)
            guard.window
                ?.decorView
                ?.addOnAttachStateChangeListener(
                    object : View.OnAttachStateChangeListener {
                        override fun onViewAttachedToWindow(view: View) {}

                        override fun onViewDetachedFromWindow(view: View) {
                            if (phoneScreenGuard === guard) session?.restorePhoneScreen()
                        }
                    }
                )
            guard.window?.decorView?.postOnAnimation {
                guard.window?.decorView?.postOnAnimation {
                    ready(phoneScreenGuard === guard && phoneScreenGuardReady())
                }
            }
        } catch (_: Exception) {
            dismissPhoneScreenGuard()
            ready(false)
        }
    }

    internal fun phoneScreenGuardReady(): Boolean {
        val guard = phoneScreenGuard ?: return false
        val window = guard.window ?: return false
        val decor = window.decorView
        if (
            !controllerResumed ||
                isFinishing ||
                isDestroyed ||
                !guard.isShowing ||
                !decor.isAttachedToWindow ||
                !decor.isShown ||
                !decor.isLaidOut ||
                window.attributes.flags and
                    (WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL) != 0
        )
            return false
        val usable = Rect()
        getWindow().decorView.getWindowVisibleDisplayFrame(usable)
        val origin = IntArray(2)
        decor.getLocationOnScreen(origin)
        return Rect(origin[0], origin[1], origin[0] + decor.width, origin[1] + decor.height)
            .contains(usable)
    }

    private fun dismissPhoneScreenGuard() {
        val old = phoneScreenGuard
        phoneScreenGuard = null
        old?.dismiss()
    }

    private fun stopOrStart() {
        if (session == null) return
        pad!!.cancel()
        if (!session!!.desktopRequested() && session!!.id < 0 && !session!!.busy) {
            session!!.retryDesktop()
            return
        }
        session!!.pauseDesktop()
    }

    private fun touchpadHelp() {
        if (pad != null) pad!!.cancel()
        val dialog = AlertDialog.Builder(this).create()
        touchpadGuide = dialog
        dialog.setOnDismissListener { if (touchpadGuide === dialog) touchpadGuide = null }
        val panel = LinearLayout(this)
        style!!.menuPanel(panel)
        panel.tag = "touchpad-guide"
        val header = row(panel).apply { gravity = Gravity.CENTER_VERTICAL }
        val title = label("Touchpad gestures", 22)
        style!!.menuHeading(title)
        header.addView(title, LinearLayout.LayoutParams(0, dp(54f), 1f))
        val close =
            style!!.menuIconAction(
                R.drawable.ic_close,
                "Close touchpad guide",
                Runnable { dialog.dismiss() },
            )
        close.tag = "touchpad-guide-close"
        header.addView(close, LinearLayout.LayoutParams(dp(48f), dp(48f)))
        val scroll = ScrollView(this).apply { tag = "touchpad-guide-scroll" }
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(GuideDiagram(style!!, GuideDiagram.Kind.TOUCHPAD))
        style!!.readingHeading(body, "While using the pad", R.drawable.ic_info)
        style!!.instructionList(
            body,
            listOf(
                "Scroll: mode and speed for the active app.",
                "Pointer hides after 5 seconds. Move or tap to show it. Your first tap still works.",
                "Gesture not responding? Settings → Diagnostic log.",
            ),
        )
        scroll.addView(body)
        panel.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        dialog.setView(panel, 0, 0, 0, 0)
        dialog.setCanceledOnTouchOutside(true)
        dialog.show()
        dialog.window!!.setBackgroundDrawable(
            android.graphics.drawable.ColorDrawable(Color.TRANSPARENT)
        )
    }

    private fun beginMenu(
        title: String?,
        page: String?,
        scrollable: Boolean,
        render: Runnable?,
    ): LinearLayout {
        val previous = menuNavigation.current()
        if (previous != null && settingsDialog != null && !restoringMenu) {
            val decor = settingsDialog!!.getWindow()!!.getDecorView()
            val scroll = decor.findViewWithTag<ScrollView?>("phone-menu-scroll")
            if (scroll != null) previous!!.scroll = scroll!!.getScrollY()
            val query =
                decor.findViewWithTag<EditText?>("phone-app-search")
                    ?: decor.findViewWithTag<EditText?>("phone-settings-search")
                    ?: decor.findViewWithTag<EditText?>("phone-app-profile-search")
            if (query != null) previous!!.query = query!!.getText()!!.toString()
            previous.listState =
                (decor.findViewWithTag<ListView>("phone-app-list")
                        ?: decor.findViewWithTag<ListView>("phone-app-profile-list"))
                    ?.onSaveInstanceState()
        }
        val entry = MenuEntry(page, render)
        settingsSearch?.close()
        settingsSearch = null
        if (restoringMenu) menuNavigation.replace(entry) else menuNavigation.open(entry)
        if (session != null && session!!.split != null) session!!.split!!.cancelKeys()
        if (menuCleanup != null) {
            menuCleanup!!.run()
            menuCleanup = null
        }
        switchingMenu = true
        if (settingsDialog != null) settingsDialog!!.dismiss()
        switchingMenu = false
        menuUpdaters.clear()
        val dialog = Dialog(this)
        settingsDialog = dialog
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val root = LinearLayout(this)
        style!!.menuPanel(root)
        root.setTag("phone-menu-" + page!!)
        val header = row(root)
        header.setGravity(Gravity.CENTER_VERTICAL)
        if (
            menuNavigation.hasParent({ e ->
                ((e!!.page != "apps" && e!!.page != "app-rotation") ||
                    (page == "app-rotation" && e!!.page == "apps"))
            })
        ) {
            val up =
                style!!.menuIconAction(R.drawable.ic_back, "Back", Runnable({ this.menuBack() }))
            up.setTag("phone-menu-up")
            header.addView(up, LinearLayout.LayoutParams(dp(48f), dp(48f)))
        }
        val heading = label(title, 22)
        heading.setTag("phone-menu-title")
        style!!.menuHeading(heading)
        header.addView(heading, LinearLayout.LayoutParams(0, dp(54f), 1f))
        val close =
            style!!.menuIconAction(
                R.drawable.ic_close,
                "Close menus",
                Runnable({ this.closeMenus() }),
            )
        close.setTag("phone-menu-close")
        header.addView(close, LinearLayout.LayoutParams(dp(48f), dp(48f)))
        if (page != "profiles") {
            val keep = row(root)
            keep.setTag("phone-menu-confirmation")
            button(keep, "Keep", { session!!.confirm(true) }).setTag("phone-menu-keep")
            button(keep, "Revert", { session!!.confirm(false) }).setTag("phone-menu-revert")
            val update = Runnable {
                keep.setVisibility(
                    if (session != null && session!!.awaitingConfirmation()) View.VISIBLE
                    else View.GONE
                )
            }
            update!!.run()
            menuUpdaters.add(update)
        }
        val content = LinearLayout(this)
        content.setOrientation(LinearLayout.VERTICAL)
        content.setTag("phone-menu-content")
        if (scrollable) {
            val scroll = ScrollView(this)
            scroll.setTag("phone-menu-scroll")
            scroll.setFillViewport(true)
            scroll.addView(content)
            root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        } else root.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
        root.setFocusableInTouchMode(true)
        dialog.setContentView(root)
        root.requestFocus()
        dialog.setOnDismissListener({ d ->
            if (settingsDialog === dialog) {
                settingsSearch?.close()
                settingsSearch = null
                if (menuCleanup != null) {
                    menuCleanup!!.run()
                    menuCleanup = null
                }
                menuUpdaters.clear()
                settingsDialog = null
                if (!switchingMenu) menuNavigation.clear()
            }
        })
        val backPending = booleanArrayOf(false)
        dialog.setOnKeyListener({ d, key, event ->
            if (key != KeyEvent.KEYCODE_BACK) return@setOnKeyListener false
            if (
                (settingsDialog !== dialog || !dialog.isShowing() || isFinishing() || isDestroyed())
            )
                return@setOnKeyListener true
            if (
                (event!!.getAction() == KeyEvent.ACTION_UP &&
                    !event!!.isCanceled() &&
                    !backPending!![0])
            ) {
                val decor = dialog.getWindow()!!.getDecorView()
                val insets = decor.getRootWindowInsets()
                val hideIme = insets != null && insets!!.isVisible(WindowInsets.Type.ime())
                backPending[0] = true
                // Leave the old window's key dispatch before replacing its dialog.
                decor.post({
                    backPending[0] = false
                    if (
                        (settingsDialog !== dialog ||
                            !dialog.isShowing() ||
                            isFinishing() ||
                            isDestroyed())
                    )
                        return@post
                    if (hideIme) {
                        (getSystemService(Context.INPUT_METHOD_SERVICE)
                                as android.view.inputmethod.InputMethodManager)
                            .hideSoftInputFromWindow(decor.getWindowToken(), 0)
                    } else menuBack()
                })
            }
            true
        })
        val window = dialog.getWindow()
        window!!.setBackgroundDrawableResource(android.R.color.transparent)
        window!!.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        window!!.setDimAmount(.65f)
        window!!.setSoftInputMode(
            (WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
        )
        dialog.show()
        window!!.setLayout(-1, -1)
        style!!.paint(root) {
            // The dialog dims the exposed system-bar area on edge-to-edge displays.
            window.setDimAmount(if (style!!.appearance == ControllerAppearance.LIGHT) .2f else .65f)
            updateBarAppearance(window)
        }
        ScreenInsets.apply(window!!, root)
        return content
    }

    private fun rootMenu(render: Runnable) {
        menuNavigation.clear()
        render.run()
    }

    private fun canReturn(entry: MenuEntry): Boolean {
        if (entry.page != "apps" && entry.page != "app-rotation") return true
        val current = menuNavigation.current()
        return (current != null &&
            current!!.page == "app-rotation" &&
            current!!.selectionValid!!.getAsBoolean() &&
            entry.page == "apps")
    }

    private fun closeMenus() {
        menuNavigation.clear()
        if (settingsDialog != null) settingsDialog!!.dismiss()
    }

    private fun menuBack() {
        val target = menuNavigation.back(Predicate<MenuEntry?>({ this.canReturn(it) }))
        if (target == null) {
            closeMenus()
            return
        }
        restoringMenu = true
        try {
            target!!.render!!.run()
        } finally {
            restoringMenu = false
        }
        if (settingsDialog == null) return
        val decor = settingsDialog!!.getWindow()!!.getDecorView()
        val query =
            decor.findViewWithTag<EditText>("phone-app-search")
                ?: decor.findViewWithTag<EditText>("phone-settings-search")
                ?: decor.findViewWithTag<EditText>("phone-app-profile-search")
        if (query != null && target!!.query != null) query!!.setText(target!!.query)
        val list =
            decor.findViewWithTag<ListView>("phone-app-list")
                ?: decor.findViewWithTag<ListView>("phone-app-profile-list")
        target.listState?.let { list?.onRestoreInstanceState(it) }
        val scroll = decor.findViewWithTag<ScrollView?>("phone-menu-scroll")
        if (scroll != null) style!!.restoreScroll(scroll!!, target!!.scroll)
    }

    private fun appSettings() {
        if (session == null) return
        pad!!.cancel()
        val body = beginMenu("App settings", "app-settings", true, Runnable({ this.appSettings() }))
        settingAction(
            body,
            "Choose an app",
            { "Edit settings for any installed app" },
            { appProfilePicker() },
            icon = R.drawable.ic_apps,
            tag = "phone-app-profile-picker",
        )
        val current = session!!
        val pkg = current.activePackage.orEmpty()
        if (pkg.isEmpty()) {
            body.addView(style!!.readingLabel("Choose an installed app to edit its settings.", 12))
            refreshMenu()
            return
        }
        style!!.readingHeading(body, "Active on monitor · ${activeAppName()}")
        settingAction(
            body,
            "Phone scrolling",
            { ScrollOptions.summary(current.appProfile(pkg)) },
            Runnable { if (current.activePackage == pkg) scrollConfiguration() },
            icon = R.drawable.ic_scroll,
        )
        settingAction(
            body,
            "Save current app setup",
            { "Save rotation and current app preferences" },
            Runnable { if (current.activePackage == pkg) current.saveAppSettings() },
            icon = R.drawable.ic_save,
            opensPage = false,
        )
        settingAction(
            body,
            "Reset current app settings",
            { "Restore the app’s defaults" },
            Runnable { if (current.activePackage == pkg) current.resetAppSettings() },
            icon = R.drawable.ic_reset,
            opensPage = false,
        )
        refreshMenu()
    }

    private fun appProfilePicker() {
        val current = session ?: return
        val catalog = current.appCatalog ?: return
        val body = beginMenu("Choose an app", "app-profile-picker", false, { appProfilePicker() })
        val window = settingsDialog!!.window!!
        window.clearFlags(
            WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        )
        window.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN
        )
        val picker =
            AppProfilePicker(catalog, style!!, body, EditText(this), "phone") {
                appProfile(AppProfileEditor(current, it, "phone"))
            }
        menuCleanup = Runnable(picker::close)
        body.requestFocus()
    }

    private fun appProfile(editor: AppProfileEditor) {
        val body = beginMenu(editor.name, "app-profile", true, { appProfile(editor) })
        val panel = body.parent.parent as LinearLayout
        editor.summary(
            style!!,
            body,
            panel,
            { appProfileChoice(editor, true) },
            { appProfileChoice(editor, false) },
            ::menuBack,
        )
    }

    private fun appProfileChoice(editor: AppProfileEditor, orientation: Boolean) {
        val title = if (orientation) "Launch orientation" else "Phone scrolling"
        val page = if (orientation) "app-profile-orientation" else "app-profile-scroll"
        val body = beginMenu(title, page, true, { appProfileChoice(editor, orientation) })
        if (orientation) editor.orientations(style!!, body, ::menuBack)
        else editor.scrolling(style!!, body)
    }

    open fun controllerMenu(): Dialog? {
        return settingsDialog
    }

    private fun layoutSettings() {
        if (session == null) return
        pad!!.cancel()
        val content = beginMenu("Layout", "layout", true, Runnable({ this.layoutSettings() }))
        val panel = LayoutPanel(session, this, content, IntConsumer({ this.apps(it) }))
        menuUpdaters.add(Runnable({ panel.refresh() }))
    }

    private fun audioOutput() {
        val current = session ?: return
        pad!!.cancel()
        val content = beginMenu("Display & Audio", "audio", true, Runnable { audioOutput() })
        val menuOwner = settingsDialog
        val panel =
            AudioPanel(current, style!!, content, "phone") {
                if (settingsDialog === menuOwner) menuBack()
            }
        menuUpdaters.add(Runnable { panel.refresh() })
    }

    public override fun dispatchKeyEvent(event: KeyEvent?): Boolean {
        if (
            (session != null &&
                (settingsDialog == null || !settingsDialog!!.isShowing()) &&
                session!!.hardwareKey(event))
        )
            return true
        return super.dispatchKeyEvent(event)
    }

    private fun rotation() {
        if (session == null) return
        pad!!.cancel()
        val content = beginMenu("Rotate", "rotation", true, { rotation() })
        section(content, "MONITOR ORIENTATION")
        monitorAngleChoices(
            content,
            style!!,
            orientations!!,
            "phone-rotation",
            session!!.rotation,
        ) { angle ->
            if (!updatingMenu) {
                session!!.rotate(angle, true)
                menuBack()
            }
        }
        if (session!!.split == null) return
        section(content, "APP ORIENTATION")
        val apps = session!!.paneApps()
        if (apps.isEmpty()) content.addView(label("No apps open", 14))
        for (app in apps) {
            settingAction(
                content,
                app.label,
                { app.workspace.state().orientation(app.pane).paneLabel() },
                { if (app.current()) paneOrientation(app) },
                tag = "phone-pane-rotate-" + app.pane,
            )
        }
        refreshMenu()
    }

    private fun paneOrientation(app: PaneApp) {
        val body = beginMenu(app.label, "pane-orientation", true, { paneOrientation(app) })
        orientationChoices(
            body,
            style!!,
            "phone-pane-orientation",
            "Follow pane",
            app.workspace.state().orientation(app.pane),
        ) {
            if (app.current() && app.workspace.rotateApp(app.pane, app.component, it)) menuBack()
            else session?.report("The app or pane changed. Reopen Rotate.")
        }
    }

    private fun scrollConfiguration(
        target: SessionService.ScrollEditorTarget? = session?.scrollEditorTarget()
    ) {
        val current = session ?: return
        pad!!.cancel()
        val body = beginMenu("Scrolling", "scroll", true, { scrollConfiguration(target) })
        val editor = AppScrollPanel(current, style!!, body, "phone", target, activeAppName())
        menuUpdaters.add(editor::refresh)
    }

    private fun activeAppName(): String? {
        if (session == null || session!!.activePackage!!.isEmpty()) return "No app selected"
        try {
            return getPackageManager()!!
                .getApplicationLabel(
                    getPackageManager()!!.getApplicationInfo(session!!.activePackage!!, 0)
                )
                .toString()
        } catch (e: PackageManager.NameNotFoundException) {
            return session!!.activePackage
        }
    }

    private fun refreshSettings() {
        statusCard!!.refresh()
    }

    private fun section(root: LinearLayout, name: String?) {
        val t = label(name, 10)
        style!!.muted(t, 145)
        t.setLetterSpacing(.14f)
        t.setPadding(dp(4f), dp(14f), 0, dp(6f))
        root.addView(t)
    }

    private fun menuRow(root: LinearLayout?): LinearLayout {
        return style!!.settingRow(root!!)
    }

    private fun menuText(line: LinearLayout, title: String?): TextView {
        val text = LinearLayout(this)
        text.setOrientation(LinearLayout.VERTICAL)
        line.addView(text, LinearLayout.LayoutParams(0, -2, 1f))
        text.addView(label(title, 14))
        val value = label("", 12)
        style!!.muted(value)
        value.setPadding(0, dp(4f), 0, 0)
        text.addView(value)
        return value
    }

    private fun settingAction(
        root: LinearLayout?,
        title: String?,
        current: Supplier<String?>?,
        action: Runnable?,
        icon: Int = 0,
        tag: String? = null,
        opensPage: Boolean = true,
    ) {
        val line = menuRow(root)
        line.tag = tag
        if (icon != 0) style!!.settingIcon(line, icon)
        val value = menuText(line, title)
        if (opensPage) style!!.settingChevron(line)
        menuUpdaters.add({ value.setText(current!!.get()) })
        line.setOnClickListener({ v -> action!!.run() })
    }

    private fun settingToggle(
        root: LinearLayout?,
        title: String?,
        enabled: BooleanSupplier?,
        current: Supplier<String?>?,
        change: Consumer<Boolean?>?,
        icon: Int = 0,
    ) {
        val line = menuRow(root)
        if (icon != 0) style!!.settingIcon(line, icon)
        val value = menuText(line, title)
        val toggle = Switch(this)
        toggle.setContentDescription(title)
        style!!.styleSwitch(toggle)
        line.addView(toggle, LinearLayout.LayoutParams(dp(52f), dp(42f)))
        menuUpdaters.add({
            value.setText(current!!.get())
            toggle.setChecked(enabled!!.getAsBoolean())
        })
        toggle.setOnCheckedChangeListener({ b, on -> if (!updatingMenu) change!!.accept(on) })
        line.setOnClickListener({ v -> toggle.toggle() })
    }

    private fun refreshMenu() {
        if (session == null) return
        updatingMenu = true
        try {
            for (update in menuUpdaters) update!!.run()
        } finally {
            updatingMenu = false
        }
    }

    private fun pointerSize() {
        val owner = session ?: return
        val content = beginMenu("Pointer size", "pointer-size", true, { pointerSize() })
        val panel = PointerSizePanel(owner, style!!, content, "phone")
        menuUpdaters.add(panel::refresh)
    }

    private fun pointerSpeed() {
        if (session == null) return
        val content =
            beginMenu("Pointer speed", "pointer-speed", true, Runnable({ this.pointerSpeed() }))
        section(content, "SPEED")
        val value = session!!.prefs!!.getFloat("speed", 1.6f)
        val choices = RadioGroup(this)
        content.addView(choices)
        for (i in 0..2) style!!.choice(
            choices,
            arrayOf<String?>("Slow", "Normal", "Fast")[i],
            "phone-pointer-" + i,
            301 + i,
        )
        choices.check(if (value < 1.3f) 301 else if (value < 2) 302 else 303)
        choices.setOnCheckedChangeListener({ g, id ->
            if (updatingMenu) return@setOnCheckedChangeListener
            session!!
                .prefs!!
                .edit()!!
                .putFloat("speed", floatArrayOf(1f, 1.6f, 2.5f)[id - 301])!!
                .apply()
            session!!.report("Pointer speed changed")
            menuBack()
        })
        menuUpdaters.add({
            val current = session!!.prefs!!.getFloat("speed", 1.6f)
            choices.check(if (current < 1.3f) 301 else if (current < 2) 302 else 303)
        })
    }

    private fun options() {
        if (session == null) return
        pad!!.cancel()
        val list = beginMenu("Settings", "settings", true, Runnable({ this.options() }))
        val scroll = list.parent as ScrollView
        val root = scroll.parent as LinearLayout
        val fixed = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(fixed, root.indexOfChild(scroll), LinearLayout.LayoutParams(-1, -2))
        val editor = EditText(this)
        editor.setOnClickListener {
            editor.post {
                if (editor.isAttachedToWindow && editor.hasFocus())
                    editor.windowInsetsController?.show(WindowInsets.Type.ime())
            }
        }
        val search =
            SettingsSearchPanel(style!!, editor, fixed, scroll, "phone") { query ->
                menuNavigation.current()?.query = query
            }
        settingsSearch = search
        settingAction(
            list,
            "Display & Audio",
            { session!!.audioState().route },
            Runnable { audioOutput() },
            icon = R.drawable.ic_levels,
        )
        search.bind("audio", list.getChildAt(list.childCount - 1))
        settingAction(
            list,
            "App settings",
            Supplier<String?>({ this.activeAppName() }),
            Runnable({ this.appSettings() }),
            icon = R.drawable.ic_apps,
        )
        search.bind("app", list.getChildAt(list.childCount - 1))
        settingAction(
            list,
            "Workspace shortcut",
            {
                if (session!!.workspaceShortcut.saved == null) "No workspace saved"
                else "Saved apps, layout and rotation"
            },
            { workspaceShortcut() },
            icon = R.drawable.ic_save,
        )
        search.bind("workspace", list.getChildAt(list.childCount - 1))
        if (session!!.needsRecovery()) {
            section(list, "CONNECTION")
            search.section(list.getChildAt(list.childCount - 1))
            settingAction(
                list,
                "Retry connection",
                { if (session!!.needsRecovery()) "Shizuku unavailable" else "Connected" },
                { session!!.retryDesktop() },
                icon = R.drawable.ic_setup,
            )
            search.bind("retry", list.getChildAt(list.childCount - 1))
        }
        settingAction(
            list,
            "Shizuku setup",
            { session!!.shizukuState!!.label },
            Runnable({ this.shizukuSetup() }),
            icon = R.drawable.ic_setup,
        )
        search.bind("shizuku", list.getChildAt(list.childCount - 1))
        settingAction(
            list,
            "Turn off Developer Mode",
            { "Stop desktop and disable debugging" },
            Runnable { debuggingOff() },
            icon = R.drawable.ic_stop,
        )
        search.bind("developer", list.getChildAt(list.childCount - 1))
        settingAction(
            list,
            "User guide",
            { "Setup, controls and troubleshooting" },
            Runnable({ this.userGuide() }),
            icon = R.drawable.ic_guide,
        )
        search.bind("guide", list.getChildAt(list.childCount - 1))
        section(list, "DISPLAY")
        search.section(list.getChildAt(list.childCount - 1))
        settingAction(
            list,
            "Monitor profiles",
            { session!!.monitorProfileStatus() },
            Runnable({ this.monitorProfiles() }),
            icon = R.drawable.ic_display,
        )
        search.bind("profiles", list.getChildAt(list.childCount - 1))
        settingAction(
            list,
            "Resolution and DPI",
            {
                if (session!!.external == null) "No monitor connected"
                else
                    (session!!.width().toString() +
                        " × " +
                        session!!.height() +
                        " · " +
                        session!!.dpi +
                        " UI DPI")
            },
            Runnable({ this.displaySettings() }),
            icon = R.drawable.ic_display,
        )
        search.bind("display", list.getChildAt(list.childCount - 1))
        val phoneScreenGroup = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        list.addView(phoneScreenGroup)
        val phoneScreenPanel = PhoneScreenPanel(session!!, style!!, phoneScreenGroup, "phone")
        search.bind("phone-screen", phoneScreenGroup)
        menuUpdaters.add(Runnable { phoneScreenPanel.refresh() })
        settingToggle(
            list,
            "Monitor touch",
            { session!!.monitorTouchEnabled() },
            { if (session!!.monitorTouchEnabled()) "On" else "Off" },
            { on -> session!!.setMonitorTouchEnabled(on!!) },
            icon = R.drawable.ic_touchpad,
        )
        search.bind("touch", list.getChildAt(list.childCount - 1))
        settingToggle(
            list,
            "Monitor edge navigation",
            { session!!.monitorNavigationEnabled() },
            { if (session!!.monitorNavigationEnabled()) "On" else "Off" },
            { on -> session!!.setMonitorNavigationEnabled(on!!) },
            icon = R.drawable.ic_navigation,
        )
        search.bind("navigation", list.getChildAt(list.childCount - 1))
        settingToggle(
            list,
            "Show center Apps button",
            { session!!.centerAppsEnabled() },
            { if (session!!.centerAppsEnabled()) "On" else "Off" },
            { on -> session!!.setCenterAppsEnabled(on!!) },
            icon = R.drawable.ic_apps,
        )
        search.bind("center-apps", list.getChildAt(list.childCount - 1))
        section(list, "INPUT")
        search.section(list.getChildAt(list.childCount - 1))
        val keyboardGroup = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        list.addView(keyboardGroup)
        val nativeKeyboard = NativeImePanel(session!!, style!!, keyboardGroup, "phone")
        search.bind("keyboard", keyboardGroup)
        menuUpdaters.add(nativeKeyboard::refresh)
        settingAction(
            list,
            "Pointer speed",
            {
                val v = session!!.prefs!!.getFloat("speed", 1.6f)
                if (v < 1.3f) "Slow" else if (v < 2) "Normal" else "Fast"
            },
            Runnable({ this.pointerSpeed() }),
            icon = R.drawable.ic_speed,
        )
        search.bind("pointer", list.getChildAt(list.childCount - 1))
        settingAction(
            list,
            "Pointer size",
            { session!!.pointerSize.label },
            { pointerSize() },
            icon = R.drawable.ic_pointer,
        )
        search.bind("pointer-size", list.getChildAt(list.childCount - 1))
        settingToggle(
            list,
            "Scroll direction",
            { session!!.prefs!!.getBoolean("reverseScroll", false) },
            { if (session!!.prefs!!.getBoolean("reverseScroll", false)) "Reversed" else "Normal" },
            { on ->
                session!!.prefs!!.edit()!!.putBoolean("reverseScroll", on!!)!!.apply()
                session!!.report("Scroll direction · " + (if (on) "Reversed" else "Normal"))
            },
            icon = R.drawable.ic_scroll,
        )
        search.bind("scroll", list.getChildAt(list.childCount - 1))
        settingAction(
            list,
            "Center pointer",
            { "Recenter on the desktop" },
            { session!!.center() },
            icon = R.drawable.ic_pointer,
        )
        search.bind("center", list.getChildAt(list.childCount - 1))
        section(list, "GENERAL")
        search.section(list.getChildAt(list.childCount - 1))
        settingAction(
            list,
            "Appearance",
            { session!!.appearanceSummary() },
            { appearanceSettings() },
            icon = R.drawable.ic_appearance,
        )
        search.bind("appearance", list.getChildAt(list.childCount - 1))
        settingAction(
            list,
            "Device capabilities",
            { "Current readiness and observed results" },
            { deviceCapabilities() },
            icon = R.drawable.ic_display,
        )
        search.bind("capabilities", list.getChildAt(list.childCount - 1))
        settingAction(
            list,
            "Background operation",
            {
                if (session!!.backgroundProtectionEnabled()) "Allowed · Battery exemption enabled"
                else "Restricted · Tap to allow"
            },
            {
                startActivity(
                    if (session!!.backgroundProtectionEnabled())
                        Intent(
                            android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS
                        )
                    else
                        Intent(
                            android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            android.net.Uri.parse("package:" + getPackageName()!!),
                        )
                )
            },
            icon = R.drawable.ic_background,
        )
        search.bind("background", list.getChildAt(list.childCount - 1))
        settingAction(
            list,
            "Diagnostic log",
            { "Gesture and connection event history" },
            { diagnostics() },
            icon = R.drawable.ic_diagnostics,
        )
        search.bind("diagnostics", list.getChildAt(list.childCount - 1))
        settingAction(
            list,
            "Protected screen help",
            { "Blank apps and Chrome incognito" },
            Runnable({ this.protectedHelp() }),
            icon = R.drawable.ic_info,
        )
        search.bind("protected", list.getChildAt(list.childCount - 1))
        section(list, "RESET")
        search.section(list.getChildAt(list.childCount - 1))
        settingAction(
            list,
            "Reset monitor profile",
            {
                if (session!!.external == null) "No monitor connected"
                else session!!.monitorProfileStatus()
            },
            {
                if (session!!.external == null)
                    session!!.report("Connect a monitor before resetting its profile")
                else session!!.resetMonitor()
            },
            icon = R.drawable.ic_reset,
        )
        search.bind("reset", list.getChildAt(list.childCount - 1))
        search.restore("")
        refreshMenu()
    }

    private fun appearanceSettings() {
        val current = session ?: return
        val body = beginMenu("Appearance", "appearance", true, { appearanceSettings() })
        val refresh = addAppearanceChoices(current, style!!, body, "phone")
        menuUpdaters.add(Runnable { refresh() })
    }

    private fun debuggingOff() {
        if (session == null) return
        pad!!.cancel()
        val content =
            beginMenu("Turn off Developer Mode", "debugging-off", true, Runnable { debuggingOff() })
        val panel = DebuggingOffPanel(session!!, style!!, content, "phone") { menuBack() }
        menuUpdaters.add(Runnable { panel.refresh() })
    }

    private fun shizukuSetup() {
        if (session == null) return
        pad!!.cancel()
        session!!.refreshShizukuState()
        val content = beginMenu("Shizuku setup", "shizuku", true, Runnable({ this.shizukuSetup() }))
        val panel = ShizukuSetup.Panel(this, session!!, "phone")
        content.addView(panel.view)
        menuUpdaters.add(Runnable({ panel.refresh() }))
    }

    private fun userGuide() {
        if (session == null) return
        pad!!.cancel()
        val content = beginMenu("User guide", "user-guide", true, Runnable({ this.userGuide() }))
        UserGuide.add(style, content)
        settingAction(
            content,
            "Shizuku setup",
            { session!!.shizukuState!!.label },
            Runnable({ this.shizukuSetup() }),
            icon = R.drawable.ic_setup,
        )
        settingAction(
            content,
            "Protected screen help",
            { "Blank apps and Chrome incognito" },
            Runnable({ this.protectedHelp() }),
            icon = R.drawable.ic_info,
        )
    }

    private fun protectedHelp() {
        if (pad != null) pad!!.cancel()
        ProtectedScreenGuide.add(
            style!!,
            beginMenu(
                ProtectedScreenGuide.TITLE,
                "protected-help",
                true,
                Runnable({ this.protectedHelp() }),
            ),
            "phone",
        )
    }

    private fun monitorProfiles() {
        if (session == null) return
        pad!!.cancel()
        val content =
            beginMenu("Monitor profiles", "profiles", true, Runnable({ this.monitorProfiles() }))
        val profiles = MonitorProfilesPanel(this, session!!, false)
        content.addView(profiles)
        menuUpdaters.add(Runnable({ profiles.refresh() }))
        refreshMenu()
    }

    private fun diagnostics() {
        if (session == null) return
        val source = session
        val body =
            beginMenu("Diagnostic log", "diagnostics", true, Runnable({ this.diagnostics() }))
        val panel = DiagnosticsPanel(source!!, style!!, body, "phone")
        val handler = Handler(Looper.getMainLooper()!!)
        val update =
            object : Runnable {
                public override fun run() {
                    panel.refresh()
                    handler.postDelayed(this, 500)
                }
            }
        menuCleanup = Runnable { handler.removeCallbacks(update) }
        handler.post(update)
        refreshMenu()
    }

    private fun deviceCapabilities() {
        if (session == null) return
        pad!!.cancel()
        val body = beginMenu("Device capabilities", "capabilities", true, { deviceCapabilities() })
        val panel = CapabilitiesPanel(session!!, style!!, body, "phone") { diagnostics() }
        menuCleanup = Runnable { panel.close() }
        menuUpdaters.add { panel.refresh() }
        refreshMenu()
    }

    private fun workspaceShortcut() {
        if (session == null) return
        val body =
            beginMenu("Workspace shortcut", "workspace-shortcut", true, { workspaceShortcut() })
        val panel = WorkspaceShortcutPanel(session!!, style!!, body, "phone")
        menuUpdaters.add { panel.refresh() }
        refreshMenu()
    }

    private fun openApps() {
        rootMenu(Runnable({ this.apps() }))
    }

    private fun appOrientation(
        app: AppCatalog.Entry,
        pane: Int,
        destination: SessionService.AppSelection? = null,
        boundLauncher: LauncherControls? = null,
    ) {
        val body =
            beginMenu(
                app.name,
                "app-rotation",
                true,
                { appOrientation(app, pane, destination, boundLauncher) },
            )
        val choice =
            if (boundLauncher != null) destination
            else if (destination == null) session!!.beginAppSelection(pane)
            else session!!.resumeAppSelection(destination)
        if (destination != null) session!!.previewAppSelection(choice, true)
        menuNavigation.current()!!.selectionValid = BooleanSupplier {
            session != null && session!!.currentAppSelection(choice)
        }
        menuCleanup = Runnable {
            if (boundLauncher == null) session!!.finishAppSelection(choice)
            else if (menuNavigation.current()?.page == "apps") boundLauncher.releasePreview()
            else boundLauncher.close()
        }
        val position = destination?.workspace?.panePosition(pane)
        section(
            body,
            if (position == null) "THIS LAUNCH ONLY" else "$position pane · This launch only",
        )
        if (destination?.workspace != null) {
            val saved =
                session!!.appProfile(app.component!!.packageName).orientation
                    ?: AppOrientation.FOLLOW
            orientationChoices(body, style!!, "phone-once", "Follow pane", saved) {
                if (session!!.launchSelection(choice, app.component, it.code))
                    settingsDialog!!.dismiss()
            }
            refreshMenu()
            return
        }
        monitorAngleChoices(
            body,
            style!!,
            orientations!!,
            "phone-once",
            session!!.singleLaunchAngle(app.component!!.packageName),
            launchOnTap = true,
        ) { angle ->
            if (session!!.launchSelection(choice, app.component, angle)) settingsDialog!!.dismiss()
        }
        refreshMenu()
    }

    private fun apps() {
        apps(if (session != null && session!!.split != null) session!!.split!!.selected() else 0)
    }

    private fun apps(pane: Int) {
        if (session == null) return
        val fromLayout =
            (settingsDialog != null &&
                (settingsDialog!!
                    .getWindow()!!
                    .getDecorView()
                    .findViewWithTag<View?>("phone-menu-layout") != null))
        apps(pane, fromLayout)
    }

    private fun apps(pane: Int, fromLayout: Boolean, retained: LauncherControls? = null) {
        if (session == null) return
        pad!!.cancel()
        val all = ArrayList<AppCatalog.Entry?>()
        val filtered = ArrayList<AppCatalog.Entry?>()
        val launcher = retained ?: LauncherControls(session!!, this, pane, bound = fromLayout)
        val root =
            beginMenu(
                launcher.title(),
                "apps",
                false,
                { apps(pane, fromLayout, launcher.takeIf { it.bound }) },
            )
        val owner = settingsDialog
        menuNavigation.current()!!.selectionValid = BooleanSupplier({ launcher.current() })
        launcher.addModes(root)
        val catalog = session!!.appCatalog
        settingsDialog!!
            .getWindow()!!
            .clearFlags(
                (WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM or
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
            )
        settingsDialog!!
            .getWindow()!!
            .setSoftInputMode(
                (WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN)
            )
        val search = EditText(this)
        search.setOnClickListener({ v ->
            search.post({
                if (
                    (search.isAttachedToWindow() &&
                        search.hasFocus() &&
                        search.getWindowInsetsController() != null)
                )
                    search.getWindowInsetsController()!!.show(WindowInsets.Type.ime())
            })
        })
        style!!.search(search)
        search.setTag("phone-app-search")
        search.setHint("Search installed apps")
        root.addView(search, LinearLayout.LayoutParams(-1, -2))
        val hint = label(launcher.hint(), 12)
        style!!.muted(hint, 204)
        hint.setTag("phone-app-target")
        hint.setPadding(0, dp(10f), 0, dp(10f))
        root.addView(hint)
        val loading = style!!.CatalogStatus("phone-app-loading")
        root.addView(loading, LinearLayout.LayoutParams(-1, -2))
        val list = ListView(this)
        list.setTag("phone-app-list")
        style!!.appList(list)
        root.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        val adapter =
            object : BaseAdapter() {
                public override fun getCount(): Int {
                    return filtered.size
                }

                public override fun getItem(p: Int): Any? {
                    return filtered.get(p)
                }

                public override fun getItemId(p: Int): Long {
                    return p.toLong()
                }

                public override fun getView(p: Int, reused: View?, parent: ViewGroup?): View {
                    val app = filtered.get(p)
                    return launcher.appRow(
                        app!!,
                        session!!.launchOrientationLabel(app.component!!, orientations!!),
                        Runnable({ owner!!.dismiss() }),
                        { entry, destination ->
                            appOrientation(
                                entry,
                                destination.pane,
                                destination,
                                launcher.takeIf { it.bound },
                            )
                        },
                    )
                }
            }
        list.setAdapter(adapter)
        launcher.onChanged(Runnable({ adapter.notifyDataSetChanged() }))
        menuUpdaters.add(Runnable({ launcher.refresh() }))
        menuUpdaters.add({ hint.text = launcher.hint() })
        list.setOnItemClickListener({ parent, view, p, id ->
            if (
                (!launcher.bound &&
                    !session!!.splitEnabled() &&
                    launcher.launch(filtered.get(p)!!.component, null, 0))
            )
                owner!!.dismiss()
        })
        list.setOnItemLongClickListener({ parent, view, p, id ->
            if (launcher.bound || session!!.splitEnabled()) return@setOnItemLongClickListener true
            val app = filtered.getOrNull(p) ?: return@setOnItemLongClickListener true
            if (launcher.current() && view.isAttachedToWindow) {
                // The old dialog still owns this list's native long-click feedback.
                list.post {
                    if (
                        settingsDialog === owner &&
                            view.isAttachedToWindow &&
                            launcher.current() &&
                            session?.splitEnabled() == false
                    )
                        appOrientation(app, pane)
                }
            } else session!!.report("App destination changed. Choose its pane again.")
            true
        })
        search.addTextChangedListener(
            object : android.text.TextWatcher {
                public override fun beforeTextChanged(
                    s: CharSequence?,
                    start: Int,
                    count: Int,
                    after: Int,
                ) {}

                public override fun onTextChanged(
                    s: CharSequence?,
                    start: Int,
                    before: Int,
                    count: Int,
                ) {
                    val query = s!!.toString().lowercase(Locale.ROOT!!)
                    filtered.clear()
                    for (app in all) if (
                        (app!!.name!!.lowercase(Locale.ROOT!!).contains(query) ||
                            app!!
                                .component!!
                                .getPackageName()
                                .lowercase(Locale.ROOT!!)
                                .contains(query))
                    )
                        filtered.add(app)
                    adapter.notifyDataSetChanged()
                }

                public override fun afterTextChanged(value: android.text.Editable?) {}
            }
        )
        val catalogCleanup =
            catalog!!.observe({ state ->
                if (settingsDialog !== owner) return@observe
                loading.update(state!!, Runnable({ catalog!!.invalidate() }))
                val position = list.onSaveInstanceState()
                all.clear()
                all.addAll(state!!.apps!!)
                val query = search.getText()!!.toString()!!.lowercase(Locale.ROOT!!)
                filtered.clear()
                for (app in all) if (
                    (app!!.name!!.lowercase(Locale.ROOT!!).contains(query) ||
                        app!!.component!!.getPackageName().lowercase(Locale.ROOT!!).contains(query))
                )
                    filtered.add(app)
                adapter.notifyDataSetChanged()
                list.onRestoreInstanceState(position)
            })
        menuCleanup = Runnable {
            catalogCleanup.run()
            if (!launcher.bound || menuNavigation.current()?.page != "app-rotation")
                launcher.close()
        }
        root.requestFocus()
    }

    private fun displaySettings() {
        if (session == null) return
        pad!!.cancel()
        session!!.detect()
        if (session!!.external == null) {
            session!!.report("Connect an external monitor first")
            return
        }
        val mode = session!!.external!!.getMode()
        val nativeW = mode!!.getPhysicalWidth()
        val nativeH = mode!!.getPhysicalHeight()
        val lowerW = Math.round(nativeW * 2f / 3)
        val lowerH = Math.round(nativeH * 2f / 3)
        val root =
            beginMenu("Resolution and DPI", "display", true, Runnable({ this.displaySettings() }))
        settingsDialog!!
            .getWindow()!!
            .clearFlags(
                (WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM or
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
            )
        val info = label(session!!.capabilities(), 13)
        root.addView(info)
        val recommended = session!!.recommendedMonitorConfiguration()
        val recommendedW = recommended.width
        val recommendedH = recommended.height
        val recommendedDpi = recommended.dpi
        val presets =
            arrayOf<IntArray?>(
                intArrayOf(recommendedW, recommendedH, recommendedDpi),
                intArrayOf(nativeW, nativeH, Geometry.recommendedDpi(Math.min(nativeW, nativeH))),
                intArrayOf(lowerW, lowerH, Geometry.recommendedDpi(Math.min(lowerW, lowerH))),
            )
        val names =
            arrayOf<String?>(
                "Recommended",
                "Same as current output • sharp",
                "Lower rendering load",
            )
        val preset = Spinner(this)
        val labels = arrayOfNulls<String?>(3)
        for (i in 0..2) labels[i] =
            (names!![i] +
                "\n" +
                presets!![i]!![0] +
                " × " +
                presets!![i]!![1] +
                " • " +
                presets!![i]!![2] +
                " UI DPI")
        preset.adapter =
            object :
                ArrayAdapter<String?>(this, android.R.layout.simple_spinner_dropdown_item, labels) {
                override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                    val view = super.getView(position, convertView, parent) as TextView
                    view.setTextColor(style!!.appearance.foreground)
                    return view
                }

                override fun getDropDownView(
                    position: Int,
                    convertView: View?,
                    parent: ViewGroup,
                ): View {
                    val view = super.getDropDownView(position, convertView, parent) as TextView
                    view.setTextColor(style!!.appearance.foreground)
                    return view
                }
            }
        style!!.paint(preset) {
            val palette = style!!.appearance
            setPopupBackgroundDrawable(android.graphics.drawable.ColorDrawable(palette.fill(18)))
            backgroundTintList = android.content.res.ColorStateList.valueOf(palette.foreground)
            (selectedView as? TextView)?.setTextColor(palette.foreground)
        }
        root.addView(preset)
        val dimensions = EditText(this)
        dimensions.setTag("phone-display-size")
        dimensions.setSingleLine()
        dimensions.setHint("Desktop width × height (e.g. 1920x1200)")
        style!!.editorColors(dimensions)
        root.addView(dimensions)
        val density = EditText(this)
        density.setTag("phone-display-dpi")
        density.setSingleLine()
        density.setInputType(2)
        density.setHint("UI DPI: 120–480")
        style!!.editorColors(density)
        root.addView(density)
        preset.setOnItemSelectedListener(
            object : android.widget.AdapterView.OnItemSelectedListener {
                public override fun onItemSelected(p: AdapterView<*>?, v: View?, i: Int, id: Long) {
                    val values = presets[i]!!
                    dimensions.setText(getString(R.string.desktop_size_value, values[0], values[1]))
                    density.setText(values[2].toString())
                }

                public override fun onNothingSelected(p: AdapterView<*>?) {}
            }
        )
        val note =
            label(
                "Different aspect ratios use Fit with bars. Dimensions swap for portrait. UI DPI controls text size, not physical monitor density.",
                14,
            )
        root.addView(note)
        section(root, "APPLY")
        settingAction(
            root,
            "Preview resolution",
            { "Automatically reverts unless kept" },
            {
                try {
                    val values =
                        dimensions
                            .getText()!!
                            .toString()!!
                            .lowercase(Locale.ROOT!!)
                            .replace("\u00d7", "x")
                            .split(("x").toRegex())
                            .dropLastWhile({ it.isEmpty() })
                            .toTypedArray()
                    if (values.size != 2) throw IllegalArgumentException()
                    val w = Integer.parseInt(values[0].trim({ it <= ' ' }))
                    val h = Integer.parseInt(values[1].trim({ it <= ' ' }))
                    val dpi = Integer.parseInt(density.getText()!!.toString()!!)
                    if (w < 480 || h < 480 || w > 4096 || h > 4096 || dpi < 120 || dpi > 480)
                        throw IllegalArgumentException()
                    session!!.preview(w, h, dpi)
                    menuBack()
                } catch (e: Exception) {
                    dimensions.setError("Use dimensions 480-4096 and DPI 120-480")
                }
            },
            icon = R.drawable.ic_display,
        )
        refreshMenu()
    }

    private open inner class Pad : View(this@MainActivity) {
        private var pointerLease: PointerIdle.Hold? = null

        private var lastX: Float = 0.toFloat()
        private var lastY: Float = 0.toFloat()
        private var startX: Float = 0.toFloat()
        private var startY: Float = 0.toFloat()
        private var startSpan: Float = 0.toFloat()
        private var total: Float = 0.toFloat()
        private var pinchSpan: Float = 0.toFloat()
        private var anchorX: Float = 0.toFloat()
        private var anchorY: Float = 0.toFloat()
        private var fingers: Int = 0
        private var kind: Int = 0
        private var scrollGesture: SessionService.PhoneScroll? = null
        private var scrollSwipe = false
        private var gestureScrollSpeed = 0f
        private var scrollSign = 1f
        private var multitouch: Boolean = false
        private var pinching: Boolean = false
        private var swiping: Boolean = false
        private var swipeTravel = 0f
        private var down: Long = 0
        private var lastFrame: Long = 0
        private val paint: Paint = Paint(3)
        private var palette = ControllerAppearance.DARK

        public override fun onGenericMotionEvent(event: MotionEvent?): Boolean {
            if (
                (session != null &&
                    session!!.splitEnabled() &&
                    ((event!!.isFromSource(InputDevice.SOURCE_MOUSE) ||
                        event!!.isFromSource(InputDevice.SOURCE_TOUCHPAD))))
            ) {
                session!!.controllerPointer(event, getWidth().toFloat(), getHeight().toFloat())
                return true
            }
            return super.onGenericMotionEvent(event)
        }

        init {
            setBackgroundColor(Color.TRANSPARENT)
            style!!.paint(this) {
                palette = style!!.appearance
                invalidate()
            }
        }

        protected override fun onDraw(c: Canvas) {
            paint.setStyle(Paint.Style.STROKE)
            paint.setStrokeWidth(dp(1f).toFloat())
            paint.color = palette.border(40)
            c.drawRoundRect(
                1f,
                1f,
                (getWidth() - 1).toFloat(),
                (getHeight() - 1).toFloat(),
                dp(14f).toFloat(),
                dp(14f).toFloat(),
                paint,
            )
            paint.setStyle(Paint.Style.FILL)
            paint.color = palette.border(34)
            var x = dp(22f)
            while (x < getWidth() - dp(12f)) {
                {
                    var y = dp(62f)
                    while (y < getHeight() - dp(12f)) {
                        c.drawCircle(x.toFloat(), y.toFloat(), dp(.65f).toFloat(), paint)
                        y += dp(32f)
                    }
                }
                x += dp(32f)
            }
        }

        private fun centerX(e: MotionEvent): Float {
            var x = 0f
            for (i in 0 until e.getPointerCount()) x += e.getX(i)
            return x / e.getPointerCount()
        }

        private fun centerY(e: MotionEvent): Float {
            var y = 0f
            for (i in 0 until e.getPointerCount()) y += e.getY(i)
            return y / e.getPointerCount()
        }

        private fun span(e: MotionEvent): Float {
            return Math.hypot(
                    (e.getX(1) - e.getX(0)).toDouble(),
                    (e.getY(1) - e.getY(0)).toDouble(),
                )
                .toFloat()
        }

        private fun pinch(action: Int) {
            val max =
                Math.min(
                    Math.min(anchorX, session!!.width().toFloat() - 1f - anchorX),
                    Math.min(anchorY, session!!.height().toFloat() - 1f - anchorY),
                )
            val half = Geometry.clamp(pinchSpan / 2, 1f, Math.max(1f, max))
            session!!.touch(
                action,
                floatArrayOf(anchorX - half, anchorX + half),
                floatArrayOf(anchorY, anchorY),
            )
        }

        private fun endPinch() {
            if (pinching && session != null) {
                pinch(MotionEvent.ACTION_POINTER_UP or (1 shl 8))
                session!!.touch(
                    MotionEvent.ACTION_UP,
                    floatArrayOf(
                        Geometry.clamp(
                            (anchorX -
                                Math.min(
                                    pinchSpan / 2,
                                    Math.min(
                                        Math.min(
                                            anchorX,
                                            session!!.width().toFloat() - 1f - anchorX,
                                        ),
                                        Math.min(
                                            anchorY,
                                            (session!!.height().toFloat() - 1f - anchorY),
                                        ),
                                    ),
                                )),
                            0f,
                            (session!!.width() - 1).toFloat(),
                        )
                    ),
                    floatArrayOf(anchorY),
                )
            }
            pinching = false
        }

        open fun cancel() {
            session?.endPadPointer(pointerLease)
            pointerLease = null
            if ((pinching || swiping) && session != null) session!!.cancelPhoneInput()
            pinching = false
            swiping = false
            scrollGesture = null
            fingers = 0
            kind = 0
            multitouch = true
        }

        private fun endSwipe() {
            if (swiping) {
                val gesture = scrollGesture
                if (gesture?.current?.invoke() == true) {
                    val phoneSlop = ViewConfiguration.get(context).scaledTouchSlop
                    val appSlop =
                        phoneSlop / resources.displayMetrics.density * session!!.dpi / 160f
                    val terminal =
                        if (gesture.target != null && swipeTravel < appSlop) {
                            MotionEvent.ACTION_CANCEL
                        } else MotionEvent.ACTION_UP
                    session!!.swipeGesture(gesture, terminal, anchorX, anchorY)
                } else session!!.cancelPhoneInput()
                swiping = false
            }
            scrollGesture = null
        }

        public override fun onTouchEvent(e: MotionEvent?): Boolean {
            if (
                (session != null &&
                    session!!.splitEnabled() &&
                    e!!.isFromSource(InputDevice.SOURCE_MOUSE))
            ) {
                session!!.controllerPointer(e, getWidth().toFloat(), getHeight().toFloat())
                return true
            }
            if (session == null || session!!.id < 0 || session!!.busy) {
                if (session != null && e!!.getActionMasked() == MotionEvent.ACTION_DOWN)
                    session!!.log(
                        "Touchpad ignored: desktop=" + session!!.id + " busy=" + session!!.busy
                    )
                cancel()
                return true
            }
            val action = e!!.getActionMasked()
            val x = centerX(e!!)
            val y = centerY(e!!)
            if (action == MotionEvent.ACTION_DOWN) {
                session!!.log("Touchpad DOWN: 1 finger")
                cancel()
                pointerLease = session!!.beginPadPointer()
                multitouch = false
                startX = x
                lastX = startX
                startY = y
                lastY = startY
                fingers = 1
                total = 0f
                down = e!!.getEventTime()
            } else if (action == MotionEvent.ACTION_POINTER_DOWN) {
                endPinch()
                if (swiping) {
                    session!!.cancelPhoneInput()
                    swiping = false
                }
                scrollGesture = null
                multitouch = true
                fingers = e!!.getPointerCount()
                session!!.log(
                    ("Touchpad pointers: " +
                        fingers +
                        "; three-finger Back requires right swipe > " +
                        dp(60f) +
                        " px")
                )
                kind = 0
                startX = x
                lastX = startX
                startY = y
                lastY = startY
                if (fingers == 2) startSpan = span(e!!)
            } else if (action == MotionEvent.ACTION_MOVE) {
                val dx = x - lastX
                val dy = y - lastY
                total += Math.abs(dx) + Math.abs(dy)
                lastX = x
                lastY = y
                val count = e!!.getPointerCount()
                if (count == 1 && !multitouch)
                    session!!.move(
                        dx * session!!.prefs!!.getFloat("speed", 1.6f),
                        dy * session!!.prefs!!.getFloat("speed", 1.6f),
                    )
                else if (count == 2 && fingers == 2) {
                    val currentSpan = span(e!!)
                    if (kind == 0) {
                        if (
                            (Math.abs(currentSpan - startSpan) > dp(12f) &&
                                (Math.abs(currentSpan - startSpan) >
                                    Math.hypot((x - startX).toDouble(), (y - startY).toDouble()) *
                                        1.2))
                        ) {
                            kind = 2
                            anchorX =
                                Geometry.clamp(session!!.cx, 2f, (session!!.width() - 3).toFloat())
                            anchorY =
                                Geometry.clamp(session!!.cy, 2f, (session!!.height() - 3).toFloat())
                            pinchSpan =
                                Math.max(
                                    2f,
                                    Math.min(
                                        (Math.min(session!!.width(), session!!.height()) * .22f),
                                        (2 *
                                            Math.min(
                                                Math.min(
                                                    anchorX,
                                                    (session!!.width().toFloat() - 1f - anchorX),
                                                ),
                                                Math.min(
                                                    anchorY,
                                                    (session!!.height().toFloat() - 1f - anchorY),
                                                ),
                                            )),
                                    ),
                                )
                            session!!.touch(
                                0,
                                floatArrayOf(anchorX - pinchSpan / 2),
                                floatArrayOf(anchorY),
                            )
                            pinch(MotionEvent.ACTION_POINTER_DOWN or (1 shl 8))
                            pinching = true
                            session!!.log("Gesture recognized: pinch zoom")
                        } else if (
                            Math.hypot((x - startX).toDouble(), (y - startY).toDouble()) > dp(10f)
                        ) {
                            kind = 1
                            val gesture = session!!.capturePhoneScroll()
                            if (gesture == null) {
                                kind = 3
                                return true
                            }
                            scrollGesture = gesture
                            val profile = gesture.profile
                            scrollSwipe = profile.swipe
                            gestureScrollSpeed = profile.speed
                            scrollSign =
                                if (session!!.prefs!!.getBoolean("reverseScroll", false)) -1f
                                else 1f
                            session!!.log(
                                ("Gesture recognized: two-finger " +
                                    (if (scrollSwipe) "swipe" else "wheel scroll") +
                                    " at " +
                                    Math.round(gestureScrollSpeed * 100) +
                                    "%")
                            )
                        }
                    }
                    if (e!!.getEventTime() - lastFrame >= 16) {
                        lastFrame = e!!.getEventTime()
                        if (kind == 2) {
                            pinchSpan =
                                ((Math.min(session!!.width(), session!!.height()).toFloat() *
                                    .22f *
                                    currentSpan) / Math.max(1f, startSpan))
                            pinch(MotionEvent.ACTION_MOVE)
                        } else if (kind == 1) {
                            val direction = scrollSign
                            val gesture = scrollGesture
                            if (gesture?.current?.invoke() != true) {
                                session!!.cancelPhoneInput()
                                swiping = false
                                kind = 3
                            } else if (scrollSwipe) {
                                if (!swiping) {
                                    anchorX = gesture.x
                                    anchorY = gesture.y
                                    swipeTravel = 0f
                                    session!!.swipeGesture(
                                        gesture,
                                        MotionEvent.ACTION_DOWN,
                                        anchorX,
                                        anchorY,
                                    )
                                    swiping = true
                                }
                                val bounds = gesture.target?.geometry?.box
                                anchorX =
                                    Geometry.clamp(
                                        (anchorX + (dx * 2f * direction * gestureScrollSpeed)),
                                        bounds?.x?.toFloat() ?: 1f,
                                        bounds?.let { (it.x + it.width - 1).toFloat() }
                                            ?: (session!!.width() - 2).toFloat(),
                                    )
                                anchorY =
                                    Geometry.clamp(
                                        (anchorY + (dy * 2f * direction * gestureScrollSpeed)),
                                        bounds?.y?.toFloat() ?: 1f,
                                        bounds?.let { (it.y + it.height - 1).toFloat() }
                                            ?: (session!!.height() - 2).toFloat(),
                                    )
                                swipeTravel =
                                    maxOf(
                                        swipeTravel,
                                        kotlin.math.hypot(anchorX - gesture.x, anchorY - gesture.y),
                                    )
                                session!!.swipeGesture(
                                    gesture,
                                    MotionEvent.ACTION_MOVE,
                                    anchorX,
                                    anchorY,
                                )
                            } else
                                session!!.wheelGesture(
                                    gesture,
                                    -dx / 35 * direction,
                                    -dy / 35 * direction,
                                )
                        }
                    }
                }
            } else if (action == MotionEvent.ACTION_POINTER_UP) {
                if (fingers >= 3) {
                    val recognized =
                        x - startX > dp(60f) && Math.abs(y - startY) < Math.abs(x - startX)
                    session!!.log(
                        ("Three-finger Back " +
                            (if (recognized) "recognized" else "rejected") +
                            ": dx=" +
                            Math.round(x - startX) +
                            " dy=" +
                            Math.round(y - startY) +
                            " threshold=" +
                            dp(60f) +
                            " px rightward")
                    )
                    if (recognized) session!!.key(KeyEvent.KEYCODE_BACK)
                    fingers = 0
                }
                endPinch()
                endSwipe()
                fingers = 0
            } else if (action == MotionEvent.ACTION_UP) {
                endPinch()
                endSwipe()
                if (!multitouch && total < dp(10f) && e!!.getEventTime() - down < 500) {
                    session!!.log("Gesture recognized: tap")
                    session!!.click()
                }
                fingers = 0
                session!!.endPadPointer(pointerLease)
                pointerLease = null
            } else if (action == MotionEvent.ACTION_CANCEL) {
                session!!.log("Touchpad gesture canceled by Android")
                cancel()
            }
            return true
        }
    }
}
