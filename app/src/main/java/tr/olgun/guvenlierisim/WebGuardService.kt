package tr.olgun.guvenlierisim

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.VpnService
import android.os.ParcelFileDescriptor
import android.system.OsConstants
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/** Split-tunnel DNS only: no web traffic, TLS interception, or history collection. */
class WebGuardService : VpnService() {
    companion object {
        @Volatile var running=false
            private set
    }
    @Volatile private var tun:ParcelFileDescriptor?=null
    private var worker:Thread?=null
    private lateinit var store:Store
    @Volatile private var roots:Set<String> = emptySet()
    private val changed = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if(key==null || key=="locked" || key=="enabled" || key.startsWith("domains:")) roots=Domains.roots(store)
        if(!store.enabled || !store.webWanted) stopSelf()
    }
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
        val nm=getSystemService(NotificationManager::class.java)
        nm?.createNotificationChannel(NotificationChannel("dns_guard","Web koruması",NotificationManager.IMPORTANCE_LOW))
        val pending=PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
        startForeground(41,Notification.Builder(this,"dns_guard")
            .setSmallIcon(R.drawable.ic_shield).setContentTitle("Güvenli Erişim – web filtresi")
            .setContentText("Yerel DNS alan adı denetimi").setContentIntent(pending).setOngoing(true).build())
        if(worker?.isAlive==true) return START_STICKY
        if(::store.isInitialized) store.unobserve(changed)
        store=Store(this)
        if(!store.ready || !store.enabled || !store.webWanted) { stopSelf(); return START_NOT_STICKY }
        roots=Domains.roots(store)
        store.observe(changed)
        val fd=runCatching {
            Builder().setSession("Güvenli Erişim DNS")
                .addAddress("10.87.0.1",32).addDnsServer("10.87.0.2")
                .addRoute("10.87.0.2",32).allowFamily(OsConstants.AF_INET6)
                .setMtu(4096).setBlocking(true).establish()
        }.getOrNull()
        if(fd==null) { stopSelf(); return START_NOT_STICKY }
        tun=fd; running=true
        worker=Thread({ loop(fd) },"Local DNS filter").apply { start() }
        return START_STICKY
    }
    override fun onRevoke() { stopSelf(); super.onRevoke() }
    override fun onDestroy() {
        running=false
        if(::store.isInitialized) store.unobserve(changed)
        runCatching { tun?.close() }; tun=null
        worker?.interrupt(); worker=null
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
    private fun u(b:Byte)=b.toInt() and 255
    private fun u16(a:ByteArray,i:Int)=(u(a[i]) shl 8) or u(a[i+1])
    private fun put16(a:ByteArray,i:Int,v:Int) { a[i]=(v ushr 8).toByte(); a[i+1]=v.toByte() }
    private fun loop(fd:ParcelFileDescriptor) {
        try {
            val input=FileInputStream(fd.fileDescriptor)
            val output=FileOutputStream(fd.fileDescriptor)
            val buffer=ByteArray(4096)
            while(running && tun===fd && !Thread.currentThread().isInterrupted) {
                val n=input.read(buffer)
                if(n<=0) break
                if(n<28 || (u(buffer[0]) ushr 4) != 4 || u(buffer[9])!=17 || (u16(buffer,6) and 0x3fff)!=0) continue
                val ihl=(u(buffer[0]) and 15)*4
                if(ihl<20 || n<ihl+8 || u16(buffer,ihl+2)!=53) continue
                val dnsSize=u16(buffer,ihl+4)-8
                if(dnsSize<12 || ihl+8+dnsSize>n) continue
                val q=buffer.copyOfRange(ihl+8,ihl+8+dnsSize)
                val parsed=question(q) ?: continue
                // Do not forward blocked domains or optional EDNS metadata (e.g. client subnet).
                val reply=if(Domains.blocked(roots,parsed.first)) errorReply(q,parsed.second,3)
                    else {
                        val plain=q.copyOf(parsed.second)
                        for(i in 6..11) plain[i]=0
                        forward(plain) ?: errorReply(q,parsed.second,2)
                    }
                if(reply.size+28>4096) continue
                val packet=ByteArray(reply.size+28)
                packet[0]=0x45; put16(packet,2,packet.size); packet[8]=64; packet[9]=17
                System.arraycopy(buffer,16,packet,12,4); System.arraycopy(buffer,12,packet,16,4)
                put16(packet,20,53); put16(packet,22,u16(buffer,ihl)); put16(packet,24,reply.size+8)
                put16(packet,10,checksum(packet,20))
                // IPv4 UDP checksum zero is valid.
                System.arraycopy(reply,0,packet,28,reply.size)
                output.write(packet)
            }
        } catch(_:Exception) { /* descriptor closes when VPN stops */ }
        finally { if(tun===fd) { running=false; stopSelf() } }
    }
    private fun checksum(a:ByteArray,n:Int):Int {
        var sum=0
        for(i in 0 until n step 2) sum+=u16(a,i)
        while(sum ushr 16 != 0) sum=(sum and 65535)+(sum ushr 16)
        return sum.inv() and 65535
    }
    private fun question(q:ByteArray):Pair<String,Int>? {
        if(q.size<17 || u16(q,4)!=1 || (u(q[2]) and 128)!=0) return null
        var pos=12
        val labels=ArrayList<String>()
        while(pos<q.size) {
            val len=u(q[pos++])
            if(len==0) return if(pos+4<=q.size) labels.joinToString(".") to pos+4 else null
            if(len>63 || pos+len>q.size) return null
            labels.add(String(q,pos,len,Charsets.US_ASCII)); pos+=len
        }
        return null
    }
    private fun errorReply(q:ByteArray,end:Int,rcode:Int):ByteArray {
        val response=q.copyOf(end)
        response[2]=(0x80 or (u(q[2]) and 1)).toByte()
        response[3]=(0x80 or rcode).toByte()
        for(i in 6..11) response[i]=0
        return response
    }
    private fun forward(q:ByteArray):ByteArray? {
        val cm=getSystemService(ConnectivityManager::class.java) ?: return null
        val networks=cm.allNetworks.filter { net ->
            val c=cm.getNetworkCapabilities(net)
            c!=null && c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) && !c.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        }.sortedByDescending { cm.getNetworkCapabilities(it)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)==true }
        for(net in networks.take(2)) {
            val servers=cm.getLinkProperties(net)?.dnsServers.orEmpty()
            for(server in servers.take(2)) {
                if(server.hostAddress=="10.87.0.2") continue
                val result=runCatching {
                    DatagramSocket().use { socket ->
                        if(!protect(socket)) return@use null
                        net.bindSocket(socket); socket.soTimeout=1400
                        socket.connect(server,53)
                        socket.send(DatagramPacket(q,q.size))
                        val b=ByteArray(4096); val p=DatagramPacket(b,b.size)
                        socket.receive(p)
                        if(p.length>=12 && b[0]==q[0] && b[1]==q[1]) b.copyOf(p.length) else null
                    }
                }.getOrNull()
                if(result!=null) return result
            }
        }
        return null
    }
}
