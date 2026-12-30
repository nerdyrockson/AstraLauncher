package com.gathin.tvhome

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.*
import android.content.*
import android.content.pm.PackageManager
import android.media.MediaRouter
import android.os.Build
import android.provider.Settings
import android.view.InputDevice
import android.widget.*
import java.util.*

@SuppressLint("MissingPermission") // Permission is checked before listing or scanning.
final internal class BluetoothPane : LinearLayout {

    private val host: HomeScreenActivity

    private val panel: ControlCenter

    private val adapter: BluetoothAdapter?

    private val back: Runnable

    private val found: MutableSet<BluetoothDevice> = LinkedHashSet()

    private var registered: Boolean = false
    private var scanning: Boolean = false

    private lateinit var status: TextView
    private lateinit var scan: TextView

    private lateinit var results: LinearLayout

    private val permissions: Array<String> =
        if (Build.VERSION.SDK_INT >= 31)
            arrayOf<String>(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN,
            )
        else arrayOf<String>(Manifest.permission.ACCESS_FINE_LOCATION)

    internal constructor(
        host: HomeScreenActivity,
        panel: ControlCenter,
        back: Runnable,
    ) : super(host) {

        this.host = host
        this.panel = panel
        this.back = back
        setOrientation(VERTICAL)
        val manager: BluetoothManager? = host.getSystemService(BluetoothManager::class.java)
        adapter = if (manager == null) null else manager.getAdapter()
    }

    private fun allowed(): Boolean {
        for (p: String in permissions) if (
            host.checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED
        )
            return false
        return true
    }

    private fun note(value: String) {
        val t: TextView = panel.text(value, 14)
        t.setTextColor(0xd0ffffff.toInt())
        addView(t, -1, panel.dp(33))
    }

    private fun row(parent: LinearLayout, name: String, action: Runnable): TextView {
        val t: TextView = panel.text(name, 15)
        panel.button(t, action, false, 14)
        t.setPaddingRelative(panel.dp(14), 0, panel.dp(14), 0)
        val lp: LayoutParams = LayoutParams(-1, panel.dp(43))
        lp.topMargin = panel.dp(6)
        parent.addView(t, lp)
        return t
    }

    private fun system(intent: Intent) {
        var intent = intent
        if (intent.resolveActivity(host.getPackageManager()) == null)
            intent = Intent(Settings.ACTION_SETTINGS)
        try {
            host.startActivity(intent)
        } catch (e: RuntimeException) {
            Toast.makeText(host, "Unavailable on this TV", Toast.LENGTH_SHORT).show()
        }
    }

    internal fun display() {
        stop()
        removeAllViews()
        found.clear()
        pairedRows.clear()
        val exit: TextView = row(this, "‹   Control Center", back)
        if (adapter == null) {
            note("Bluetooth unavailable on this TV")
            exit.requestFocus()
            return
        }
        if (!allowed()) {
            note(
                if (Build.VERSION.SDK_INT >= 31) "Allow nearby devices to find accessories."
                else "Allow location to find Bluetooth devices."
            )
            row(this, "Allow access", { host.requestPermissions(permissions, ACCESS) })
                .requestFocus()
            row(
                this,
                "App permissions",
                {
                    system(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            android.net.Uri.parse("package:" + host.getPackageName()),
                        )
                    )
                },
            )
            return
        }
        try {
            if (!adapter.isEnabled()) {
                note("Bluetooth is off")
                row(
                        this,
                        "Turn on Bluetooth",
                        { system(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) },
                    )
                    .requestFocus()
                return
            }
            val filter: IntentFilter = IntentFilter(BluetoothDevice.ACTION_FOUND)
            filter.addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            filter.addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
            filter.addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            filter.addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            filter.addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            filter.addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            if (Build.VERSION.SDK_INT >= 33)
                host.registerReceiver(events, filter, Context.RECEIVER_EXPORTED)
            else host.registerReceiver(events, filter)
            registered = true
            scan = row(this, "Search for accessories", this::toggleScan)
            scan.setCompoundDrawablesRelative(
                SettingsSidebar.badge(host, panel.dp(26), 0xff2785ff.toInt(), ControlCenter.BT),
                null,
                null,
                null,
            )
            scan.setCompoundDrawablePadding(panel.dp(10))
            scan.requestFocus()
            status = panel.text("Put the accessory in pairing mode.", 14)
            addView(status, -1, panel.dp(35))
            results = LinearLayout(host)
            results.setOrientation(VERTICAL)
            addView(results, -1, -2)
            val paired: MutableSet<BluetoothDevice> = adapter.getBondedDevices()
            note("Paired devices  ·  " + paired.size)
            for (device: BluetoothDevice in paired) {
                val item: TextView = row(this, label(device), { connect(device) })
                pairedRows.put(device, item)
                refresh(device)
            }
            val pairing: Intent =
                Intent("com.google.android.intent.action.CONNECT_INPUT")
                    .setPackage("com.android.tv.settings")
            if (pairing.resolveActivity(host.getPackageManager()) != null)
                row(this, "Pair using Android TV", { system(pairing) })
            row(
                this,
                "Manage in Android settings",
                { system(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) },
            )
        } catch (unavailable: SecurityException) {
            note("Check Bluetooth permissions in Android settings.")
            exit.requestFocus()
        }
    }

    private val pairedRows: MutableMap<BluetoothDevice, TextView> = LinkedHashMap()

    private val linked: MutableSet<BluetoothDevice> = HashSet()

    // Only offer routes explicitly exposed by the platform. Pairing alone is not a connection.
    private fun audioRoute(device: BluetoothDevice): MediaRouter.RouteInfo? {
        val router: MediaRouter? = host.getSystemService(MediaRouter::class.java)
        if (router == null) return null
        var match: MediaRouter.RouteInfo? = null
        run {
            for (i in (0) until (router.getRouteCount())) {
                val r: MediaRouter.RouteInfo = router.getRouteAt(i)
                if (
                    r.getDeviceType() != MediaRouter.RouteInfo.DEVICE_TYPE_BLUETOOTH ||
                        !r.isEnabled() ||
                        (r.getSupportedTypes() and MediaRouter.ROUTE_TYPE_LIVE_AUDIO) == 0 ||
                        !label(device).contentEquals(r.getName())
                )
                    continue
                if (match != null) return null
                match = r
            }
        }
        return match
    }

    private fun connected(device: BluetoothDevice): Boolean {
        if (linked.contains(device)) return true
        for (id: Int in InputDevice.getDeviceIds()) {
            val input: InputDevice? = InputDevice.getDevice(id)
            if (input != null && !input.isVirtual() && label(device).equals(input.getName(), true))
                return true
        }
        try {
            if (
                host
                    .getSystemService(BluetoothManager::class.java)
                    .getConnectionState(device, BluetoothProfile.GATT) ==
                    BluetoothProfile.STATE_CONNECTED
            )
                return true
        } catch (ignored: RuntimeException) {}
        return false
    }

    private fun refresh(device: BluetoothDevice) {
        val item: TextView? = pairedRows.get(device)
        if (item == null) return
        val route: MediaRouter.RouteInfo? = audioRoute(device)
        var action: String
        if (route != null)
            action =
                if (
                    host
                        .getSystemService(MediaRouter::class.java)
                        .getSelectedRoute(MediaRouter.ROUTE_TYPE_LIVE_AUDIO) === route
                )
                    "Active audio"
                else "Use for audio"
        else action = if (connected(device)) "Connected" else "Connection options"
        item.setText(label(device) + "  ·  " + action)
    }

    private fun connect(device: BluetoothDevice) {
        cancel()
        try {
            val route: MediaRouter.RouteInfo? = audioRoute(device)
            if (route != null) {
                host
                    .getSystemService(MediaRouter::class.java)
                    .selectRoute(MediaRouter.ROUTE_TYPE_LIVE_AUDIO, route)
                status.setText("Audio output requested.")
                for (d: BluetoothDevice in pairedRows.keys) refresh(d)
                return
            }
            if (connected(device)) {
                status.setText("Already connected.")
                return
            }
            status.setText("Select the accessory in Remotes & Accessories.")
            system(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        } catch (unavailable: RuntimeException) {
            status.setText("Use Android settings to reconnect.")
        }
    }

    private fun label(device: BluetoothDevice): String {
        val name: String? = device.getName()
        return if (name == null || name.trim().isEmpty()) "Bluetooth accessory" else name
    }

    private fun toggleScan() {
        try {
            if (scanning) {
                cancel()
                status.setText("Search stopped")
                return
            }
            found.clear()
            results.removeAllViews()
            scanning = adapter?.startDiscovery() == true
            if (scanning) {
                scan.setText("Stop searching")
                status.setText("Searching for nearby accessories…")
                postDelayed(timeout, 20000)
            } else status.setText("Search unavailable. Try Android settings.")
        } catch (e: SecurityException) {
            status.setText("Nearby devices access required")
        }
    }

    private val timeout: Runnable = Runnable { finishScan() }

    private fun finishScan() {
        if (!scanning) return
        cancel()
        status.setText(
            if (found.isEmpty()) "No accessories found. Try pairing mode."
            else "Nearby accessories  ·  " + found.size
        )
    }

    private fun cancel() {
        removeCallbacks(timeout)
        if (!scanning) return
        scanning = false
        scan.setText("Search for accessories")
        try {
            if (adapter?.isDiscovering() == true) adapter.cancelDiscovery()
        } catch (ignored: SecurityException) {}
    }

    private fun pair(device: BluetoothDevice) {
        cancel()
        try {
            status.setText(
                if (device.createBond()) "Confirm pairing if prompted."
                else "Could not start pairing."
            )
        } catch (e: SecurityException) {
            status.setText("Pair using Android settings.")
        }
    }

    private val events: BroadcastReceiver =
        object : BroadcastReceiver() {
            public override fun onReceive(context: Context, intent: Intent) {
                if (!registered || !allowed()) return
                val action: String? = intent.getAction()
                if (BluetoothAdapter.ACTION_DISCOVERY_FINISHED.equals(action)) {
                    finishScan()
                    return
                }
                if (BluetoothAdapter.ACTION_STATE_CHANGED.equals(action)) {
                    display()
                    return
                }
                val device: BluetoothDevice? =
                    intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                if (device == null) return
                if (
                    BluetoothDevice.ACTION_ACL_CONNECTED.equals(action) ||
                        BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(action) ||
                        BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED.equals(action)
                ) {
                    if (BluetoothDevice.ACTION_ACL_CONNECTED.equals(action)) linked.add(device)
                    if (BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(action))
                        linked.remove(device)
                    refresh(device)
                    return
                }
                if (BluetoothDevice.ACTION_BOND_STATE_CHANGED.equals(action)) {
                    if (
                        intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, -1) !=
                            BluetoothDevice.BOND_BONDING
                    )
                        display()
                    return
                }
                if (
                    scanning &&
                        BluetoothDevice.ACTION_FOUND.equals(action) &&
                        device.getBondState() == BluetoothDevice.BOND_NONE &&
                        found.add(device)
                )
                    row(results, "Pair  ·  " + label(device), { pair(device) })
            }
        }

    internal fun stop() {
        cancel()
        if (registered) {
            host.unregisterReceiver(events)
            registered = false
        }
    }

    protected override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }

    companion object {
        @JvmField internal val ACCESS: Int = 6182
    }
}
