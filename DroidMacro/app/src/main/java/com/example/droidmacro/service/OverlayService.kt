package com.example.droidmacro.service

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.*
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.droidmacro.data.Macro
import com.example.droidmacro.data.MacroStore
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

class OverlayService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var wm: WindowManager
    private var panel: View? = null
    private var params: WindowManager.LayoutParams? = null
    private var runner: Job? = null
    private var paused = false
    private var stopped = false
    private var gesturePending = false
    private var selectedMacroId: String? = null
    private var selectedMacroName: String? = null
    private var status: TextView? = null
    private var macroTitle: TextView? = null
    private var handle: View? = null
    private var handleParams: WindowManager.LayoutParams? = null
    private var markers = mutableListOf<View>()
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onCreate() { super.onCreate(); wm = getSystemService(WINDOW_SERVICE) as WindowManager; startForeground(73, notification()) }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> { if (Settings.canDrawOverlays(this)) { showPanel(); intent.getStringExtra(EXTRA_ID)?.let { selectedMacroId=it; startMacro(it) } } }
            ACTION_STOP -> stopMacro()
            ACTION_PAUSE -> { paused = !paused; status?.text = if (paused) "Paused" else "Running" }
            ACTION_MARKERS -> toggleMarkers()
        }
        return START_NOT_STICKY
    }
    private fun notification(): Notification {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel("macro", "Macro controls", NotificationManager.IMPORTANCE_LOW))
        return NotificationCompat.Builder(this, "macro").setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("DroidMacro controls active").setOngoing(true).build()
    }
    private fun showPanel() {
        if (panel != null) {
            handle?.let { runCatching { wm.removeView(it) } }; handle=null; handleParams=null
            panel?.visibility=View.VISIBLE
            return
        }
        val prefs = getSharedPreferences("overlay", Context.MODE_PRIVATE)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(10, 8, 10, 8); setBackgroundColor(0xee202124.toInt()) }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val title = TextView(this).apply { text = selectedMacroName ?: "DroidMacro"; setTextColor(-1); textSize = 12f; isSingleLine = true; setPadding(4, 2, 4, 4) }; macroTitle = title
        header.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        button(header, "Hide") { hidePanel() }
        button(header, "Close") { closeOverlay() }
        box.addView(header)
        val label = TextView(this).apply { text = "Ready"; setTextColor(-1); textSize = 11f; setPadding(4, 0, 4, 4) }; status = label
        box.addView(label)
        val row = LinearLayout(this)
        button(row, "Play") { selectedMacroId?.let(::startMacro) ?: run { status?.text = "Choose a macro in DroidMacro" } }
        button(row, "Pause") { paused = !paused; status?.text = if (paused) "Paused" else "Running" }
        button(row, "Stop") { stopMacro() }
        button(row, "Targets") { toggleMarkers() }
        box.addView(row)
        val lp = WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.START; x = prefs.getInt("x",24); y = prefs.getInt("y",120) }
        title.setOnTouchListener(object : View.OnTouchListener {
            var sx = 0f; var sy = 0f; var ox = 0; var oy = 0
            override fun onTouch(v: View, e: MotionEvent): Boolean { when (e.action) { MotionEvent.ACTION_DOWN -> { sx=e.rawX; sy=e.rawY; ox=lp.x; oy=lp.y; return true }; MotionEvent.ACTION_MOVE -> { lp.x=clampX(ox+(e.rawX-sx).toInt()); lp.y=clampY(oy+(e.rawY-sy).toInt()); wm.updateViewLayout(box,lp); savePosition(lp.x,lp.y); return true } }; return true }
        })
        wm.addView(box, lp); panel = box; params = lp
    }
    private fun clampX(x:Int)=x.coerceIn(0,(resources.displayMetrics.widthPixels-dp(340)).coerceAtLeast(0))
    private fun clampHandleX(x:Int,width:Int)=x.coerceIn(0,(resources.displayMetrics.widthPixels-width).coerceAtLeast(0))
    private fun clampY(y:Int)=y.coerceIn(0,(resources.displayMetrics.heightPixels-dp(100)).coerceAtLeast(0))
    private fun dp(value:Int)=(value*resources.displayMetrics.density).toInt()
    private fun savePosition(x:Int,y:Int) { getSharedPreferences("overlay",Context.MODE_PRIVATE).edit().putInt("x",x).putInt("y",y).apply() }
    private fun hidePanel() { val lp=params ?: return; panel?.visibility=View.GONE; showHandle(lp.x,lp.y) }
    private fun showHandle(x:Int,y:Int) {
        if(handle!=null) return
        val badge=TextView(this).apply { text=(selectedMacroName ?: "DM").take(10); textSize=10f; setTextColor(-1); gravity=Gravity.CENTER; setPadding(8,6,8,6); setBackgroundColor(0xee5e35b1.toInt()); isSingleLine=true }
        val width=dp((badge.text.length*7+20).coerceAtLeast(48))
        val lp=WindowManager.LayoutParams(width,dp(40),WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT).apply { gravity=Gravity.TOP or Gravity.START; this.x=clampHandleX(x,width); this.y=clampY(y) }
        badge.setOnTouchListener(object:View.OnTouchListener { var sx=0f;var sy=0f;var ox=0;var oy=0
            override fun onTouch(view:View,event:MotionEvent):Boolean { when(event.action) {
                MotionEvent.ACTION_DOWN->{sx=event.rawX;sy=event.rawY;ox=lp.x;oy=lp.y;return true}
                MotionEvent.ACTION_MOVE->{lp.x=clampHandleX(ox+(event.rawX-sx).toInt(),width);lp.y=clampY(oy+(event.rawY-sy).toInt());wm.updateViewLayout(view,lp);return true}
                MotionEvent.ACTION_UP->{ if(kotlin.math.abs(event.rawX-sx)<8 && kotlin.math.abs(event.rawY-sy)<8) { runCatching{wm.removeView(view)};handle=null;params?.let { it.x=clampX(lp.x);it.y=clampY(lp.y);panel?.let{v->v.visibility=View.VISIBLE;wm.updateViewLayout(v,it)} };savePosition(lp.x,lp.y) } else { params?.let { it.x=clampX(lp.x);it.y=clampY(lp.y) };savePosition(lp.x,lp.y) };return true }
            };return false }
        })
        wm.addView(badge,lp);handle=badge;handleParams=lp
    }
    private fun button(row: LinearLayout, name: String, click: () -> Unit) { row.addView(Button(this).apply { text=name; textSize=10f; setPadding(2,0,2,0); setOnClickListener { click() } }) }
    private fun startMacro(id: String) {
        selectedMacroId=id
        // Do not start another runner while dispatchGesture is awaiting its callback.
        // Cancelling that coroutine alone does not cancel the system-owned gesture.
        if (runner?.isActive == true) { status?.text = "Already running · use Stop first"; return }
        paused=false; runner = scope.launch {
            val macro = MacroStore(this@OverlayService).macros.first().firstOrNull { it.id == id } ?: return@launch
            selectedMacroName = macro.name
            macroTitle?.text = macro.name
            if (macro.steps.isEmpty()) { status?.text = "Add a tap step first"; return@launch }
            stopped = false; var iteration = 0
            try {
                var remaining = (macro.startDelaySeconds * 1000.0).toLong().coerceAtLeast(0)
                while (remaining > 0 && !stopped) { waitIfPaused(); status?.text = "Starting in %.1f".format(remaining/1000.0); val slice=minOf(100L, remaining); delay(slice); remaining-=slice }
                while (!stopped && (macro.infinite || iteration < macro.repeatCount.coerceAtLeast(1))) {
                    iteration++
                    for ((index, step) in macro.steps.withIndex()) {
                        while (paused && !stopped) delay(100)
                        if (stopped) break
                        status?.text = "Loop $iteration · Step ${index+1}/${macro.steps.size}"
                        var stepDelay=(step.delayBeforeSeconds * 1000).toLong().coerceAtLeast(0)
                        while(stepDelay>0 && !stopped) { waitIfPaused(); val slice=minOf(100L,stepDelay); delay(slice); stepDelay-=slice }
                        if(stopped) break
                        hideMarkers(); panel?.visibility = View.GONE; handle?.visibility=View.GONE
                        gesturePending = true
                        val ok = try {
                            MacroAccessibilityService.instance?.tap(step.x, step.y, step.tapDurationMs) ?: false
                        } finally { gesturePending = false }
                        if(handle!=null) handle?.visibility=View.VISIBLE else panel?.visibility = View.VISIBLE
                        if (!ok) { status?.text = "Gesture failed"; return@launch }
                    }
                }
                status?.text = if (stopped) "Stopped" else "Complete · $iteration loops"
            } catch (_: CancellationException) { status?.text = "Stopped" }
        }
    }
    private suspend fun waitIfPaused() { while(paused && !stopped) delay(100) }
    private fun stopMacro() {
        stopped=true; paused=false
        // Android can't revoke an already dispatched gesture. Keep the overlay
        // hidden until its callback arrives, so it cannot cover the target mid-tap.
        if (!gesturePending) runner?.cancel()
        status?.text=if (gesturePending) "Stopping after current tap" else "Stopped"
        if (!gesturePending) panel?.visibility=if(handle==null) View.VISIBLE else View.GONE
    }
    private fun closeOverlay() {
        stopMacro()
        hideMarkers()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }
    private fun toggleMarkers() { if (markers.isNotEmpty()) { hideMarkers(); return }; val count=3; repeat(count) { i ->
        val v = TextView(this).apply { text="✛"; textSize=38f; setTextColor(0xffff5555.toInt()); setBackgroundColor(0x44202020); gravity=Gravity.CENTER; contentDescription="Drag crosshair; tap to save target" }
        val lp=WindowManager.LayoutParams(80,80,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT).apply { gravity=Gravity.TOP or Gravity.START; x=150+i*100; y=320 }
        v.setOnTouchListener(object:View.OnTouchListener { var sx=0f; var sy=0f; var ox=0; var oy=0
            override fun onTouch(view:View,event:MotionEvent):Boolean { when(event.action) { MotionEvent.ACTION_DOWN->{sx=event.rawX;sy=event.rawY;ox=lp.x;oy=lp.y;return true};MotionEvent.ACTION_MOVE->{lp.x=ox+(event.rawX-sx).toInt();lp.y=oy+(event.rawY-sy).toInt();wm.updateViewLayout(view,lp);return true};MotionEvent.ACTION_UP->{ if (kotlin.math.abs(event.rawX-sx)<8 && kotlin.math.abs(event.rawY-sy)<8) { getSharedPreferences("target",Context.MODE_PRIVATE).edit().putInt("x",lp.x+40).putInt("y",lp.y+40).apply(); status?.text="Target saved: ${lp.x+40}, ${lp.y+40}" };return true } };return false }
        }); wm.addView(v,lp);markers.add(v)
    } }
    private fun hideMarkers() { markers.forEach { runCatching { wm.removeView(it) } }; markers.clear() }
    override fun onDestroy() { stopMacro(); hideMarkers(); panel?.let { runCatching { wm.removeView(it) } }; handle?.let { runCatching { wm.removeView(it) } }; scope.cancel(); super.onDestroy() }
    companion object { const val ACTION_START="com.example.droidmacro.START";const val ACTION_STOP="com.example.droidmacro.STOP";const val ACTION_PAUSE="com.example.droidmacro.PAUSE";const val ACTION_MARKERS="com.example.droidmacro.MARKERS";const val EXTRA_ID="macro_id" }
}
