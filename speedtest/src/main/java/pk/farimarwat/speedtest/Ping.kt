package pk.farimarwat.speedtest

import android.annotation.SuppressLint
import android.util.Log
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Request
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

class Ping private constructor(builder: Builder) {
    companion object {
        const val COUNT_DEFAULT = 5
    }

    private var mServer: String = ""
    private var mCount: Int = COUNT_DEFAULT
    private var mListener: PingListener? = null
    private var mJob: Job? = null
    
    private val mOkHttpClient: OkHttpClient by lazy {
        val trustAllCerts = arrayOf<TrustManager>(
            @SuppressLint("CustomX509TrustManager")
            object : X509TrustManager {
                override fun checkClientTrusted(chain: Array<X509Certificate>?, authType: String?) {}
                override fun checkServerTrusted(chain: Array<X509Certificate>?, authType: String?) {}
                override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
            }
        )
        val sslContext = SSLContext.getInstance("SSL")
        sslContext.init(null, trustAllCerts, java.security.SecureRandom())

        OkHttpClient.Builder()
            .sslSocketFactory(sslContext.socketFactory, trustAllCerts[0] as X509TrustManager)
            .hostnameVerifier { _, _ -> true }
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .writeTimeout(5, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    class Builder(val url: String) {
        private var mCount = COUNT_DEFAULT
        private var mListener: PingListener? = null
        fun setCount(count: Int) = apply { this.mCount = count }
        fun getCount(): Int = this.mCount
        fun setListener(listener: PingListener) = apply { mListener = listener }
        fun getListener(): PingListener? = this.mListener
        fun build(): Ping = Ping(this)
    }

    init {
        mServer = builder.url
        mCount = builder.getCount()
        mListener = builder.getListener()
    }

    fun start() {
        val exp = CoroutineExceptionHandler { _, throwable ->
            Log.e("PING_DEBUG", "Ping Coroutine error: ${throwable.message}")
            mListener?.onError(throwable.message ?: "Unknown error")
        }

        mJob = CoroutineScope(Dispatchers.IO + exp).launch {
            mListener?.onStarted()
            val rtts = mutableListOf<Long>()
            var finalResolvedUrl = mServer

            Log.d("PING_DEBUG", "Starting ping to: $mServer")

            for (i in 1..mCount) {
                if (!isActive) break

                var success = false
                var rtt: Long = 0

                // Attempt HEAD first
                val headRequest = Request.Builder()
                    .url(mServer)
                    .head()
                    .build()
                
                try {
                    val startTime = System.nanoTime()
                    mOkHttpClient.newCall(headRequest).execute().use { response ->
                        val endTime = System.nanoTime()
                        val code = response.code
                        if (response.isSuccessful || code in 300..308 || code == 405) {
                            rtt = (endTime - startTime) / 1_000_000
                            success = true
                            if (i == 1) {
                                finalResolvedUrl = response.request.url.toString()
                                Log.d("PING_DEBUG", "Final Ping URL: $finalResolvedUrl")
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.w("PING_DEBUG", "HEAD attempt $i failed: ${e.message}")
                }

                // Fallback to GET if HEAD failed
                if (!success) {
                    val getRequest = Request.Builder()
                        .url(mServer)
                        .get()
                        .build()
                    try {
                        val startTime = System.nanoTime()
                        mOkHttpClient.newCall(getRequest).execute().use { response ->
                            val endTime = System.nanoTime()
                            val code = response.code
                            if (response.isSuccessful || code in 300..308) {
                                rtt = (endTime - startTime) / 1_000_000
                                success = true
                                if (i == 1) {
                                    finalResolvedUrl = response.request.url.toString()
                                }
                            }
                        }
                    } catch (e: Exception) {
                        Log.e("PING_DEBUG", "GET attempt $i failed: ${e.message}")
                    }
                }

                if (success) {
                    rtts.add(rtt)
                    mListener?.onInstantRtt(rtt.toDouble())
                    mListener?.onAvgRtt(rtts.average())
                }
                
                if (i < mCount) {
                    delay(200)
                }
            }

            if (rtts.isNotEmpty()) {
                val jitter = calculateJitter(rtts.map { it.toInt() })
                Log.d("PING_DEBUG", "Ping Finished. Avg: ${rtts.average()} ms, Jitter: $jitter")
                mListener?.onFinished(jitter, finalResolvedUrl)
            } else {
                mListener?.onError("Ping failed: No response from server")
            }
        }
    }

    fun stop() {
        mJob?.cancel()
    }

    fun removeListener() {
        mListener = null
    }

    private fun calculateJitter(list: List<Int>): Int {
        if (list.size < 2) return 0
        var totalDiff = 0
        for (i in 0 until list.size - 1) {
            totalDiff += Math.abs(list[i] - list[i + 1])
        }
        return totalDiff / (list.size - 1)
    }

    interface PingListener {
        fun onStarted()
        fun onError(error: String)
        fun onInstantRtt(instantRtt: Double)
        fun onAvgRtt(avgRtt: Double)
        fun onFinished(jitter: Int, finalUrl: String)
    }
}
