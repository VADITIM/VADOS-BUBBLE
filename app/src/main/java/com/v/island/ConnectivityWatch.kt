package com.v.island

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import org.json.JSONObject











object ConnectivityWatch {

    
    private const val TETHER_STATE = "android.net.conn.TETHER_STATE_CHANGED"
    private const val TETHER_ACTIVE = "tetherArray"

    





    





    private const val ZEN_RULE =
        "dumpsys notification --noredact | grep -oE \"ZenRule\\[[^]]*\" | " +
            "grep enabled=TRUE | grep state=STATE_TRUE | grep -oE \"name=[^,]*\" | head -1"

    






    private const val WIFI_SSID = "cmd -w wifi status | grep -m1 'Wifi is connected to'"

    private val RUNTIME_GRANTS = listOf(
        android.Manifest.permission.BLUETOOTH_CONNECT,
        android.Manifest.permission.READ_PHONE_STATE,
        android.Manifest.permission.ACCESS_COARSE_LOCATION,
    )

    private const val BLUETOOTH_BATTERY = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
    private const val BLUETOOTH_BATTERY_EXTRA = "android.bluetooth.device.extra.BATTERY_LEVEL"

    private var receiver: BroadcastReceiver? = null
    private var networks: ConnectivityManager.NetworkCallback? = null
    private var wifiNetworks: ConnectivityManager.NetworkCallback? = null
    private var zenWatch: android.database.ContentObserver? = null
    private var radioWatch: android.telephony.TelephonyCallback? = null
    private var report: ((JSONObject) -> Unit)? = null

    private var link = "none"
    private var level = -1
    private var isOnline = true
    private var isWifiUp = false
    private var wifiLevel = -1
    private var isWifiOnline = true
    private var generation = ""
    private var displayOverride = android.telephony.TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NONE
    private var signal = -1
    private var ssid = ""
    private var isUsbConnected = false
    private var isZen = false
    private var zenName = ""
    private var isHotspotOn = false
    private var pairedName: String? = null
    private val pairedNames = linkedSetOf<String>()
    private val linkedTransports = HashMap<String, MutableSet<Int>>()
    private val linkedNames = HashMap<String, String>()
    private var defaultNetwork: Network? = null
    private var wifiNetwork: Network? = null
    private var pairedCharge = -1

    private var lastPublished = ""

    fun start(context: Context, onChange: (JSONObject) -> Unit) {
        if (receiver != null) return
        report = onChange

        val listener = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = hear(context, intent)
        }
        receiver = listener
        context.registerReceiver(
            listener,
            IntentFilter().apply {
                
                addAction("android.hardware.usb.action.USB_STATE")
                addAction(TETHER_STATE)
                addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
                addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
                addAction(BLUETOOTH_BATTERY)
            }
        )

        
        
        
        val zen = object : android.database.ContentObserver(android.os.Handler(context.mainLooper)) {
            override fun onChange(selfChange: Boolean) {
                readZen(context)
                publish()
            }
        }
        zenWatch = zen
        runCatching {
            context.contentResolver.registerContentObserver(
                android.provider.Settings.Global.getUriFor("zen_mode"), false, zen
            )
        }
        readZen(context)
        readConnected(context)
        grantWhatIsMissing(context)

        val manager = context.getSystemService(ConnectivityManager::class.java)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, seen: NetworkCapabilities) {
                defaultNetwork = network
                readLink(context, seen)
                publish()
            }

            
            
            override fun onLost(network: Network) {
                // The previous default's late onLost arrived after the next default had already reported itself, and wiped the link to none until the next signal wobble repainted it.
                if (network != defaultNetwork) return
                defaultNetwork = null
                link = "none"
                level = -1
                ssid = ""
                publish()
            }
        }
        networks = callback
        
        
        // Without a handler the callbacks ran on the connectivity thread while the receivers ran on main, both writing the same fields and the dedupe key.
        val main = android.os.Handler(context.mainLooper)
        runCatching { manager.registerDefaultNetworkCallback(callback, main) }

        val wifiCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, seen: NetworkCapabilities) {
                wifiNetwork = network
                isWifiUp = true
                wifiLevel = strengthOf(context, seen)
                isWifiOnline = seen.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                publish()
            }

            override fun onLost(network: Network) {
                // Samsung raises a second wifi network beside the joined one, and its loss marked wifi as gone while the phone was still on it.
                if (network != wifiNetwork) return
                wifiNetwork = null
                isWifiUp = false
                wifiLevel = -1
                isWifiOnline = true
                ssid = ""
                publish()
            }
        }
        wifiNetworks = wifiCallback
        runCatching {
            manager.registerNetworkCallback(
                android.net.NetworkRequest.Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                    .build(),
                wifiCallback,
                main
            )
        }

        val telephony = context.getSystemService(android.telephony.TelephonyManager::class.java)
        val radio = object : android.telephony.TelephonyCallback(), android.telephony.TelephonyCallback.SignalStrengthsListener, android.telephony.TelephonyCallback.DisplayInfoListener {
            override fun onSignalStrengthsChanged(strength: android.telephony.SignalStrength) {
                signal = strength.level
                publish()
            }

            override fun onDisplayInfoChanged(info: android.telephony.TelephonyDisplayInfo) {
                displayOverride = info.overrideNetworkType
                generation = runCatching { nameOfNetwork(telephony.dataNetworkType) }.getOrDefault(generation)
                publish()
            }
        }
        radioWatch = radio
        runCatching { telephony.registerTelephonyCallback(context.mainExecutor, radio) }
    }

    fun stop(context: Context) {
        receiver?.let { runCatching { context.unregisterReceiver(it) } }
        receiver = null
        networks?.let { callback ->
            runCatching { context.getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(callback) }
        }
        networks = null
        wifiNetworks?.let { callback ->
            runCatching { context.getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(callback) }
        }
        wifiNetworks = null
        isWifiUp = false
        wifiLevel = -1
        isWifiOnline = true
        isOnline = true
        zenWatch?.let { runCatching { context.contentResolver.unregisterContentObserver(it) } }
        zenWatch = null
        radioWatch?.let { runCatching { context.getSystemService(android.telephony.TelephonyManager::class.java).unregisterTelephonyCallback(it) } }
        radioWatch = null
        signal = -1
        report = null
        isZen = false
        zenName = ""
        link = "none"
        level = -1
        ssid = ""
        isUsbConnected = false
        isHotspotOn = false
        pairedName = null
        pairedNames.clear()
        linkedTransports.clear()
        linkedNames.clear()
        defaultNetwork = null
        wifiNetwork = null
        pairedCharge = -1
        lastPublished = ""
    }

    private fun hear(context: Context, intent: Intent) {
        when (intent.action) {
            "android.hardware.usb.action.USB_STATE" ->
                isUsbConnected = intent.getBooleanExtra("connected", false)

            TETHER_STATE ->
                isHotspotOn = !intent.getStringArrayListExtra(TETHER_ACTIVE).isNullOrEmpty()

            
            // The charge was wiped on every ACL event as well, and the only thing that can refill it is the device's own BATTERY_LEVEL_CHANGED broadcast, which it sends when the level moves rather than when it is asked — so one profile link of a headset that holds several coming or going left the percentage gone until the headset was reconnected. It is held now for as long as anything is connected, and cleared where the connected set is rebuilt empty.
            BluetoothDevice.ACTION_ACL_CONNECTED -> {
                val device = deviceOf(intent)
                if (device != null) {
                    linkedTransports.getOrPut(device.address) { mutableSetOf() }.add(transportOf(intent))
                    nameOf(intent)?.takeIf { it.isNotEmpty() }?.let { linkedNames[device.address] = it; pairedNames.add(it) }
                }
                pairedName = pairedNames.firstOrNull()
                readConnected(context)
            }

            // A headset holds several ACL links at once — A2DP, the handsfree profile, and an LE one — and Android reports each of them separately, so one transport dropping while the rest stay up arrived here as the device having gone. The name was cleared on that first disconnect and the ring emptied with the headphones still playing. A disconnect is a reason to ask what is still connected, never an answer on its own.
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                deviceOf(intent)?.address?.let { address ->
                    val transports = linkedTransports[address]
                    transports?.remove(transportOf(intent))
                    if (transports.isNullOrEmpty()) {
                        linkedTransports.remove(address)
                        linkedNames.remove(address)
                    }
                }
                readConnected(context)
            }

            
            
            BluetoothAdapter.ACTION_STATE_CHANGED -> {
                val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.STATE_OFF)
                if (state != BluetoothAdapter.STATE_ON) {
                    pairedName = null
                    pairedNames.clear()
                    linkedTransports.clear()
                    linkedNames.clear()
                    pairedCharge = -1
                } else {
                    
                    
                    readConnected(context)
                }
            }

            BLUETOOTH_BATTERY -> {
                val charge = intent.getIntExtra(BLUETOOTH_BATTERY_EXTRA, -1)
                if (charge in 0..100) {
                    nameOf(intent)?.takeIf { it.isNotEmpty() }?.let { pairedNames.add(it) }
                    if (pairedName == null) pairedName = pairedNames.firstOrNull()
                    pairedCharge = charge
                }
            }
        }
        publish()
    }

    





    












    // The first connected device of the first profile that answered used to be the whole answer, and it was latched — once a name was held, neither profile could correct it. A phone carries several devices at once, so what is published is the union of what both profiles report, rebuilt on every event rather than added to.
    // Only A2DP and the handsfree profile were asked, so buds on LE Audio, a watch or a car on any other profile were wiped by the first rebuild a few minutes in, while still connected. LE Audio is asked too, and anything whose ACL link is still up stays.
    private fun readConnected(context: Context) {
        val adapter = context.getSystemService(android.bluetooth.BluetoothManager::class.java)?.adapter ?: return
        if (!runCatching { adapter.isEnabled }.getOrDefault(false)) return
        val found = linkedSetOf<String>()
        found.addAll(linkedNames.values)
        val listener = object : android.bluetooth.BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: android.bluetooth.BluetoothProfile) {
                val devices = runCatching { proxy.connectedDevices }.getOrDefault(emptyList())
                runCatching { adapter.closeProfileProxy(profile, proxy) }
                devices.forEach { device ->
                    runCatching { device.name }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { found.add(it) }
                    // The charge only arrived on the headset's own level-changed broadcast, so a headset connected before the service started showed no ring until its level moved; the device is asked directly.
                    val charge = runCatching { device.javaClass.getMethod("getBatteryLevel").invoke(device) as Int }.getOrDefault(-1)
                    if (charge in 0..100) pairedCharge = charge
                }
                pairedNames.clear()
                pairedNames.addAll(found)
                pairedName = pairedNames.firstOrNull()
                if (found.isEmpty()) pairedCharge = -1
                publish()
            }

            override fun onServiceDisconnected(profile: Int) {}
        }
        runCatching { adapter.getProfileProxy(context, listener, android.bluetooth.BluetoothProfile.A2DP) }
        runCatching { adapter.getProfileProxy(context, listener, android.bluetooth.BluetoothProfile.HEADSET) }
        runCatching { adapter.getProfileProxy(context, listener, android.bluetooth.BluetoothProfile.LE_AUDIO) }
    }

    // BLUETOOTH_CONNECT, READ_PHONE_STATE and the weather's ACCESS_COARSE_LOCATION were only ever granted by grant.ps1 over adb, so an install that had to uninstall first — a build signed by a different debug key — came back without them, and every connected device read back as nothing paired with no error anywhere. The shell grants what is missing itself, then the connected set is read again.
    private fun grantWhatIsMissing(context: Context) {
        ShizukuShell.onReady {
            val missing = RUNTIME_GRANTS.filter {
                context.checkSelfPermission(it) != android.content.pm.PackageManager.PERMISSION_GRANTED
            }
            if (missing.isEmpty()) return@onReady
            missing.forEach { ShizukuShell.run("pm grant ${context.packageName} $it") }
            android.os.Handler(context.mainLooper).post {
                if (report != null) readConnected(context)
            }
        }
    }

    private fun deviceOf(intent: Intent): BluetoothDevice? =
        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)

    private fun transportOf(intent: Intent): Int =
        intent.getIntExtra(BluetoothDevice.EXTRA_TRANSPORT, BluetoothDevice.TRANSPORT_AUTO)

    private fun nameOf(intent: Intent): String? = runCatching { deviceOf(intent)?.name }.getOrNull()

    





    
    private fun readZen(context: Context) {
        isZen = runCatching {
            android.provider.Settings.Global.getInt(context.contentResolver, "zen_mode", 0)
        }.getOrDefault(0) != 0
        zenName = if (isZen) readZenName() else ""
    }

    













    private fun readZenName(): String {
        
        
        
        
        
        
        val rule = ShizukuShell.run(ZEN_RULE)?.trim().orEmpty()
        return rule.removePrefix("name=").trim()
    }

    
    private fun readSsid(): String =
        ShizukuShell.run(WIFI_SSID)?.substringAfter('"', "")?.substringBefore('"').orEmpty()

    // Non-standalone 5G reports its data type as LTE and carries the NR part only in the display override, so the pill said 4G while the phone was on 5G.
    private fun nameOfNetwork(type: Int): String = when {
        displayOverride == android.telephony.TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA ||
            displayOverride == android.telephony.TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_ADVANCED -> "5G"
        else -> nameOfNetworkType(type)
    }

    private fun nameOfNetworkType(type: Int): String = when (type) {
        android.telephony.TelephonyManager.NETWORK_TYPE_NR -> "5G"
        android.telephony.TelephonyManager.NETWORK_TYPE_LTE -> "4G"
        android.telephony.TelephonyManager.NETWORK_TYPE_HSPAP,
        android.telephony.TelephonyManager.NETWORK_TYPE_HSPA,
        android.telephony.TelephonyManager.NETWORK_TYPE_HSDPA,
        android.telephony.TelephonyManager.NETWORK_TYPE_HSUPA,
        android.telephony.TelephonyManager.NETWORK_TYPE_UMTS -> "3G"
        android.telephony.TelephonyManager.NETWORK_TYPE_EDGE -> "E"
        android.telephony.TelephonyManager.NETWORK_TYPE_GPRS -> "G"
        else -> ""
    }

    private fun readLink(context: Context, seen: NetworkCapabilities) {
        link = when {
            seen.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
            seen.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "mobile"
            seen.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ethernet"
            else -> "none"
        }
        
        // The generation was read only while mobile was the network carrying the default route, so the moment wifi took over the mobile state had nothing to say and fell to its waiting line — it sat searching for as long as wifi was up. The radio reports its data type whether or not it is the route being used, so the read is unconditional and "" stays the honest answer when there is no service.
        generation = runCatching {
            nameOfNetwork(context.getSystemService(android.telephony.TelephonyManager::class.java).dataNetworkType)
        }.getOrDefault("")
        
        
        
        
        
        
        ssid = if (link == "wifi") ssid.ifEmpty { readSsid() } else ""
        level = if (link == "wifi") strengthOf(context, seen) else -1
        isOnline = seen.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    /* calculateSignalLevel answers on the platform's own scale, five rungs on this phone, while the glyph ladder has four — an un-normalised reading of 4 fell past the end of the ladder and drew the weakest icon on the strongest signal. */
    private fun strengthOf(context: Context, seen: NetworkCapabilities): Int {
        val rssi = seen.signalStrength
        if (rssi == NetworkCapabilities.SIGNAL_STRENGTH_UNSPECIFIED) return -1
        val wifi = context.getSystemService(WifiManager::class.java)
        val top = wifi.maxSignalLevel
        if (top <= 0) return -1
        return wifi.calculateSignalLevel(rssi).coerceIn(0, top) * 3 / top
    }

    private fun publish() {
        
        
        
        
        
        
        
        /* A wifi network that does not reach the internet loses the default route to mobile data, so the default-network callback stopped calling the link wifi at exactly the moment the warning was worth drawing — the bar swapped to 4G and the join went unmentioned. Wifi is watched on its own request as well, and while it is up it is what the bar reports, validated or not. */
        if (isWifiUp) {
            link = "wifi"
            level = wifiLevel
            isOnline = isWifiOnline
        }
        if (link == "wifi" && ssid.isEmpty()) ssid = readSsid()
        if (isZen && zenName.isEmpty()) zenName = readZenName()
        val paired = pairedName?.let {
            JSONObject()
                .put("name", it)
                .put("names", org.json.JSONArray(pairedNames.toList()))
                .put("charge", pairedCharge)
        } ?: if (pairedCharge >= 0) JSONObject().put("charge", pairedCharge) else null
        /* `onCapabilitiesChanged` fires on every signal-strength wobble the default network reports — several times a minute at rest — and each one rebuilt the whole payload, pushed it into the page and repainted a bar that says exactly what it said before. The payload is its own dedupe key: nothing leaves here twice. */
        val payload = JSONObject()
                .put("link", link)
                .put("level", level)
                .put("online", isOnline)
                .put("generation", generation)
                .put("signal", signal)
                .put("ssid", ssid)
                .put("usb", isUsbConnected)
                .put("hotspot", isHotspotOn)
                .put("zen", isZen)
                .put("zenName", zenName)
                .put("bluetooth", paired ?: JSONObject.NULL)
        val spelling = payload.toString()
        if (spelling == lastPublished) return
        lastPublished = spelling
        report?.invoke(payload)
    }
}
